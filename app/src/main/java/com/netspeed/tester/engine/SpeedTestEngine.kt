package com.netspeed.tester.engine

import com.netspeed.tester.model.SpeedTestConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class PingMeasurement(
    val averagePingMs: Double,
    val jitterMs: Double
)

class SpeedTestEngine(
    val config: SpeedTestConfig = SpeedTestConfig()
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    @Volatile
    private var activeCall: Call? = null

    fun cancelActiveRequests() {
        activeCall?.cancel()
        activeCall = null
    }

    /**
     * Measures real HTTP-based latency (round-trip time) across multiple requests.
     * Note: This is HTTP latency, not ICMP ping.
     */
    suspend fun measureHttpLatency(
        onSampleProgress: (progress: Float, latestPingMs: Double) -> Unit
    ): PingMeasurement = withContext(Dispatchers.IO) {
        val latencies = mutableListOf<Double>()
        val totalAttempts = config.pingSamples

        for (i in 0 until totalAttempts) {
            if (!currentCoroutineContext().isActive) throw CancellationException()

            val request = Request.Builder()
                .url("${config.pingUrl}&t=${System.nanoTime()}")
                .header("Cache-Control", "no-cache, no-store")
                .get()
                .build()

            val call = client.newCall(request)
            activeCall = call

            val startNs = System.nanoTime()
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Latency endpoint returned HTTP ${response.code}")
                    }
                    response.body?.bytes()
                }
            } finally {
                activeCall = null
            }

            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
            // Skip first warmup request if more than 2 samples are configured
            if (i > 0 || totalAttempts == 1) {
                latencies.add(elapsedMs)
            }
            onSampleProgress((i + 1).toFloat() / totalAttempts.toFloat(), elapsedMs)
        }

        if (latencies.isEmpty()) {
            throw IOException("Failed to measure HTTP latency.")
        }

        val avgPing = latencies.average()
        val jitter = if (latencies.size > 1) {
            var diffSum = 0.0
            for (i in 1 until latencies.size) {
                diffSum += abs(latencies[i] - latencies[i - 1])
            }
            diffSum / (latencies.size - 1)
        } else {
            0.0
        }

        PingMeasurement(averagePingMs = avgPing, jitterMs = jitter)
    }

    /**
     * Measures real download throughput in bytes per second by streaming HTTP payloads.
     */
    suspend fun measureDownloadSpeed(
        onLiveUpdate: (bytesPerSec: Double, progress: Float) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        var totalBytesRead = 0L
        val testStartNs = System.nanoTime()
        var lastEmitNs = testStartNs
        val buffer = ByteArray(32 * 1024)
        var chunksCompleted = 0
        val maxChunks = 4

        while (currentCoroutineContext().isActive && chunksCompleted < maxChunks) {
            val elapsedMs = (System.nanoTime() - testStartNs) / 1_000_000L
            if (elapsedMs >= config.maxDownloadDurationMs) break

            val request = Request.Builder()
                .url("${config.downloadUrl}&r=${System.nanoTime()}")
                .header("Cache-Control", "no-cache, no-store")
                .get()
                .build()

            val call = client.newCall(request)
            activeCall = call

            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Download endpoint returned HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IOException("Empty download response body")
                    body.byteStream().use { input ->
                        while (currentCoroutineContext().isActive) {
                            val bytesRead = input.read(buffer)
                            if (bytesRead == -1) break

                            totalBytesRead += bytesRead
                            val nowNs = System.nanoTime()
                            val currentElapsedMs = (nowNs - testStartNs) / 1_000_000L

                            if ((nowNs - lastEmitNs) >= 150_000_000L) {
                                val elapsedSec = (nowNs - testStartNs) / 1_000_000_000.0
                                if (elapsedSec > 0.0) {
                                    val bps = totalBytesRead / elapsedSec
                                    val progress = (currentElapsedMs.toFloat() / config.maxDownloadDurationMs)
                                        .coerceIn(0f, 1f)
                                    onLiveUpdate(bps, progress)
                                }
                                lastEmitNs = nowNs
                            }

                            if (currentElapsedMs >= config.maxDownloadDurationMs) {
                                call.cancel()
                                break
                            }
                        }
                    }
                }
            } catch (e: IOException) {
                // If we intentionally cancelled because max duration was reached, break cleanly
                val elapsedAfterMs = (System.nanoTime() - testStartNs) / 1_000_000L
                if (elapsedAfterMs >= config.maxDownloadDurationMs && totalBytesRead > 0L) {
                    break
                }
                throw e
            } finally {
                activeCall = null
            }

            chunksCompleted++
            val elapsedAfterChunkMs = (System.nanoTime() - testStartNs) / 1_000_000L
            if (elapsedAfterChunkMs >= 4_500L) {
                break
            }
        }

        if (!currentCoroutineContext().isActive) throw CancellationException()
        if (totalBytesRead <= 0L) {
            throw IOException("No data received from download server.")
        }

        val totalSec = (System.nanoTime() - testStartNs) / 1_000_000_000.0
        val finalBps = if (totalSec > 0.0) totalBytesRead / totalSec else 0.0
        onLiveUpdate(finalBps, 1f)
        finalBps
    }

    /**
     * Measures real upload throughput in bytes per second by streaming HTTP POST payloads.
     */
    suspend fun measureUploadSpeed(
        onLiveUpdate: (bytesPerSec: Double, progress: Float) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        val context = currentCoroutineContext()
        val testStartNs = System.nanoTime()
        var totalBytesSent = 0L
        var lastEmitNs = testStartNs
        val payloadChunk = ByteArray(32 * 1024) { 0x5A }

        val requestBody = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()

            override fun writeTo(sink: BufferedSink) {
                while (context.isActive && totalBytesSent < config.maxUploadBytes) {
                    val nowNs = System.nanoTime()
                    val elapsedMs = (nowNs - testStartNs) / 1_000_000L
                    if (elapsedMs >= config.maxUploadDurationMs) break

                    val remaining = config.maxUploadBytes - totalBytesSent
                    val toWrite = minOf(payloadChunk.size.toLong(), remaining).toInt()
                    sink.write(payloadChunk, 0, toWrite)
                    sink.flush()

                    totalBytesSent += toWrite
                    val afterNs = System.nanoTime()
                    if ((afterNs - lastEmitNs) >= 150_000_000L) {
                        val elapsedSec = (afterNs - testStartNs) / 1_000_000_000.0
                        if (elapsedSec > 0.0) {
                            val bps = totalBytesSent / elapsedSec
                            val timeProgress =
                                ((afterNs - testStartNs) / 1_000_000.0 / config.maxUploadDurationMs).toFloat()
                            val sizeProgress =
                                (totalBytesSent.toFloat() / config.maxUploadBytes.toFloat())
                            onLiveUpdate(bps, maxOf(timeProgress, sizeProgress).coerceIn(0f, 1f))
                        }
                        lastEmitNs = afterNs
                    }
                }
            }
        }

        val request = Request.Builder()
            .url("${config.uploadUrl}?t=${System.nanoTime()}")
            .header("Cache-Control", "no-cache, no-store")
            .post(requestBody)
            .build()

        val call = client.newCall(request)
        activeCall = call

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Upload endpoint returned HTTP ${response.code}")
                }
                response.body?.close()
            }
        } finally {
            activeCall = null
        }

        if (!context.isActive) throw CancellationException()
        if (totalBytesSent <= 0L) {
            throw IOException("No data uploaded to server.")
        }

        val totalSec = (System.nanoTime() - testStartNs) / 1_000_000_000.0
        val finalBps = if (totalSec > 0.0) totalBytesSent / totalSec else 0.0
        onLiveUpdate(finalBps, 1f)
        finalBps
    }
}
