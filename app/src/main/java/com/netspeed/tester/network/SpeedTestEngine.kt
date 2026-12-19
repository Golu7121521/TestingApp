package com.netspeed.tester.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLException
import kotlin.math.abs
import kotlin.random.Random

/** Configurable endpoints and fixed parameters. Defaults use Cloudflare's public speed test endpoints. */
data class TestConfig(
    val serverName: String = "Cloudflare (HTTP)",
    val downloadBaseUrl: String = "https://speed.cloudflare.com/__down?bytes=",
    val downloadSizes: List<Int> = listOf(25_000_000, 10_000_000, 1_000_000),
    val uploadUrl: String = "https://speed.cloudflare.com/__up",
    val pingUrl: String = "https://speed.cloudflare.com/__down?bytes=0",
    val pingCount: Int = 10,
    val uploadSizes: List<Int> = listOf(8 * 1024 * 1024, 4 * 1024 * 1024, 1024 * 1024),
    val warmupMs: Long = 1_500,
    val connectTimeoutMs: Int = 8_000,
    val readTimeoutMs: Int = 8_000
)

enum class TestMode(val label: String) {
    FULL("Full"), DOWNLOAD("Download"), UPLOAD("Upload"), PING("Ping")
}

/** User-selectable parameters for one run. */
data class TestParams(
    val mode: TestMode = TestMode.FULL,
    val durationMs: Long = 10_000,
    val connections: Int = 4
)

enum class TestPhase { IDLE, PING, DOWNLOAD, UPLOAD, DONE }

data class TestUpdate(
    val phase: TestPhase,
    val liveBps: Double = 0.0,
    val avgBps: Double = 0.0,
    val progress: Float = 0f,
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val downloadBps: Double? = null,
    val downloadPeakBps: Double? = null,
    val uploadBps: Double? = null,
    val uploadPeakBps: Double? = null
)

data class SpeedTestResult(
    val downloadBps: Double?,
    val downloadPeakBps: Double?,
    val uploadBps: Double?,
    val uploadPeakBps: Double?,
    val pingMs: Double,
    val jitterMs: Double,
    val downloadBytes: Long,
    val uploadBytes: Long,
    val durationMs: Long,
    val serverName: String
)

class SpeedTestException(message: String, cause: Throwable? = null) : Exception(message, cause)

fun describeError(e: Throwable): String = when (e) {
    is UnknownHostException -> "Cannot reach the test server. Check your internet connection."
    is SocketTimeoutException -> "The connection timed out. The network may be too slow or unstable."
    is SSLException -> "Secure connection to the test server failed."
    is ConnectException -> "Could not connect to the test server."
    is IOException -> e.message?.let { "Network error: $it" } ?: "A network error occurred."
    else -> e.message ?: "An unexpected error occurred."
}

/**
 * Real HTTP-based speed test. Throughput is computed from bytes actually transferred.
 * The reported speed is the AVERAGE over the measured window (after warm-up); peak is also tracked.
 * "Ping" is HTTP request latency (time to receive a tiny response), not ICMP.
 */
class SpeedTestEngine(private val config: TestConfig = TestConfig()) {

    private data class Latency(val avg: Double, val jitter: Double, val location: String?)
    private data class Throughput(val avg: Double, val peak: Double, val bytes: Long)

    private val downloadSizeIdx = AtomicInteger(0)
    private val uploadSizeIdx = AtomicInteger(0)

