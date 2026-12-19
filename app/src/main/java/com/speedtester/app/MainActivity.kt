package com.speedtester.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import java.util.Random
import java.util.concurrent.atomic.AtomicLong

class MainActivity : Activity() {

    private val ui = Handler(Looper.getMainLooper())
    private lateinit var gauge: GaugeView
    private lateinit var status: TextView
    private lateinit var startButton: Button
    private lateinit var pingValue: TextView
    private lateinit var jitterValue: TextView
    private lateinit var downValue: TextView
    private lateinit var upValue: TextView

    @Volatile private var running = false

    private val downUrl = "https://speed.cloudflare.com/__down?bytes=50000000"
    private val pingUrl = "https://speed.cloudflare.com/__down?bytes=0"
    private val upUrl = "https://speed.cloudflare.com/__up"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0E1621"))
            setPadding(dp(20), dp(40), dp(20), dp(24))
        }

        root.addView(TextView(this).apply {
            text = "Speed Tester"
            setTextColor(Color.WHITE)
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })
        root.addView(TextView(this).apply {
            text = "Check your internet connection speed"
            setTextColor(Color.parseColor("#8CA0B8"))
            textSize = 14f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(8))
        })

        gauge = GaugeView(this)
        root.addView(gauge, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        status = TextView(this).apply {
            text = "Tap START to begin"
            setTextColor(Color.parseColor("#8CA0B8"))
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(16))
        }
        root.addView(status)

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        pingValue = statCard(row1, "PING (ms)")
        jitterValue = statCard(row1, "JITTER (ms)")
        root.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(10), 0, dp(20))
        }
        downValue = statCard(row2, "DOWNLOAD (Mbps)")
        upValue = statCard(row2, "UPLOAD (Mbps)")
        root.addView(row2)

        startButton = Button(this).apply {
            text = "START"
            setTextColor(Color.parseColor("#0E1621"))
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E5A8"))
                cornerRadius = dp(28).toFloat()
            }
            setOnClickListener { startTest() }
        }
        root.addView(startButton, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56)))

        setContentView(root)
    }

    private fun statCard(parent: LinearLayout, title: String): TextView {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#17232F"))
                cornerRadius = dp(14).toFloat()
            }
        }
        card.addView(TextView(this).apply {
            text = title
            setTextColor(Color.parseColor("#8CA0B8"))
            textSize = 11f
            gravity = Gravity.CENTER
        })
        val value = TextView(this).apply {
            text = "--"
            setTextColor(Color.WHITE)
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        card.addView(value)
        val lp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        lp.setMargins(dp(5), 0, dp(5), 0)
        parent.addView(card, lp)
        return value
    }

    private fun post(block: () -> Unit) = ui.post(block)

    private fun startTest() {
        if (running) return
        running = true
        startButton.isEnabled = false
        startButton.alpha = 0.5f
        startButton.text = "TESTING..."
        listOf(pingValue, jitterValue, downValue, upValue).forEach { it.text = "--" }
        gauge.value = 0f

        Thread {
            try {
                // Ping
                post { gauge.caption = "Ping"; status.text = "Measuring ping..." }
                val times = ArrayList<Long>()
                repeat(6) {
                    if (!running) return@repeat
                    val t0 = System.nanoTime()
                    val c = URL(pingUrl).openConnection() as HttpURLConnection
                    c.connectTimeout = 6000
                    c.readTimeout = 6000
                    try {
                        c.inputStream.use { it.readBytes() }
                    } finally {
                        c.disconnect()
                    }
                    if (it > 0) times.add((System.nanoTime() - t0) / 1_000_000)
                }
                if (times.isEmpty()) throw IllegalStateException("No response from server")
                val ping = times.min()
                val jitter = if (times.size > 1)
                    times.zipWithNext { a, b -> Math.abs(a - b) }.average().toLong() else 0L
                post { pingValue.text = ping.toString(); jitterValue.text = jitter.toString() }

                // Download
                post { gauge.caption = "Download"; status.text = "Testing download speed..." }
                val down = runTransfer(10_000, 4, ::downloadWorker)
                post { downValue.text = fmt(down) }

                // Upload
                post { gauge.caption = "Upload"; status.text = "Testing upload speed..." }
                val up = runTransfer(8_000, 3, ::uploadWorker)
                post { upValue.text = fmt(up); gauge.value = up.toFloat() }

                post {
                    gauge.caption = "Done"
                    status.text = "Test complete"
                }
            } catch (e: Exception) {
                post {
                    gauge.value = 0f
                    gauge.caption = "Error"
                    status.text = "Test failed. Check your internet connection."
                }
            } finally {
                running = false
                post {
                    startButton.isEnabled = true
                    startButton.alpha = 1f
                    startButton.text = "START AGAIN"
                }
            }
        }.start()
    }

    private fun fmt(v: Double) = if (v >= 100) String.format("%.0f", v) else String.format("%.1f", v)

    private fun runTransfer(
        durationMs: Long,
        threads: Int,
        worker: (AtomicLong, Long) -> Unit
    ): Double {
        val counter = AtomicLong(0)
        val start = System.nanoTime()
        val deadline = start + durationMs * 1_000_000
        val warmupNs = 1_500L * 1_000_000
        val pool = (1..threads).map {
            Thread {
                try { worker(counter, deadline) } catch (_: Exception) { }
            }.also { t -> t.start() }
        }

        var lastBytes = 0L
        var lastTime = start
        var smooth = 0.0
        var warmBytes = -1L
        var warmTime = 0L
        while (System.nanoTime() < deadline && running) {
            Thread.sleep(250)
            val now = System.nanoTime()
            val bytes = counter.get()
            val inst = (bytes - lastBytes) * 8.0 / ((now - lastTime) / 1e9) / 1e6
            smooth = if (smooth == 0.0) inst else smooth * 0.6 + inst * 0.4
            lastBytes = bytes
            lastTime = now
            if (warmBytes < 0 && now - start >= warmupNs) {
                warmBytes = bytes
                warmTime = now
            }
            val shown = smooth.toFloat()
            post { gauge.value = shown }
        }
        val end = System.nanoTime()
        val endBytes = counter.get()
        pool.forEach { it.join(3000) }

        if (endBytes == 0L) throw IllegalStateException("No data transferred")
        return if (warmBytes >= 0 && end > warmTime) {
            (endBytes - warmBytes) * 8.0 / ((end - warmTime) / 1e9) / 1e6
        } else {
            endBytes * 8.0 / ((end - start) / 1e9) / 1e6
        }
    }

    private fun downloadWorker(counter: AtomicLong, deadline: Long) {
        val buf = ByteArray(64 * 1024)
        while (System.nanoTime() < deadline && running) {
            val c = URL(downUrl).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            try {
                c.inputStream.use { s ->
                    while (running) {
                        val n = s.read(buf)
                        if (n < 0) break
                        counter.addAndGet(n.toLong())
                        if (System.nanoTime() >= deadline) break
                    }
                }
            } finally {
                c.disconnect()
            }
        }
    }

    private fun uploadWorker(counter: AtomicLong, deadline: Long) {
        val chunk = ByteArray(64 * 1024).also { Random().nextBytes(it) }
        val total = 8 * 1024 * 1024
        while (System.nanoTime() < deadline && running) {
            val c = URL(upUrl).openConnection() as HttpURLConnection
            c.connectTimeout = 8000
            c.readTimeout = 8000
            c.requestMethod = "POST"
            c.doOutput = true
            c.setFixedLengthStreamingMode(total)
            try {
                c.outputStream.use { out ->
                    var sent = 0
                    while (sent < total && running) {
                        out.write(chunk)
                        sent += chunk.size
                        counter.addAndGet(chunk.size.toLong())
                        if (System.nanoTime() >= deadline) return
                    }
                }
                c.responseCode
            } finally {
                c.disconnect()
            }
        }
    }
}
