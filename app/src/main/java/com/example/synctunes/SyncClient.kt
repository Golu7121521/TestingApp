package com.example.synctunes

import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs

/**
 * Runs on every phone (including the host phone, which connects to 127.0.0.1).
 * Measures the clock offset to the host, loads the song, and starts/pauses
 * at the host-scheduled time. Periodic ticks correct any drift.
 */
class SyncClient(
    private val hostAddress: String,
    private val onStatus: (String) -> Unit
) {
    private val main = Handler(Looper.getMainLooper())

    @Volatile private var socket: Socket? = null
    @Volatile private var writer: PrintWriter? = null
    @Volatile private var alive = false

    // Main-thread state
    private var player: MediaPlayer? = null
    private var prepared = false
    private var targetPlaying = false
    private var pendingStart = false
    private var generation = 0
    private var offset = 0L          // host clock minus local clock (ms)
    private var bestRtt = Long.MAX_VALUE

    fun connect() {
        alive = true
        Thread {
            try {
                val s = Socket()
                s.connect(InetSocketAddress(hostAddress, HostServer.CONTROL_PORT), 5000)
                socket = s
                writer = PrintWriter(s.getOutputStream(), true)
                status("Connected to $hostAddress")
                startPinging()

                val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                while (alive) {
                    val line = reader.readLine() ?: break
                    val msg = JSONObject(line)
                    main.post { if (alive) handle(msg) }
                }
                status("Disconnected from host")
            } catch (e: Exception) {
                status("Connection failed: ${e.message}")
            }
        }.start()
    }

    fun stop() {
        alive = false
        main.removeCallbacksAndMessages(null)
        try { socket?.close() } catch (_: Exception) {}
        try { player?.release() } catch (_: Exception) {}
        player = null
        prepared = false
        targetPlaying = false
    }

    private fun status(text: String) {
        main.post { if (alive) onStatus(text) }
    }

    private fun send(json: JSONObject) {
        val w = writer ?: return
        synchronized(w) { w.println(json.toString()) }
    }

    private fun startPinging() {
        Thread {
            var count = 0
            while (alive) {
                send(JSONObject().put("cmd", "ping").put("t1", System.currentTimeMillis()))
                count++
                try {
                    Thread.sleep(if (count < 10) 200L else 10_000L)
                } catch (_: InterruptedException) {
                    break
                }
            }
        }.start()
    }

    private fun handle(msg: JSONObject) {
        when (msg.optString("cmd")) {
            "load" -> loadSong(msg.getInt("port"))
            "pong" -> {
                val t3 = System.currentTimeMillis()
                val t1 = msg.getLong("t1")
                val t2 = msg.getLong("t2")
                val rtt = t3 - t1
                if (rtt < bestRtt) {
                    bestRtt = rtt
                    offset = t2 - (t1 + rtt / 2)
                }
            }
            "play" -> schedulePlay(msg.getLong("pos"), msg.getLong("at"))
            "pause" -> schedulePause(msg.getLong("at"))
            "tick" -> onTick(msg)
        }
    }

    private fun loadSong(port: Int) {
        player?.release()
        prepared = false
        targetPlaying = false
        pendingStart = false
        generation++

        val mp = MediaPlayer()
        player = mp
        mp.setOnPreparedListener {
            prepared = true
            status("Song ready. Waiting for the host to press Play.")
        }
        mp.setOnErrorListener { _, what, extra ->
            status("Player error: $what / $extra")
            true
        }
        try {
            mp.setDataSource("http://$hostAddress:$port/song")
            mp.prepareAsync()
        } catch (e: Exception) {
            status("Could not load song: ${e.message}")
        }
    }

    private fun schedulePlay(pos: Long, at: Long) {
        val mp = player ?: return
        if (!prepared) return
        targetPlaying = true
        pendingStart = true
        val gen = ++generation

        mp.setOnSeekCompleteListener {
            mp.setOnSeekCompleteListener(null)
            val delay = (at - offset) - System.currentTimeMillis()
            main.postDelayed({
                if (alive && gen == generation && targetPlaying) {
                    pendingStart = false
                    try { mp.start() } catch (_: Exception) {}
                }
            }, delay.coerceAtLeast(0L))
        }

        try {
            if (mp.isPlaying) mp.pause()
            mp.seekTo(pos.toInt())
        } catch (_: Exception) {}
    }

    private fun schedulePause(at: Long) {
        val mp = player ?: return
        targetPlaying = false
        pendingStart = false
        val gen = ++generation
        val delay = (at - offset) - System.currentTimeMillis()
        main.postDelayed({
            if (alive && gen == generation) {
                try { if (mp.isPlaying) mp.pause() } catch (_: Exception) {}
            }
        }, delay.coerceAtLeast(0L))
    }

    private fun onTick(msg: JSONObject) {
        val mp = player ?: return
        if (!prepared) return

        val hostPlaying = msg.getBoolean("playing")
        val hostNow = System.currentTimeMillis() + offset
        // Host sends its base position and the host time it refers to
        val expected = msg.getLong("pos") + maxOf(0L, hostNow - msg.getLong("ht"))

        if (hostPlaying && !targetPlaying) {
            schedulePlay(expected + 300, hostNow + 300)
            return
        }
        if (!hostPlaying && targetPlaying) {
            schedulePause(hostNow)
            return
        }
        if (hostPlaying && targetPlaying && !pendingStart) {
            try {
                if (mp.isPlaying) {
                    val local = mp.currentPosition.toLong()
                    if (abs(local - expected) > 150) {
                        mp.seekTo(expected.toInt())
                    }
                }
            } catch (_: Exception) {}
        }
    }
}