    suspend fun run(params: TestParams, onUpdate: (TestUpdate) -> Unit): SpeedTestResult =
        withContext(Dispatchers.IO) {
            val started = System.nanoTime()
            downloadSizeIdx.set(0)
            uploadSizeIdx.set(0)
            val doDown = params.mode == TestMode.FULL || params.mode == TestMode.DOWNLOAD
            val doUp = params.mode == TestMode.FULL || params.mode == TestMode.UPLOAD
            val tpCount = (if (doDown) 1 else 0) + (if (doUp) 1 else 0)
            val pingW = if (tpCount == 0) 1f else 0.1f
            val tpW = if (tpCount == 0) 0f else (1f - pingW) / tpCount

            onUpdate(TestUpdate(TestPhase.PING, progress = 0f))
            val latency = measureLatency(params, pingW, onUpdate)
            var base = pingW
            val nextAfterPing = if (doDown) TestPhase.DOWNLOAD else if (doUp) TestPhase.UPLOAD else TestPhase.DONE
            onUpdate(TestUpdate(nextAfterPing, progress = base, pingMs = latency.avg, jitterMs = latency.jitter))

            var down: Throughput? = null
            var up: Throughput? = null
            if (doDown) {
                val r = measureThroughput(TestPhase.DOWNLOAD, params, base, tpW, onUpdate) { counter, deadline ->
                    downloadWorker(counter, deadline)
                }
                down = r
                base += tpW
                onUpdate(
                    TestUpdate(
                        if (doUp) TestPhase.UPLOAD else TestPhase.DONE, progress = base,
                        downloadBps = r.avg, downloadPeakBps = r.peak
                    )
                )
            }
            if (doUp) {
                val r = measureThroughput(TestPhase.UPLOAD, params, base, tpW, onUpdate) { counter, deadline ->
                    uploadWorker(counter, deadline)
                }
                up = r
            }
            onUpdate(TestUpdate(TestPhase.DONE, progress = 1f, uploadBps = up?.avg, uploadPeakBps = up?.peak))

            val server = config.serverName + (latency.location?.let { " · $it" } ?: "")
            SpeedTestResult(
                downloadBps = down?.avg, downloadPeakBps = down?.peak,
                uploadBps = up?.avg, uploadPeakBps = up?.peak,
                pingMs = latency.avg, jitterMs = latency.jitter,
                downloadBytes = down?.bytes ?: 0L, uploadBytes = up?.bytes ?: 0L,
                durationMs = (System.nanoTime() - started) / 1_000_000, serverName = server
            )
        }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = config.connectTimeoutMs
            readTimeout = config.readTimeoutMs
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
        }

    private suspend fun measureLatency(params: TestParams, pingW: Float, onUpdate: (TestUpdate) -> Unit): Latency {
        // In Ping-only mode the test runs for the selected duration; otherwise a quick fixed-count probe.
        val timed = params.mode == TestMode.PING
        val durationNs = params.durationMs * 1_000_000L
        val samples = ArrayList<Double>()
        var location: String? = null
        var lastError: Throwable? = null
        var failures = 0
        val startNs = System.nanoTime()
        var i = 0 // index 0 is an unmeasured warm-up (connection setup)
        while (true) {
            currentCoroutineContext().ensureActive()
            val elapsed = System.nanoTime() - startNs
            if (i > 0 && (if (timed) elapsed >= durationNs else i > config.pingCount)) break
            try {
                val conn = open(config.pingUrl)
                val t0 = System.nanoTime()
                val code = conn.responseCode
                if (code !in 200..299) throw IOException("Server returned HTTP $code")
                conn.inputStream.use { it.readBytes() }
                val ms = (System.nanoTime() - t0) / 1_000_000.0
                if (i == 0) {
                    location = conn.getHeaderField("cf-ray")?.substringAfterLast('-')?.takeIf { it.length in 2..4 }
                } else {
                    samples.add(ms)
                }
            } catch (e: IOException) {
                lastError = e
                failures++
                if (i == 0) throw SpeedTestException("Test failed: ${describeError(e)}", e)
                if (failures >= 5 && samples.isEmpty()) break
            }
            i++
            val frac = if (timed) (elapsed.toFloat() / durationNs).coerceIn(0f, 1f)
            else (i.toFloat() / config.pingCount).coerceIn(0f, 1f)
            val avgNow = if (samples.isEmpty()) null else samples.average()
            val jitNow = if (samples.size >= 2) samples.zipWithNext { x, y -> abs(x - y) }.average() else null
            onUpdate(TestUpdate(TestPhase.PING, progress = pingW * frac, pingMs = avgNow, jitterMs = jitNow))
            if (timed) delay(60)
        }
        if (samples.isEmpty()) {
            throw SpeedTestException(
                "Latency measurement failed: ${lastError?.let { describeError(it) } ?: "no response"}", lastError
            )
        }
        val jitter = if (samples.size >= 2) samples.zipWithNext { x, y -> abs(x - y) }.average() else 0.0
        return Latency(samples.average(), jitter, location)
    }

    private suspend fun measureThroughput(
        phase: TestPhase,
        params: TestParams,
        baseProgress: Float,
        weight: Float,
        onUpdate: (TestUpdate) -> Unit,
        worker: suspend (AtomicLong, Long) -> Unit
    ): Throughput = coroutineScope {
        val threads = params.connections.coerceIn(1, 8)
        val counter = AtomicLong(0)
        val errors = AtomicInteger(0)
        val lastError = AtomicReference<Throwable?>(null)
        val startNs = System.nanoTime()
        val durationNs = params.durationMs * 1_000_000L
        val warmupNs = minOf(config.warmupMs, params.durationMs * 15 / 100) * 1_000_000L
        val deadlineNs = startNs + durationNs

        val jobs = List(threads) {
            launch(Dispatchers.IO) {
                try {
                    worker(counter, deadlineNs)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError.set(e)
                    errors.incrementAndGet()
                }
            }
        }

        var warmBytes = -1L
        var warmNs = 0L
        var lastBytes = 0L
        var lastNs = startNs
        var smooth = 0.0
        var peak = 0.0
        var endNs = startNs
        while (true) {
            delay(150)
            val now = System.nanoTime()
            val bytes = counter.get()
            val dt = (now - lastNs) / 1e9
            if (dt > 0) {
                val inst = (bytes - lastBytes) / dt
                smooth = if (smooth == 0.0) inst else smooth * 0.7 + inst * 0.3
            }
            lastBytes = bytes
            lastNs = now
            if (warmBytes < 0 && now - startNs >= warmupNs) {
                warmBytes = bytes
                warmNs = now
            }
            if (warmBytes >= 0 && smooth > peak) peak = smooth
            val avgLive = if (warmBytes >= 0 && now - warmNs > 400_000_000L) {
                (bytes - warmBytes) / ((now - warmNs) / 1e9)
            } else {
                bytes / ((now - startNs) / 1e9)
            }
            val frac = ((now - startNs).toFloat() / durationNs).coerceIn(0f, 1f)
            onUpdate(
                TestUpdate(phase, liveBps = smooth, avgBps = avgLive, progress = baseProgress + weight * frac)
            )
            if (now >= deadlineNs || jobs.all { it.isCompleted }) {
                endNs = now
                break
            }
        }
        jobs.forEach { it.cancel() }
        jobs.joinAll()

        val total = counter.get()
        if (errors.get() >= threads || total == 0L) {
            val cause = lastError.get()
            val what = if (phase == TestPhase.DOWNLOAD) "Download" else "Upload"
            throw SpeedTestException(
                "$what test failed: ${cause?.let { describeError(it) } ?: "no data was transferred"}", cause
            )
        }
        val avg = if (warmBytes >= 0 && endNs - warmNs > 500_000_000L) {
            (total - warmBytes) / ((endNs - warmNs) / 1e9)
        } else {
            total / ((endNs - startNs) / 1e9)
        }
        Throughput(avg, maxOf(peak, avg), total)
    }

    private suspend fun downloadWorker(counter: AtomicLong, deadlineNs: Long) {
        val buf = ByteArray(128 * 1024)
        val sizes = config.downloadSizes
        while (currentCoroutineContext().isActive && System.nanoTime() < deadlineNs) {
            val idx = downloadSizeIdx.get().coerceAtMost(sizes.lastIndex)
            val conn = open(config.downloadBaseUrl + sizes[idx])
            try {
                val code = conn.responseCode
                if (code in SIZE_REJECTED && idx < sizes.lastIndex) {
                    downloadSizeIdx.compareAndSet(idx, idx + 1) // server refused this size, use a smaller one
                    continue
                }
                if (code !in 200..299) throw IOException("Server returned HTTP $code")
                conn.inputStream.use { input ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (System.nanoTime() >= deadlineNs) break
                        val n = input.read(buf)
                        if (n < 0) break
                        counter.addAndGet(n.toLong())
                    }
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private suspend fun uploadWorker(counter: AtomicLong, deadlineNs: Long) {
        val chunk = ByteArray(128 * 1024).also { Random.nextBytes(it) }
        val sizes = config.uploadSizes
        while (currentCoroutineContext().isActive && System.nanoTime() < deadlineNs) {
            val idx = uploadSizeIdx.get().coerceAtMost(sizes.lastIndex)
            val total = sizes[idx].toLong()
            val conn = open(config.uploadUrl).apply {
                requestMethod = "POST"
                doOutput = true
                setFixedLengthStreamingMode(total)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            var sent = 0L
            try {
                try {
                    val out = conn.outputStream
                    while (sent < total) {
                        currentCoroutineContext().ensureActive()
                        if (System.nanoTime() >= deadlineNs) return // finally disconnects; body left incomplete on purpose
                        val n = minOf(chunk.size.toLong(), total - sent).toInt()
                        out.write(chunk, 0, n)
                        sent += n
                        counter.addAndGet(n.toLong())
                    }
                    out.close()
                } catch (e: IOException) {
                    // server may reject an oversized body early; check for a size error and step down
                    val code = try { conn.responseCode } catch (_: IOException) { -1 }
                    if (code in SIZE_REJECTED && idx < sizes.lastIndex) {
                        counter.addAndGet(-sent)
                        uploadSizeIdx.compareAndSet(idx, idx + 1)
                        continue
                    }
                    throw e
                }
                val code = conn.responseCode
                if (code in SIZE_REJECTED && idx < sizes.lastIndex) {
                    counter.addAndGet(-sent)
                    uploadSizeIdx.compareAndSet(idx, idx + 1)
                    continue
                }
                if (code !in 200..299) throw IOException("Server returned HTTP $code")
                conn.inputStream.use { it.readBytes() }
            } finally {
                conn.disconnect()
            }
        }
    }
}

private val SIZE_REJECTED = setOf(400, 403, 413)
