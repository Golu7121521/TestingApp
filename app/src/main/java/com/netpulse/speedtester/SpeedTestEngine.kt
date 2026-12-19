package com.netpulse.speedtester

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

class SpeedTestEngine {

    companion object {
        private const val PING_URL = "https://speed.cloudflare.com/__down?bytes=0"
        private const val DOWNLOAD_URL = "https://speed.cloudflare.com/__down?bytes=25000000"
        private const val UPLOAD_URL = "https://speed.cloudflare.com/__up"
        private const val DOWNLOAD_DURATION_MS = 8000L
        private const val UPLOAD_DURATION_MS = 7000L
    }

    suspend fun measurePingAndJitter(
        samplesCount: Int = 6,
        onUpdate: (pingMs: Double, jitterMs: Double, progress: Float) -> Unit
    ): Pair<Double, Double> = withContext(Dispatchers.IO) {
        val latencies = mutableListOf<Double>()

        for (i in 0 until samplesCount) {
            if (!isActive) break
            val startNs = System.nanoTime()
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(PING_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache")
                }
                conn.connect()
                conn.inputStream.use { it.readBytes() }
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
                if (i > 0) { // Skip first TCP/TLS warm-up handshake
                    latencies.add(elapsedMs)
                }
            } catch (_: Exception) {
                // Skip failed sample
            } finally {
                conn?.disconnect()
            }

            val avgPing = if (latencies.isNotEmpty()) latencies.average() else 0.0
            val jitter = computeJitter(latencies)
            onUpdate(avgPing, jitter, (i + 1).toFloat() / samplesCount.toFloat())
            delay(120)
        }

        if (latencies.isEmpty()) {
            throw IllegalStateException("Unable to reach test server. Check your internet connection.")
        }

        Pair(latencies.average(), computeJitter(latencies))
    }

    suspend fun measureDownload(
        onSample: (liveMbps: Double, progress: Float) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        val totalBytes = AtomicLong(0L)
        val startTimeMs = System.currentTimeMillis()
        val endTimeMs = startTimeMs + DOWNLOAD_DURATION_MS
        var finalMbps = 0.0

        coroutineScope {
            val workers = (1..3).map {
                async(Dispatchers.IO) {
                    val buffer = ByteArray(16 * 1024)
                    while (isActive && System.currentTimeMillis() < endTimeMs) {
                        var conn: HttpURLConnection? = null
                        try {
                            conn = (URL(DOWNLOAD_URL).openConnection() as HttpURLConnection).apply {
                                requestMethod = "GET"
                                connectTimeout = 5000
                                readTimeout = 5000
                                useCaches = false
                                setRequestProperty("Cache-Control", "no-cache")
                            }
                            conn.inputStream.use { input ->
                                while (isActive && System.currentTimeMillis() < endTimeMs) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    totalBytes.addAndGet(read.toLong())
                                }
                            }
                        } catch (_: Exception) {
                            delay(100)
                        } finally {
                            conn?.disconnect()
                        }
                    }
                }
            }

            val sampler = launch {
                var prevBytes = 0L
                var prevTime = startTimeMs
                var smoothed = 0.0

                while (isActive && System.currentTimeMillis() < endTimeMs) {
                    delay(200)
                    val now = System.currentTimeMillis()
                    val currentBytes = totalBytes.get()
                    val deltaBytes = (currentBytes - prevBytes).coerceAtLeast(0L)
                    val deltaSec = ((now - prevTime).coerceAtLeast(1L)) / 1000.0
                    val instantMbps = (deltaBytes * 8.0) / (deltaSec * 1_000_000.0)

                    smoothed = if (smoothed == 0.0) instantMbps else (smoothed * 0.65 + instantMbps * 0.35)
                    val progress = ((now - startTimeMs).toFloat() / DOWNLOAD_DURATION_MS.toFloat()).coerceIn(0f, 1f)
                    onSample(smoothed, progress)

                    prevBytes = currentBytes
                    prevTime = now
                }
            }

            workers.awaitAll()
            sampler.cancel()

            val elapsedSec = ((System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)) / 1000.0
            finalMbps = (totalBytes.get() * 8.0) / (elapsedSec * 1_000_000.0)
            onSample(finalMbps, 1f)
        }

        finalMbps
    }

    suspend fun measureUpload(
        onSample: (liveMbps: Double, progress: Float) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        val totalBytes = AtomicLong(0L)
        val startTimeMs = System.currentTimeMillis()
        val endTimeMs = startTimeMs + UPLOAD_DURATION_MS
        val payloadChunk = ByteArray(16 * 1024) { 0x5A }
        val chunkIterationsPerRequest = 128 // ~2 MB per POST request
        var finalMbps = 0.0

        coroutineScope {
            val workers = (1..2).map {
                async(Dispatchers.IO) {
                    while (isActive && System.currentTimeMillis() < endTimeMs) {
                        var conn: HttpURLConnection? = null
                        try {
                            conn = (URL(UPLOAD_URL).openConnection() as HttpURLConnection).apply {
                                requestMethod = "POST"
                                doOutput = true
                                connectTimeout = 5000
                                readTimeout = 5000
                                useCaches = false
                                setChunkedStreamingMode(16 * 1024)
                                setRequestProperty("Content-Type", "application/octet-stream")
                            }
                            BufferedOutputStream(conn.outputStream).use { out ->
                                for (i in 0 until chunkIterationsPerRequest) {
                                    if (!isActive || System.currentTimeMillis() >= endTimeMs) break
                                    out.write(payloadChunk)
                                    out.flush()
                                    totalBytes.addAndGet(payloadChunk.size.toLong())
                                }
                            }
                            conn.responseCode
                        } catch (_: Exception) {
                            delay(100)
                        } finally {
                            conn?.disconnect()
                        }
                    }
                }
            }

            val sampler = launch {
                var prevBytes = 0L
                var prevTime = startTimeMs
                var smoothed = 0.0

                while (isActive && System.currentTimeMillis() < endTimeMs) {
                    delay(200)
                    val now = System.currentTimeMillis()
                    val currentBytes = totalBytes.get()
                    val deltaBytes = (currentBytes - prevBytes).coerceAtLeast(0L)
                    val deltaSec = ((now - prevTime).coerceAtLeast(1L)) / 1000.0
                    val instantMbps = (deltaBytes * 8.0) / (deltaSec * 1_000_000.0)

                    smoothed = if (smoothed == 0.0) instantMbps else (smoothed * 0.65 + instantMbps * 0.35)
                    val progress = ((now - startTimeMs).toFloat() / UPLOAD_DURATION_MS.toFloat()).coerceIn(0f, 1f)
                    onSample(smoothed, progress)

                    prevBytes = currentBytes
                    prevTime = now
                }
            }

            workers.awaitAll()
            sampler.cancel()

            val elapsedSec = ((System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)) / 1000.0
            finalMbps = (totalBytes.get() * 8.0) / (elapsedSec * 1_000_000.0)
            onSample(finalMbps, 1f)
        }

        finalMbps
    }

    private fun computeJitter(latencies: List<Double>): Double {
        if (latencies.size < 2) return 0.0
        var diffSum = 0.0
        for (i in 1 until latencies.size) {
            diffSum += abs(latencies[i] - latencies[i - 1])
        }
        return diffSum / (latencies.size - 1)
    }
}
