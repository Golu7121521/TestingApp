package com.speedtester.app

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.speedtester.app.databinding.ActivityMainBinding
import kotlinx.coroutines.*
import java.io.BufferedOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var testJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        updateNetworkStatus()

        binding.btnStartTest.setOnClickListener {
            if (testJob?.isActive == true) {
                stopSpeedTest()
            } else {
                startSpeedTest()
            }
        }
    }

    private fun updateNetworkStatus(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val capabilities = cm.getNetworkCapabilities(network)

        return when {
            capabilities == null -> {
                binding.tvNetworkType.text = "Offline"
                false
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                binding.tvNetworkType.text = "Connected via Wi-Fi"
                true
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                binding.tvNetworkType.text = "Connected via Mobile Data"
                true
            }
            else -> {
                binding.tvNetworkType.text = "Connected"
                true
            }
        }
    }

    private fun startSpeedTest() {
        if (!updateNetworkStatus()) {
            binding.tvStatus.text = getString(R.string.status_no_internet)
            return
        }

        binding.btnStartTest.text = getString(R.string.btn_stop)
        binding.tvPingValue.text = getString(R.string.default_value)
        binding.tvDownloadValue.text = getString(R.string.default_value)
        binding.tvUploadValue.text = getString(R.string.default_value)
        binding.tvLiveSpeed.text = getString(R.string.default_speed)
        binding.progressBar.progress = 0

        testJob = scope.launch {
            try {
                // 1. Ping Test
                binding.tvStatus.text = getString(R.string.status_ping)
                val pingMs = withContext(Dispatchers.IO) { measurePing() }
                binding.tvPingValue.text = String.format(Locale.US, "%.0f", pingMs)
                binding.progressBar.progress = 20

                // 2. Download Test
                binding.tvStatus.text = getString(R.string.status_download)
                val downloadMbps = withContext(Dispatchers.IO) {
                    measureDownload { liveMbps, progress ->
                        launch(Dispatchers.Main) {
                            binding.tvLiveSpeed.text = String.format(Locale.US, "%.1f", liveMbps)
                            binding.progressBar.progress = 20 + (progress * 0.45).toInt()
                        }
                    }
                }
                binding.tvDownloadValue.text = String.format(Locale.US, "%.1f", downloadMbps)
                binding.progressBar.progress = 65

                // 3. Upload Test
                binding.tvStatus.text = getString(R.string.status_upload)
                val uploadMbps = withContext(Dispatchers.IO) {
                    measureUpload { liveMbps, progress ->
                        launch(Dispatchers.Main) {
                            binding.tvLiveSpeed.text = String.format(Locale.US, "%.1f", liveMbps)
                            binding.progressBar.progress = 65 + (progress * 0.35).toInt()
                        }
                    }
                }
                binding.tvUploadValue.text = String.format(Locale.US, "%.1f", uploadMbps)
                binding.tvLiveSpeed.text = String.format(Locale.US, "%.1f", downloadMbps)
                binding.progressBar.progress = 100
                binding.tvStatus.text = getString(R.string.status_done)
            } catch (e: CancellationException) {
                binding.tvStatus.text = getString(R.string.status_stopped)
            } catch (e: Exception) {
                binding.tvStatus.text = getString(R.string.status_error)
            } finally {
                binding.btnStartTest.text = getString(R.string.btn_start)
            }
        }
    }

    private fun stopSpeedTest() {
        testJob?.cancel()
        binding.btnStartTest.text = getString(R.string.btn_start)
        binding.tvStatus.text = getString(R.string.status_stopped)
    }

    private fun measurePing(): Double {
        val attempts = 4
        var totalTime = 0L
        var validAttempts = 0

        for (i in 0 until attempts) {
            val start = System.nanoTime()
            val conn = URL("https://speed.cloudflare.com/__down?bytes=0").openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 5000
            conn.useCaches = false
            try {
                conn.connect()
                conn.responseCode
                val elapsedMs = (System.nanoTime() - start) / 1_000_000L
                if (i > 0) { // Skip first cold connection
                    totalTime += elapsedMs
                    validAttempts++
                }
            } finally {
                conn.disconnect()
            }
        }
        return if (validAttempts > 0) totalTime.toDouble() / validAttempts else 0.0
    }

    private suspend fun measureDownload(onProgress: (Double, Int) -> Unit): Double {
        val totalBytesTarget = 15_000_000L // 15 MB
        val conn = URL("https://speed.cloudflare.com/__down?bytes=$totalBytesTarget").openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.useCaches = false

        var totalBytesRead = 0L
        val startTime = System.nanoTime()
        var lastUpdate = startTime

        try {
            val input = conn.inputStream
            val buffer = ByteArray(16384)
            var bytesRead: Int

            while (input.read(buffer).also { bytesRead = it } != -1) {
                currentCoroutineContext().ensureActive()
                totalBytesRead += bytesRead
                val now = System.nanoTime()
                if (now - lastUpdate >= 200_000_000L) { // Update UI every 200ms
                    val seconds = (now - startTime) / 1_000_000_000.0
                    if (seconds > 0) {
                        val mbps = (totalBytesRead * 8.0) / (seconds * 1_000_000.0)
                        val pct = ((totalBytesRead * 100) / totalBytesTarget).toInt().coerceIn(0, 100)
                        onProgress(mbps, pct)
                    }
                    lastUpdate = now
                }
            }
            input.close()
        } finally {
            conn.disconnect()
        }

        val totalSeconds = (System.nanoTime() - startTime) / 1_000_000_000.0
        return if (totalSeconds > 0) (totalBytesRead * 8.0) / (totalSeconds * 1_000_000.0) else 0.0
    }

    private suspend fun measureUpload(onProgress: (Double, Int) -> Unit): Double {
        val totalBytesToSend = 5_000_000 // 5 MB
        val chunk = ByteArray(16384) { 0x41 }
        val conn = URL("https://speed.cloudflare.com/__up").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.doOutput = true
        conn.connectTimeout = 10000
        conn.readTimeout = 15000
        conn.setFixedLengthStreamingMode(totalBytesToSend)
        conn.setRequestProperty("Content-Type", "application/octet-stream")

        var totalBytesSent = 0
        val startTime = System.nanoTime()
        var lastUpdate = startTime

        try {
            val output = BufferedOutputStream(conn.outputStream)
            while (totalBytesSent < totalBytesToSend) {
                currentCoroutineContext().ensureActive()
                val toWrite = minOf(chunk.size, totalBytesToSend - totalBytesSent)
                output.write(chunk, 0, toWrite)
                totalBytesSent += toWrite

                val now = System.nanoTime()
                if (now - lastUpdate >= 200_000_000L) {
                    val seconds = (now - startTime) / 1_000_000_000.0
                    if (seconds > 0) {
                        val mbps = (totalBytesSent * 8.0) / (seconds * 1_000_000.0)
                        val pct = ((totalBytesSent * 100L) / totalBytesToSend).toInt().coerceIn(0, 100)
                        onProgress(mbps, pct)
                    }
                    lastUpdate = now
                }
            }
            output.flush()
            output.close()
            conn.responseCode
        } finally {
            conn.disconnect()
        }

        val totalSeconds = (System.nanoTime() - startTime) / 1_000_000_000.0
        return if (totalSeconds > 0) (totalBytesSent * 8.0) / (totalSeconds * 1_000_000.0) else 0.0
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
