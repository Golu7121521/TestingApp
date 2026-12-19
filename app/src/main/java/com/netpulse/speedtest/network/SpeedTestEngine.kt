package com.netpulse.speedtest.network

import com.netpulse.speedtest.data.SpeedTestPhase
import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.data.TestStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.CacheControl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLException
import kotlin.math.abs

sealed class SpeedTestEvent {
    data class Progress(
        val phase: SpeedTestPhase,
        val liveSpeedMbps: Double,
        val phaseProgress: Float,
        val overallProgress: Float,
        val pingMs: Double? = null,
        val jitterMs: Double? = null,
        val downloadMbps: Double? = null,
        val uploadMbps: Double? = null
    ) : SpeedTestEvent()

    data class Completed(val result: SpeedTestResult) : SpeedTestEvent()

    data class Failed(
        val title: String,
        val message: String,
        val isNetworkError: Boolean
    ) : SpeedTestEvent()
}

class SpeedTestEngine(
    private val config: SpeedTestConfig = SpeedTestConfig()
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
        .readTimeout(config.readTimeoutSeconds, TimeUnit.SECONDS)
        .writeTimeout(config.writeTimeoutSeconds, TimeUnit.SECONDS)
        .followRedirects(true)
        .retryOnConnectionFailure(false)
        .build()

    fun runTest(networkType: String): Flow<SpeedTestEvent> = flow {
        // Phase 1: Select working endpoint & measure Ping + Jitter
        emit(
            SpeedTestEvent.Progress(
                phase = SpeedTestPhase.PING,
                liveSpeedMbps = 0.0,
                phaseProgress = 0.05f,
                overallProgress = 0.05f
            )
        )

        val activeEndpoint = selectReachableEndpoint()

        val pingResult = measurePingAndJitter(activeEndpoint) { fraction, latestPing ->
            emit(
                SpeedTestEvent.Progress(
                    phase = SpeedTestPhase.PING,
                    liveSpeedMbps = 0.0,
                    phaseProgress = fraction,
                    overallProgress = 0.05f + fraction * 0.15f,
                    pingMs = latestPing
                )
            )
        }

        val measuredPing = pingResult.averagePingMs
        val measuredJitter = pingResult.jitterMs

        // Phase 2: Download Speed (with automatic fallback if primary returns 403/429/5xx)
        emit(
            SpeedTestEvent.Progress(
                phase = SpeedTestPhase.DOWNLOAD,
                liveSpeedMbps = 0.0,
                phaseProgress = 0f,
                overallProgress = 0.20f,
                pingMs = measuredPing,
                jitterMs = measuredJitter
            )
        )

        val downloadResult = measureDownloadWithFallback(activeEndpoint) { liveMbps, fraction ->
            emit(
                SpeedTestEvent.Progress(
                    phase = SpeedTestPhase.DOWNLOAD,
                    liveSpeedMbps = liveMbps,
                    phaseProgress = fraction,
                    overallProgress = 0.20f + fraction * 0.40f,
                    pingMs = measuredPing,
                    jitterMs = measuredJitter,
                    downloadMbps = liveMbps
                )
            )
        }

        // Phase 3: Upload Speed (with automatic fallback if primary returns 403/429/5xx)
        emit(
            SpeedTestEvent.Progress(
                phase = SpeedTestPhase.UPLOAD,
                liveSpeedMbps = 0.0,
                phaseProgress = 0f,
                overallProgress = 0.60f,
                pingMs = measuredPing,
                jitterMs = measuredJitter,
                downloadMbps = downloadResult.mbps
            )
        )

        val uploadResult = measureUploadWithFallback(activeEndpoint) { liveMbps, fraction ->
            emit(
                SpeedTestEvent.Progress(
                    phase = SpeedTestPhase.UPLOAD,
                    liveSpeedMbps = liveMbps,
                    phaseProgress = fraction,
                    overallProgress = 0.60f + fraction * 0.38f,
                    pingMs = measuredPing,
                    jitterMs = measuredJitter,
                    downloadMbps = downloadResult.mbps,
                    uploadMbps = liveMbps
                )
            )
        }

        val finalResult = SpeedTestResult(
            downloadMbps = downloadResult.mbps,
            uploadMbps = uploadResult.mbps,
            pingMs = measuredPing,
            jitterMs = measuredJitter,
            timestampMillis = System.currentTimeMillis(),
            networkType = networkType,
            status = TestStatus.COMPLETED,
            serverName = activeEndpoint.displayName,
            bytesDownloaded = downloadResult.bytesTransferred,
            bytesUploaded = uploadResult.bytesTransferred,
            errorMessage = null
        )

        emit(
            SpeedTestEvent.Progress(
                phase = SpeedTestPhase.COMPLETED,
                liveSpeedMbps = downloadResult.mbps,
                phaseProgress = 1f,
                overallProgress = 1f,
                pingMs = measuredPing,
                jitterMs = measuredJitter,
                downloadMbps = downloadResult.mbps,
                uploadMbps = uploadResult.mbps
            )
        )
        emit(SpeedTestEvent.Completed(finalResult))
    }.flowOn(Dispatchers.IO)

    fun mapError(throwable: Throwable): SpeedTestEvent.Failed {
        return when (throwable) {
            is UnknownHostException -> SpeedTestEvent.Failed(
                title = "No Internet Connection",
                message = "Unable to resolve the speed test server. Please check your Wi-Fi or mobile data connection and try again.",
                isNetworkError = true
            )
            is ConnectException -> SpeedTestEvent.Failed(
                title = "Connection Refused",
                message = "Could not connect to the speed test server. Your network may be offline or blocking the test endpoint.",
                isNetworkError = true
            )
            is SocketTimeoutException -> SpeedTestEvent.Failed(
                title = "Connection Timed Out",
                message = "The test server took too long to respond. Your connection may be unstable or congested.",
                isNetworkError = true
            )
            is SSLException -> SpeedTestEvent.Failed(
                title = "Secure Connection Error",
                message = "Could not establish an encrypted HTTPS connection to the test server.",
                isNetworkError = true
            )
            is ServerHttpException -> SpeedTestEvent.Failed(
                title = "Test Server Error",
                message = "The speed test server returned HTTP ${throwable.code} during ${throwable.phase}. Please try again shortly.",
                isNetworkError = false
            )
            is IOException -> SpeedTestEvent.Failed(
                title = "Network Interrupted",
                message = throwable.localizedMessage ?: "The connection was interrupted during the speed test.",
                isNetworkError = true
            )
            else -> SpeedTestEvent.Failed(
                title = "Speed Test Failed",
                message = throwable.localizedMessage ?: "An unexpected error occurred while measuring your connection.",
                isNetworkError = false
            )
        }
    }

    private data class PingMeasurement(
        val averagePingMs: Double,
        val jitterMs: Double?
    )

    private data class TransferMeasurement(
        val mbps: Double,
        val bytesTransferred: Long
    )

    private class ServerHttpException(
        val code: Int,
        val phase: String
    ) : IOException("HTTP error $code during $phase")

    private fun appendCacheBuster(url: String): String {
        val separator = if (url.contains("?")) "&" else "?"
        return "${url}${separator}t=${System.nanoTime()}"
    }

    private fun buildRequest(
        url: String,
        endpoint: SpeedTestEndpoint,
        body: RequestBody? = null
    ): Request {
        val builder = Request.Builder()
            .url(appendCacheBuster(url))
            .cacheControl(CacheControl.FORCE_NETWORK)
            .header("User-Agent", config.userAgent)
            .header("Accept", "*/*")
            .header("Referer", endpoint.referer)
            .header("Origin", endpoint.origin)

        return if (body != null) {
            builder.post(body).build()
        } else {
            builder.get().build()
        }
    }

    private suspend fun selectReachableEndpoint(): SpeedTestEndpoint {
        var lastError: Throwable? = null
        for (endpoint in config.endpoints) {
            currentCoroutineContext().ensureActive()
            try {
                val request = buildRequest(endpoint.pingUrl, endpoint)
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        response.body?.close()
                        return endpoint
                    } else {
                        lastError = ServerHttpException(response.code, "server check")
                    }
                }
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("No speed test servers are currently reachable.")
    }

    private suspend fun measurePingAndJitter(
        endpoint: SpeedTestEndpoint,
        onSample: suspend (fraction: Float, latestPingMs: Double) -> Unit
    ): PingMeasurement {
        val samples = mutableListOf<Double>()
        val totalAttempts = config.pingSamples + 1 // +1 warm-up to establish TCP/TLS

        for (i in 0 until totalAttempts) {
            currentCoroutineContext().ensureActive()
            val request = buildRequest(endpoint.pingUrl, endpoint)

            val startNs = System.nanoTime()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ServerHttpException(response.code, "ping")
                }
                response.body?.bytes()
            }
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0

            if (i > 0) {
                samples.add(elapsedMs)
                val fraction = samples.size.toFloat() / config.pingSamples.toFloat()
                onSample(fraction.coerceIn(0f, 1f), elapsedMs)
            }
        }

        if (samples.isEmpty()) {
            throw IOException("Unable to measure ping latency.")
        }

        val sorted = samples.sorted()
        val effectiveSamples = if (sorted.size >= 5) sorted.dropLast(1) else sorted
        val avgPing = effectiveSamples.average()

        val jitter = if (samples.size >= 2) {
            var diffSum = 0.0
            for (idx in 1 until samples.size) {
                diffSum += abs(samples[idx] - samples[idx - 1])
            }
            diffSum / (samples.size - 1)
        } else {
            null
        }

        return PingMeasurement(
            averagePingMs = avgPing,
            jitterMs = jitter
        )
    }

    private suspend fun measureDownloadWithFallback(
        primary: SpeedTestEndpoint,
        onProgress: suspend (liveMbps: Double, fraction: Float) -> Unit
    ): TransferMeasurement {
        val candidates = listOf(primary) + config.endpoints.filter { it != primary }
        var lastError: Throwable? = null
        for (endpoint in candidates) {
            try {
                return measureDownload(endpoint, onProgress)
            } catch (e: ServerHttpException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Download test failed across all servers.")
    }

    private suspend fun measureDownload(
        endpoint: SpeedTestEndpoint,
        onProgress: suspend (liveMbps: Double, fraction: Float) -> Unit
    ): TransferMeasurement {
        currentCoroutineContext().ensureActive()
        val request = buildRequest(endpoint.downloadUrl, endpoint)

        var totalBytes = 0L
        val startNs = System.nanoTime()
        var lastEmitNs = startNs
        val maxDurationNs = config.maxDownloadDurationMs * 1_000_000L

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw ServerHttpException(response.code, "download")
            }
            val body = response.body ?: throw IOException("Empty download response from test server.")
            val input = body.byteStream()
            val buffer = ByteArray(64 * 1024)

            while (true) {
                currentCoroutineContext().ensureActive()
                val read = input.read(buffer)
                if (read == -1) break
                totalBytes += read

                val nowNs = System.nanoTime()
                val elapsedNs = (nowNs - startNs).coerceAtLeast(1L)
                val timeFraction = elapsedNs.toFloat() / maxDurationNs.toFloat()
                val byteFraction = totalBytes.toFloat() / config.maxDownloadBytes.toFloat()
                val fraction = maxOf(timeFraction, byteFraction).coerceIn(0f, 1f)

                if (nowNs - lastEmitNs >= 110_000_000L) {
                    val seconds = elapsedNs / 1_000_000_000.0
                    val liveMbps = (totalBytes * 8.0) / (seconds * 1_000_000.0)
                    onProgress(liveMbps, fraction)
                    lastEmitNs = nowNs
                }

                if (elapsedNs >= maxDurationNs || totalBytes >= config.maxDownloadBytes) {
                    break
                }
            }
        }

        val totalElapsedSeconds = ((System.nanoTime() - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
        if (totalBytes <= 0L) {
            throw IOException("No data received during download speed test.")
        }
        val finalMbps = (totalBytes * 8.0) / (totalElapsedSeconds * 1_000_000.0)
        onProgress(finalMbps, 1f)
        return TransferMeasurement(mbps = finalMbps, bytesTransferred = totalBytes)
    }

    private suspend fun measureUploadWithFallback(
        primary: SpeedTestEndpoint,
        onProgress: suspend (liveMbps: Double, fraction: Float) -> Unit
    ): TransferMeasurement {
        val uploadCandidates = (listOf(primary.uploadUrl) + config.fallbackUploadUrls).distinct()
        var lastError: Throwable? = null
        for (uploadUrl in uploadCandidates) {
            try {
                return measureUpload(uploadUrl, primary, onProgress)
            } catch (e: ServerHttpException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Upload test failed across all servers.")
    }

    private suspend fun measureUpload(
        uploadUrl: String,
        endpoint: SpeedTestEndpoint,
        onProgress: suspend (liveMbps: Double, fraction: Float) -> Unit
    ): TransferMeasurement {
        currentCoroutineContext().ensureActive()

        val chunk = ByteArray(32 * 1024) { idx -> ((idx * 31 + 17) and 0xFF).toByte() }
        val maxBytes = config.maxUploadBytes
        val maxDurationNs = config.maxUploadDurationMs * 1_000_000L
        var bytesWritten = 0L
        val startNs = System.nanoTime()
        var lastEmitNs = startNs

        val chunkPayloadBytes = 512 * 1024L // 512 KB per streaming upload burst
        val mediaType = "application/octet-stream".toMediaType()

        while (bytesWritten < maxBytes) {
            currentCoroutineContext().ensureActive()
            val elapsedBeforeBurstNs = System.nanoTime() - startNs
            if (elapsedBeforeBurstNs >= maxDurationNs) break

            val remainingBytes = (maxBytes - bytesWritten).coerceAtMost(chunkPayloadBytes)
            val requestBody = object : RequestBody() {
                override fun contentType() = mediaType
                override fun contentLength(): Long = remainingBytes

                override fun writeTo(sink: BufferedSink) {
                    var sent = 0L
                    while (sent < remainingBytes) {
                        val toWrite = minOf(chunk.size.toLong(), remainingBytes - sent).toInt()
                        sink.write(chunk, 0, toWrite)
                        sent += toWrite
                    }
                    sink.flush()
                }
            }

            val request = buildRequest(uploadUrl, endpoint, requestBody)

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw ServerHttpException(response.code, "upload")
                }
                response.body?.close()
            }

            bytesWritten += remainingBytes
            val nowNs = System.nanoTime()
            val elapsedNs = (nowNs - startNs).coerceAtLeast(1L)
            val seconds = elapsedNs / 1_000_000_000.0
            val liveMbps = (bytesWritten * 8.0) / (seconds * 1_000_000.0)
            val fraction = maxOf(
                elapsedNs.toFloat() / maxDurationNs.toFloat(),
                bytesWritten.toFloat() / maxBytes.toFloat()
            ).coerceIn(0f, 1f)

            if (nowNs - lastEmitNs >= 80_000_000L || fraction >= 1f) {
                onProgress(liveMbps, fraction)
                lastEmitNs = nowNs
            }
        }

        if (bytesWritten <= 0L) {
            throw IOException("Unable to upload test data to server.")
        }

        val totalSeconds = ((System.nanoTime() - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
        val finalMbps = (bytesWritten * 8.0) / (totalSeconds * 1_000_000.0)
        onProgress(finalMbps, 1f)
        return TransferMeasurement(mbps = finalMbps, bytesTransferred = bytesWritten)
    }
}
