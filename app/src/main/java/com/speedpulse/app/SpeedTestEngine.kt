package com.speedpulse.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class NetworkInfo(
    val connectionType: String = "Checking...",
    val ipAddress: String = "--",
    val isp: String = "--",
    val serverLocation: String = "Cloudflare Edge"
)

class SpeedTestEngine {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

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

    suspend fun measurePingAndJitter(
        onUpdate: (pingMs: Double, jitterMs: Double) -> Unit
    ): Pair<Double, Double> = withContext(Dispatchers.IO) {
        val pings = mutableListOf<Double>()
        repeat(6) {
            val start = System.nanoTime()
            try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("1.1.1.1", 443), 2500)
                }
                val rtt = (System.nanoTime() - start) / 1_000_000.0
                pings.add(rtt)
                val avg = pings.average()
                val jitter = calculateJitter(pings)
                withContext(Dispatchers.Main) {
                    onUpdate(avg, jitter)
                }
            } catch (_: Exception) {
                // Ignore transient failures
            }
        }
        val finalPing = if (pings.isNotEmpty()) pings.average() else 0.0
        val finalJitter = calculateJitter(pings)
        Pair(finalPing, finalJitter)
    }

    private fun calculateJitter(samples: List<Double>): Double {
        if (samples.size < 2) return 0.0
        var diffSum = 0.0
        for (i in 1 until samples.size) {
            diffSum += abs(samples[i] - samples[i - 1])
        }
        return diffSum / (samples.size - 1)
    }

    suspend fun measureDownloadSpeed(
        onProgress: (speedMbps: Double, progress: Float) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        val totalBytesTarget = 25_000_000L
        val url = "https://speed.cloudflare.com/__down?bytes=$totalBytesTarget"
        val request = Request.Builder().url(url).build()

        var totalBytesRead = 0L
        val startTime = System.nanoTime()
        var lastEmitTime = startTime
        var finalSpeed: Double

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Download failed: ${response.code}")
                val body = response.body ?: throw IOException("Empty response body")
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        totalBytesRead += bytesRead
                        val now = System.nanoTime()
                        val elapsedSec = (now - startTime) / 1_000_000_000.0
                        if (elapsedSec > 0.05 && (now - lastEmitTime) > 80_000_000L) {
                            val mbps = (totalBytesRead * 8.0) / (elapsedSec * 1_000_000.0)
                            val progress = (totalBytesRead.toFloat() / totalBytesTarget.toFloat()).coerceIn(0f, 1f)
                            withContext(Dispatchers.Main) {
                                onProgress(mbps, progress)
                            }
                            lastEmitTime = now
                        }
                        if (elapsedSec > 12.0) break
                    }
                }
            }
            val totalElapsed = ((System.nanoTime() - startTime) / 1_000_000_000.0).coerceAtLeast(0.1)
            finalSpeed = (totalBytesRead * 8.0) / (totalElapsed * 1_000_000.0)
            withContext(Dispatchers.Main) {
                onProgress(finalSpeed, 1f)
            }
        } catch (_: Exception) {
            finalSpeed = 0.0
        }
        finalSpeed
    }

    suspend fun measureUploadSpeed(
        onProgress: (speedMbps: Double, progress: Float) -> Unit
    ): Double = withContext(Dispatchers.IO) {
        val chunkCount = 4
        val chunkSize = 2_000_000
        val payload = ByteArray(chunkSize) { 0x42 }
        val mediaType = "application/octet-stream".toMediaType()
        val url = "https://speed.cloudflare.com/__up"

        var totalBytesSent = 0L
        val startTime = System.nanoTime()
        var finalSpeed = 0.0

        try {
            for (i in 1..chunkCount) {
                val requestBody = payload.toRequestBody(mediaType)
                val request = Request.Builder().url(url).post(requestBody).build()
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        totalBytesSent += chunkSize
                    }
                }
                val elapsedSec = ((System.nanoTime() - startTime) / 1_000_000_000.0).coerceAtLeast(0.05)
                val mbps = (totalBytesSent * 8.0) / (elapsedSec * 1_000_000.0)
                finalSpeed = mbps
                val progress = (i.toFloat() / chunkCount.toFloat()).coerceIn(0f, 1f)
                withContext(Dispatchers.Main) {
                    onProgress(mbps, progress)
                }
            }
        } catch (_: Exception) {
            finalSpeed = 0.0
        }
        finalSpeed
    }
}
