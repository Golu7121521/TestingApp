package com.netspeed.tester.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

/** Fixed engine parameters. Server endpoints live in [Servers]. */
data class TestConfig(
    val pingCount: Int = 10,
    val uploadSizes: List<Int> = listOf(8 * 1024 * 1024, 4 * 1024 * 1024, 1024 * 1024),
    val warmupMs: Long = 1_500,
    val connectTimeoutMs: Int = 8_000,
    val readTimeoutMs: Int = 8_000,
    val probeTimeoutMs: Int = 3_000
)

enum class TestMode(val label: String) {
    FULL("Full"), DOWNLOAD("Download"), UPLOAD("Upload"), PING("Ping")
}

/** User-selectable parameters for one run. */
data class TestParams(
    val mode: TestMode = TestMode.FULL,
    val durationMs: Long = 10_000,
    val connections: Int = 4,
    val serverId: String = Servers.AUTO
)

enum class TestPhase { IDLE, PING, DOWNLOAD, UPLOAD, DONE }

data class TestUpdate(
    val phase: TestPhase,
    val liveBps: Double = 0.0,
    val avgBps: Double = 0.0,
    val progress: Float = 0f,
    val note: String? = null,
    val serverName: String? = null,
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
 * "Ping" is HTTP request latency (time to receive response headers/body), not ICMP.
 */
class SpeedTestEngine(private val config: TestConfig = TestConfig()) {

    private data class Latency(val avg: Double, val jitter: Double, val location: String?)
    private data class Throughput(val avg: Double, val peak: Double, val bytes: Long)

    private val downloadIdx = AtomicInteger(0)
    private val uploadSizeIdx = AtomicInteger(0)

    suspend fun run(params: TestParams, onUpdate: (TestUpdate) -> Unit): SpeedTestResult =
        withContext(Dispatchers.IO) {
            val started = System.nanoTime()
            downloadIdx.set(0)
            uploadSizeIdx.set(0)
            val doDown = params.mode == TestMode.FULL || params.mode == TestMode.DOWNLOAD
            val doUp = params.mode == TestMode.FULL || params.mode == TestMode.UPLOAD
            val tpCount = (if (doDown) 1 else 0) + (if (doUp) 1 else 0)
            val pingW = if (tpCount == 0) 1f else 0.1f
            val tpW = if (tpCount == 0) 0f else (1f - pingW) / tpCount

            // ---- choose server ----
            val picked: TestServer = if (params.serverId == Servers.AUTO) {
                onUpdate(TestUpdate(TestPhase.PING, progress = 0f, note = "Finding best server..."))
                selectBest()
            } else {
                val chosen = Servers.byId(params.serverId)
                onUpdate(TestUpdate(TestPhase.PING, progress = 0f, note = "Checking ${chosen.name}..."))
                if (probe(chosen) != null) chosen else {
                    onUpdate(TestUpdate(TestPhase.PING, progress = 0f, note = "Server unreachable, finding best server..."))
                    selectBest()
                }
            }
            // M-Lab is a placeholder entry: look up the nearest NDT7 machine now (falls back to Cloudflare).
            val server: TestServer =
                if (picked.id == Servers.MLAB_ID) (MLab.resolve() ?: Servers.CLOUDFLARE) else picked
            val ndt = server.id == Servers.MLAB_ID
            // NDT7 is designed to saturate the link with a single stream; M-Lab also rate-limits parallel streams.
            val runParams = if (ndt) params.copy(connections = 1) else params
            val uploadUrl = server.uploadUrl ?: Servers.CLOUDFLARE.uploadUrl!!
            val serverLabel = server.name +
                if (doUp && server.uploadUrl == null) " (upload via ${Servers.CLOUDFLARE.name})" else ""
            onUpdate(TestUpdate(TestPhase.PING, progress = 0f, serverName = serverLabel))

            val latency = measureLatency(server, runParams, pingW, onUpdate)
            var base = pingW
            val nextAfterPing = if (doDown) TestPhase.DOWNLOAD else if (doUp) TestPhase.UPLOAD else TestPhase.DONE
            onUpdate(TestUpdate(nextAfterPing, progress = base, pingMs = latency.avg, jitterMs = latency.jitter))

            var down: Throughput? = null
            var up: Throughput? = null
            if (doDown) {
                val r = measureThroughput(TestPhase.DOWNLOAD, runParams, base, tpW, onUpdate) { counter, deadline ->
                    if (ndt) MLab.download(server.downloadUrls[0], counter, deadline)
                    else downloadWorker(server, counter, deadline)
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
                val r = measureThroughput(TestPhase.UPLOAD, runParams, base, tpW, onUpdate) { counter, deadline ->
                    if (ndt) MLab.upload(uploadUrl, counter, deadline)
                    else uploadWorker(uploadUrl, counter, deadline)
                }
                up = r
            }
            onUpdate(TestUpdate(TestPhase.DONE, progress = 1f, uploadBps = up?.avg, uploadPeakBps = up?.peak))

            val label = serverLabel + (latency.location?.let { " · $it" } ?: "")
            SpeedTestResult(
                downloadBps = down?.avg, downloadPeakBps = down?.peak,
                uploadBps = up?.avg, uploadPeakBps = up?.peak,
                pingMs = latency.avg, jitterMs = latency.jitter,
                downloadBytes = down?.bytes ?: 0L, uploadBytes = up?.bytes ?: 0L,
                durationMs = (System.nanoTime() - started) / 1_000_000, serverName = label
            )
        }

    private fun open(url: String, method: String = "GET", connectMs: Int = config.connectTimeoutMs, readMs: Int = config.readTimeoutMs): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectMs
            readTimeout = readMs
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
        }

    /** One timed request to the server's ping URL. Returns milliseconds. */
    private fun timedPing(server: TestServer, connectMs: Int, readMs: Int, onHeaders: (HttpURLConnection) -> Unit = {}): Double {
        val conn = open(server.pingUrl, server.pingMethod, connectMs, readMs)
        val t0 = System.nanoTime()
        val code = conn.responseCode
        if (code !in 200..299 && server.id != Servers.MLAB_ID) throw IOException("Server returned HTTP $code")
        if (server.pingMethod == "GET") {
            conn.inputStream.use { it.readBytes() }
        } else {
            try { conn.inputStream.close() } catch (_: IOException) {}
        }
        val ms = (System.nanoTime() - t0) / 1_000_000.0
        onHeaders(conn)
        return ms
    }

    /** Probe a server: 3 requests, use the faster of the last two (connection already warm). Null = unreachable. */
    private fun probe(server: TestServer): Double? = try {
        val t = config.probeTimeoutMs
        timedPing(server, t, t)
        val a = timedPing(server, t, t)
        val b = timedPing(server, t, t)
        minOf(a, b)
    } catch (e: IOException) {
        null
    }

    private suspend fun selectBest(): TestServer = coroutineScope {
        val results = Servers.all.filter { it.id != Servers.MLAB_ID }.map { s -> async(Dispatchers.IO) { s to probe(s) } }.awaitAll()
        results.filter { it.second != null }.minByOrNull { it.second ?: Double.MAX_VALUE }?.first
            ?: Servers.CLOUDFLARE
    }

    private suspend fun measureLatency(
        server: TestServer, params: TestParams, pingW: Float, onUpdate: (TestUpdate) -> Unit
    ): Latency {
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
                val ms = timedPing(server, config.connectTimeoutMs, config.readTimeoutMs) { conn ->
                    if (i == 0) {
                        location = conn.getHeaderField("cf-ray")?.substringAfterLast('-')?.takeIf { it.length in 2..4 }
                    }
                }
                if (i > 0) samples.add(ms)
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

    private suspend fun downloadWorker(server: TestServer, counter: AtomicLong, deadlineNs: Long) {
        val buf = ByteArray(128 * 1024)
        val urls = server.downloadUrls
        while (currentCoroutineContext().isActive && System.nanoTime() < deadlineNs) {
            val idx = downloadIdx.get().coerceAtMost(urls.lastIndex)
            val conn = open(urls[idx])
            try {
                val code = conn.responseCode
                if (code in SIZE_REJECTED && idx < urls.lastIndex) {
                    downloadIdx.compareAndSet(idx, idx + 1) // server refused this file, use a smaller one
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

    private suspend fun uploadWorker(uploadUrl: String, counter: AtomicLong, deadlineNs: Long) {
        val chunk = ByteArray(128 * 1024).also { Random.nextBytes(it) }
        val sizes = config.uploadSizes
        while (currentCoroutineContext().isActive && System.nanoTime() < deadlineNs) {
            val idx = uploadSizeIdx.get().coerceAtMost(sizes.lastIndex)
            val total = sizes[idx].toLong()
            val conn = open(uploadUrl, "POST").apply {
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

private val SIZE_REJECTED = setOf(400, 403, 404, 413)
