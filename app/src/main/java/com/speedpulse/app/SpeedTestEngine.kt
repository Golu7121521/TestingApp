package com.speedpulse.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.min

/**
 * All tunable knobs for the speed test in one place.
 * Longer durations = more samples = more stable, accurate numbers.
 */
object TestConfig {
    const val SERVER_HOST = "speed.cloudflare.com"

    const val PING_SAMPLES = 12            // first sample is a warm-up and is discarded

    const val DOWNLOAD_STREAMS = 8         // parallel TCP connections; more needed to fill fast (5G / fibre) links
    const val DOWNLOAD_TOTAL_MS = 12_000L
    const val DOWNLOAD_CHUNK_BYTES = 10_000_000

    const val UPLOAD_STREAMS = 6
    const val UPLOAD_TOTAL_MS = 10_000L
    const val UPLOAD_CHUNK_BYTES = 4_000_000

    const val WARMUP_MS = 2_000L           // ignore TCP slow-start / TLS ramp-up at the beginning
    const val TICK_MS = 150L               // live UI update interval
}

data class NetworkInfo(
    val connectionType: String = "Checking...",
    val ipAddress: String = "--",
    val isp: String = "--",
    val serverLocation: String = "Cloudflare Edge"
)

class SpeedTestEngine {

    // HTTP/1.1 so each stream gets its own TCP connection (HTTP/2 would multiplex them over one,
    // which can under-report throughput). Accept-Encoding is identity so we count the raw bytes
    // that actually cross the network, not decompressed bytes.
    private val client = OkHttpClient.Builder()
        .protocols(listOf(Protocol.HTTP_1_1))
        .connectionPool(ConnectionPool(8, 5, TimeUnit.MINUTES))
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun methodSummary(): String {
        val dlSec = (TestConfig.DOWNLOAD_TOTAL_MS - TestConfig.WARMUP_MS) / 1000
        val ulSec = (TestConfig.UPLOAD_TOTAL_MS - TestConfig.WARMUP_MS) / 1000
        return "Ping: median of ${TestConfig.PING_SAMPLES - 1} samples  •  " +
            "Download: ${TestConfig.DOWNLOAD_STREAMS} streams, ${dlSec}s  •  " +
            "Upload: ${TestConfig.UPLOAD_STREAMS} streams, ${ulSec}s"
    }

