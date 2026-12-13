package com.example.synctunes

import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.PrintWriter
import java.io.RandomAccessFile
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.min

/**
 * Runs on the host phone.
 * - Control server (TCP 8765): sends play/pause/tick messages to every device.
 * - File server (TCP 8766): serves the song over HTTP with Range support.
 * The host phone also connects to its own control server, so it plays in sync too.
 */
class HostServer(
    private val songFile: File,
    private val mimeType: String,
    private val onLog: (String) -> Unit
) {
    companion object {
        const val CONTROL_PORT = 8765
        const val FILE_PORT = 8766
    }

    private val pool = Executors.newCachedThreadPool()
    private val writers = CopyOnWriteArrayList<PrintWriter>()

    @Volatile private var running = false
    private var controlServer: ServerSocket? = null
    private var fileServer: ServerSocket? = null

    // Playback state on the host clock
    @Volatile var playing = false
        private set
    @Volatile private var basePos = 0L     // song position (ms) at baseTime
    @Volatile private var baseTime = 0L    // host clock time (ms) that basePos refers to

    fun start() {
        controlServer = ServerSocket(CONTROL_PORT)
        fileServer = ServerSocket(FILE_PORT)
        running = true
        pool.execute { acceptLoop(controlServer!!) { handleControl(it) } }
        pool.execute { acceptLoop(fileServer!!) { handleFile(it) } }
        pool.execute { tickLoop() }
    }

    fun play() {
        pool.execute { doPlay() }
    }

    fun pause() {
        pool.execute { doPause() }
    }

    fun stop() {
        running = false
        try { controlServer?.close() } catch (_: Exception) {}
        try { fileServer?.close() } catch (_: Exception) {}
        for (w in writers) {
            try { w.close() } catch (_: Exception) {}
        }
        writers.clear()
        pool.shutdownNow()
    }

    @Synchronized
    private fun doPlay() {
        if (playing) return
        // Start 800 ms in the future so every phone has time to receive the command
        val at = System.currentTimeMillis() + 800
        playing = true
        baseTime = at
        broadcast(JSONObject().put("cmd", "play").put("pos", basePos).put("at", at))
    }

    @Synchronized
    private fun doPause() {
        if (!playing) return
        val at = System.currentTimeMillis() + 300
        val pos = currentPos(at)
        playing = false
        basePos = pos
        baseTime = at
        broadcast(JSONObject().put("cmd", "pause").put("at", at))
    }

    private fun currentPos(now: Long): Long =
        if (playing) basePos + maxOf(0L, now - baseTime) else basePos

    private fun tickJson(): JSONObject =
        JSONObject()
            .put("cmd", "tick")
            .put("playing", playing)
            .put("pos", basePos)
            .put("ht", baseTime)

    private fun broadcast(msg: JSONObject) {
        for (w in writers) {
            send(w, msg)
        }
    }

    private fun send(w: PrintWriter, msg: JSONObject) {
        synchronized(w) {
            w.println(msg.toString())
            if (w.checkError()) writers.remove(w)
        }
    }

    private fun acceptLoop(server: ServerSocket, handler: (Socket) -> Unit) {
        while (running) {
            try {
                val s = server.accept()
                pool.execute {
                    try {
                        handler(s)
                    } catch (_: Exception) {
                    } finally {
                        try { s.close() } catch (_: Exception) {}
                    }
                }
            } catch (e: Exception) {
                if (running) onLog("Server error: ${e.message}")
                break
            }
        }
    }

    private fun handleControl(socket: Socket) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
        val writer = PrintWriter(socket.getOutputStream(), true)
        writers.add(writer)
        val remote = socket.inetAddress.hostAddress ?: "unknown"
        if (!socket.inetAddress.isLoopbackAddress) onLog("Device connected: $remote")
        try {
            send(writer, JSONObject().put("cmd", "load").put("port", FILE_PORT))
            send(writer, tickJson())
            while (running) {
                val line = reader.readLine() ?: break
                val msg = JSONObject(line)
                if (msg.optString("cmd") == "ping") {
                    send(
                        writer,
                        JSONObject()
                            .put("cmd", "pong")
                            .put("t1", msg.getLong("t1"))
                            .put("t2", System.currentTimeMillis())
                    )
                }
            }
        } finally {
            writers.remove(writer)
            if (!socket.inetAddress.isLoopbackAddress) onLog("Device disconnected: $remote")
        }
    }

    private fun handleFile(socket: Socket) {
        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
        var range: String? = null
        var line = reader.readLine()
        while (!line.isNullOrEmpty()) {
            if (line.startsWith("Range:", ignoreCase = true)) {
                range = line.substringAfter(":").trim()
            }
            line = reader.readLine()
        }

        val len = songFile.length()
        var start = 0L
        var end = len - 1
        val r = range
        val partial = r != null && r.startsWith("bytes=")
        if (partial && r != null) {
            val spec = r.removePrefix("bytes=").split("-")
            start = spec.getOrNull(0)?.toLongOrNull() ?: 0L
            end = spec.getOrNull(1)?.takeIf { it.isNotEmpty() }?.toLongOrNull()?.let { min(it, len - 1) }
                ?: (len - 1)
        }

        val out = socket.getOutputStream()
        val header = StringBuilder()
        header.append(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
        header.append("Content-Type: $mimeType\r\n")
        header.append("Accept-Ranges: bytes\r\n")
        header.append("Content-Length: ${end - start + 1}\r\n")
        if (partial) header.append("Content-Range: bytes $start-$end/$len\r\n")
        header.append("Connection: close\r\n\r\n")
        out.write(header.toString().toByteArray())

        RandomAccessFile(songFile, "r").use { raf ->
            raf.seek(start)
            val buf = ByteArray(64 * 1024)
            var remaining = end - start + 1
            while (remaining > 0) {
                val n = raf.read(buf, 0, min(buf.size.toLong(), remaining).toInt())
                if (n <= 0) break
                out.write(buf, 0, n)
                remaining -= n
            }
        }
        out.flush()
    }

    private fun tickLoop() {
        while (running) {
            try {
                Thread.sleep(2000)
            } catch (_: InterruptedException) {
                break
            }
            broadcast(tickJson())
        }
    }
}
