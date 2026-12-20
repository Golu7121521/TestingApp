package com.netspeed.tester.network

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

/** M-Lab NDT7 (WebSocket) support: nearest-machine lookup plus download and upload streams. */
object MLab {
    private const val LOCATE = "https://locate.measurementlab.net/v2/nearest/ndt/ndt7"
    private const val PROTOCOL = "net.measurementlab.ndt.v7"
    private const val MAX_QUEUE = 2L * 1024 * 1024

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(0, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private fun request(url: String) = Request.Builder().url(url)
        .header("Sec-WebSocket-Protocol", PROTOCOL)
        .header("User-Agent", "NetSpeed-Android")
        .build()

    /** Asks the Locate API for the nearest NDT7 machine. Returns a ready-to-use TestServer, or null on failure. */
    suspend fun resolve(): TestServer? = withContext(Dispatchers.IO) {
        try {
            val conn = (URL(LOCATE).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("User-Agent", "NetSpeed-Android")
            }
            val body = try {
                if (conn.responseCode !in 200..299) return@withContext null
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
            val results = JSONObject(body).getJSONArray("results")
            for (i in 0 until results.length()) {
                val o = results.getJSONObject(i)
                val urls = o.optJSONObject("urls") ?: continue
                var dl: String? = null
                var ul: String? = null
                for (k in urls.keys()) {
                    if (!k.startsWith("wss")) continue
                    if (k.endsWith("/ndt/v7/download")) dl = urls.getString(k)
                    if (k.endsWith("/ndt/v7/upload")) ul = urls.getString(k)
                }
                if (dl == null || ul == null) continue
                val loc = o.optJSONObject("location")
                val place = listOfNotNull(
                    loc?.optString("city")?.takeIf { it.isNotBlank() },
                    loc?.optString("country")?.takeIf { it.isNotBlank() }
                ).joinToString(", ").ifBlank { "Nearest location" }
                val host = URI(dl).host
                return@withContext TestServer(
                    Servers.MLAB_ID, "M-Lab ($place)", place,
                    "https://$host/", "HEAD", listOf(dl), ul
                )
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private class EndListener(val done: CompletableDeferred<Throwable?>, val onData: (Long) -> Unit = {}) : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, bytes: ByteString) = onData(bytes.size.toLong())
        override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
            webSocket.close(1000, null)
            done.complete(null)
        }
        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { done.complete(null) }
        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { done.complete(t) }
    }

    /** Server streams binary messages; every received byte is counted. Ends when the server closes or at the deadline. */
    suspend fun download(url: String, counter: AtomicLong, deadlineNs: Long) {
        val done = CompletableDeferred<Throwable?>()
        val ws = client.newWebSocket(request(url), EndListener(done) { counter.addAndGet(it) })
        try {
            val ms = ((deadlineNs - System.nanoTime()) / 1_000_000).coerceAtLeast(0)
            val err = withTimeoutOrNull(ms) { done.await() }
            if (err != null) throw IOException(err.message ?: "M-Lab connection failed", err)
        } finally {
            ws.cancel()
        }
    }

    /** Client streams binary messages; bytes are counted once they have actually left the send queue. */
    suspend fun upload(url: String, counter: AtomicLong, deadlineNs: Long) {
        val done = CompletableDeferred<Throwable?>()
        val ws = client.newWebSocket(request(url), EndListener(done))
        try {
            val msg = Random.nextBytes(256 * 1024).toByteString()
            var enqueued = 0L
            var confirmed = 0L
            while (System.nanoTime() < deadlineNs && !done.isCompleted) {
                currentCoroutineContext().ensureActive()
                if (ws.queueSize() < MAX_QUEUE) {
                    if (!ws.send(msg)) break
                    enqueued += msg.size
                } else {
                    delay(5)
                }
                val sent = enqueued - ws.queueSize()
                if (sent > confirmed) {
                    counter.addAndGet(sent - confirmed)
                    confirmed = sent
                }
            }
            val err = if (done.isCompleted) done.await() else null
            if (err != null && confirmed == 0L) throw IOException(err.message ?: "M-Lab connection failed", err)
        } finally {
            ws.cancel()
        }
    }
}