    fun getConnectionType(context: Context): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Unknown"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
    }

    suspend fun fetchNetworkInfo(context: Context): NetworkInfo = withContext(Dispatchers.IO) {
        val connType = getConnectionType(context)
        try {
            val request = Request.Builder().url("https://ipwho.is/").build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val bodyStr = response.body?.string().orEmpty()
                    val json = JSONObject(bodyStr)
                    if (json.optBoolean("success", false)) {
                        val ip = json.optString("ip", "--")
                        val connectionObj = json.optJSONObject("connection")
                        val isp = connectionObj?.optString("isp", "--") ?: "--"
                        val city = json.optString("city", "")
                        val country = json.optString("country_code", "")
                        val loc = listOf(city, country).filter { it.isNotBlank() }.joinToString(", ")
                        return@withContext NetworkInfo(
                            connectionType = connType,
                            ipAddress = ip,
                            isp = isp,
                            serverLocation = if (loc.isNotBlank()) "Cloudflare • $loc" else "Cloudflare Edge"
                        )
                    }
                }
            }
        } catch (_: Exception) {
            // Keep fallback info
        }
        NetworkInfo(connectionType = connType, ipAddress = "Unavailable", isp = "Unavailable", serverLocation = "Cloudflare Edge")
    }

    // ---------------------------------------------------------------- PING / JITTER

    suspend fun measurePingAndJitter(
        onUpdate: (pingMs: Double, jitterMs: Double) -> Unit
    ): Pair<Double, Double> = withContext(Dispatchers.IO) {
        // Resolve DNS once up-front so the lookup time is not counted as ping.
        val address = resolveServer()
        val samples = mutableListOf<Double>()
        var isWarmup = true

        for (i in 0 until TestConfig.PING_SAMPLES) {
            val rtt = tcpConnectRtt(address) ?: continue
            if (isWarmup) {          // first handshake is usually slower (cold path), drop it
                isWarmup = false
                continue
            }
            samples.add(rtt)
            val median = median(samples)
            val jitter = calculateJitter(samples)
            withContext(Dispatchers.Main) { onUpdate(median, jitter) }
        }
        Pair(median(samples), calculateJitter(samples))
    }

    private fun resolveServer(): InetSocketAddress = try {
        InetSocketAddress(InetAddress.getByName(TestConfig.SERVER_HOST), 443)
    } catch (_: Exception) {
        InetSocketAddress("1.1.1.1", 443)
    }

    private fun tcpConnectRtt(address: InetSocketAddress): Double? {
        val start = System.nanoTime()
        return try {
            Socket().use { it.connect(address, 2500) }
            (System.nanoTime() - start) / 1_000_000.0
        } catch (_: Exception) {
            null
        }
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2.0 else sorted[mid]
    }

    /** Mean absolute difference between consecutive samples (RFC 3550 style jitter, simplified). */
    private fun calculateJitter(samples: List<Double>): Double {
        if (samples.size < 2) return 0.0
        var diffSum = 0.0
        for (i in 1 until samples.size) {
            diffSum += abs(samples[i] - samples[i - 1])
        }
        return diffSum / (samples.size - 1)
    }

    // ---------------------------------------------------------------- LOADED LATENCY (bufferbloat)

    /** Runs a transfer while sampling TCP RTT in parallel. Returns (transfer result, median loaded RTT). */
    private suspend fun <T> withLoadedLatency(transfer: suspend () -> T): Pair<T, Double> = coroutineScope {
        val active = AtomicBoolean(true)
        val latency = async(Dispatchers.IO) { collectLoadedLatency(active) }
        val result = try {
            transfer()
        } finally {
            active.set(false)
        }
        Pair(result, latency.await())
    }

    private suspend fun collectLoadedLatency(active: AtomicBoolean): Double {
        val address = resolveServer()
        val samples = mutableListOf<Double>()
        while (active.get()) {
            tcpConnectRtt(address)?.let { samples.add(it) }
            delay(300)
        }
        // Drop the first sample: it is usually the handshake that starts under the ramp-up.
        return if (samples.size > 1) median(samples.drop(1)) else median(samples)
    }

    suspend fun measureDownloadLoaded(
        onProgress: (speedMbps: Double, progress: Float) -> Unit
    ): Pair<Double, Double> = withLoadedLatency { measureDownloadSpeed(onProgress) }

    suspend fun measureUploadLoaded(
        onProgress: (speedMbps: Double, progress: Float) -> Unit
    ): Pair<Double, Double> = withLoadedLatency { measureUploadSpeed(onProgress) }

    // ---------------------------------------------------------------- DOWNLOAD

    suspend fun measureDownloadSpeed(
        onProgress: (speedMbps: Double, progress: Float) -> Unit
    ): Double = timedTransfer(
        totalMs = TestConfig.DOWNLOAD_TOTAL_MS,
        streams = TestConfig.DOWNLOAD_STREAMS,
        onProgress = onProgress
    ) { counter, shouldStop, track -> downloadWorker(counter, shouldStop, track) }

    private fun downloadWorker(counter: AtomicLong, shouldStop: () -> Boolean, track: (Call) -> Unit) {
        val url = "https://${TestConfig.SERVER_HOST}/__down?bytes=${TestConfig.DOWNLOAD_CHUNK_BYTES}"
        val buffer = ByteArray(256 * 1024)
        while (!shouldStop()) {
            val request = Request.Builder()
                .url(url)
                .header("Accept-Encoding", "identity")
                .header("Cache-Control", "no-cache")
                .build()
            val call = client.newCall(request)
            track(call)
            var ok = true
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        ok = false
                        return@use
                    }
                    val input = response.body?.byteStream()
                    if (input == null) {
                        ok = false
                        return@use
                    }
                    while (!shouldStop()) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        counter.addAndGet(n.toLong())
                    }
                }
            } catch (_: IOException) {
                ok = false   // includes our own cancel() at the end of the test
            }
            if (!ok) break
        }
    }

    // ---------------------------------------------------------------- UPLOAD

    suspend fun measureUploadSpeed(
        onProgress: (speedMbps: Double, progress: Float) -> Unit
    ): Double = timedTransfer(
        totalMs = TestConfig.UPLOAD_TOTAL_MS,
        streams = TestConfig.UPLOAD_STREAMS,
        onProgress = onProgress
    ) { counter, shouldStop, track -> uploadWorker(counter, shouldStop, track) }

    private fun uploadWorker(counter: AtomicLong, shouldStop: () -> Boolean, track: (Call) -> Unit) {
        val url = "https://${TestConfig.SERVER_HOST}/__up"
        while (!shouldStop()) {
            val body = CountingUploadBody(TestConfig.UPLOAD_CHUNK_BYTES.toLong(), counter, shouldStop)
            val call = client.newCall(Request.Builder().url(url).post(body).build())
            track(call)
            var ok = true
            try {
                call.execute().use { response -> ok = response.isSuccessful }
            } catch (_: IOException) {
                ok = false
            }
            if (!ok) break
        }
    }

    /** Request body that counts bytes as they are actually written to the socket. */
    private class CountingUploadBody(
        private val size: Long,
        private val counter: AtomicLong,
        private val shouldStop: () -> Boolean
    ) : RequestBody() {
        private val chunk = ByteArray(16 * 1024) { 0x42 }

        override fun contentType() = "application/octet-stream".toMediaType()
        override fun contentLength(): Long = size

        override fun writeTo(sink: BufferedSink) {
            var remaining = size
            while (remaining > 0 && !shouldStop()) {
                val n = min(remaining, chunk.size.toLong()).toInt()
                sink.write(chunk, 0, n)
                counter.addAndGet(n.toLong())
                remaining -= n
            }
        }
    }

    // ---------------------------------------------------------------- SHARED TIMING ENGINE

    /**
     * Runs [streams] parallel workers for a fixed [totalMs] window.
     *
     * - The first WARMUP_MS are discarded (TCP slow-start, TLS handshake, buffer fill).
     * - The final number is bytes / time over the steady-state window only.
     * - Live values are a smoothed instantaneous rate, sampled every TICK_MS.
     */
    private suspend fun timedTransfer(
        totalMs: Long,
        streams: Int,
        onProgress: (speedMbps: Double, progress: Float) -> Unit,
        worker: (AtomicLong, () -> Boolean, (Call) -> Unit) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        val bytes = AtomicLong(0L)
        val stop = AtomicBoolean(false)
        val calls = CopyOnWriteArrayList<Call>()

        val startNs = System.nanoTime()
        val warmupTargetNs = startNs + TestConfig.WARMUP_MS * 1_000_000L
        val deadlineNs = startNs + totalMs * 1_000_000L
        val shouldStop: () -> Boolean = { stop.get() || System.nanoTime() >= deadlineNs }

        var warmupBytes = -1L
        var warmupNs = 0L
        var windowBytes = 0L
        var windowEndNs = startNs
        var smoothed = 0.0
        var lastNs = startNs
        var lastBytes = 0L

        coroutineScope {
            val jobs = List(streams) {
                launch(Dispatchers.IO) {
                    try {
                        worker(bytes, shouldStop) { call -> calls.add(call) }
                    } catch (_: Exception) {
                        // A failing stream just stops contributing; others keep going.
                    }
                }
            }

            while (true) {
                delay(TestConfig.TICK_MS)
                val now = System.nanoTime()
                val total = bytes.get()

                if (warmupBytes < 0 && now >= warmupTargetNs) {
                    warmupBytes = total
                    warmupNs = now
                }

                val stopping = shouldStop()

                val dt = (now - lastNs) / 1_000_000_000.0
                if (dt > 0) {
                    val instMbps = (total - lastBytes) * 8.0 / (dt * 1_000_000.0)
                    smoothed = if (smoothed == 0.0) instMbps else smoothed * 0.7 + instMbps * 0.3
                }
                lastNs = now
                lastBytes = total
                windowBytes = total
                windowEndNs = now

                val progress = ((now - startNs).toDouble() / (totalMs * 1_000_000.0))
                    .toFloat().coerceIn(0f, 1f)
                withContext(Dispatchers.Main) { onProgress(smoothed, progress) }

                if (stopping) break
            }

            stop.set(true)
            calls.forEach { it.cancel() }
            jobs.joinAll()
        }

        val measuredBytes = windowBytes - (if (warmupBytes >= 0) warmupBytes else 0L)
        val measuredNs = windowEndNs - (if (warmupBytes >= 0) warmupNs else startNs)
        if (measuredBytes <= 0 || measuredNs <= 0) {
            0.0
        } else {
            measuredBytes * 8.0 / (measuredNs / 1_000_000_000.0) / 1_000_000.0
        }
    }
}
