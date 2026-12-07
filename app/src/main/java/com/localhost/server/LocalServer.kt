package com.localhost.server

import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * A small, dependency-free HTTP server.
 * Add new endpoints inside [route].
 */
class LocalServer(private val port: Int, private val log: (String) -> Unit) {

    private var serverSocket: ServerSocket? = null
    private var pool: ExecutorService? = null

    @Volatile
    private var running = false

    fun start() {
        if (running) return
        val socket = ServerSocket()
        socket.reuseAddress = true
        socket.bind(InetSocketAddress("0.0.0.0", port))
        serverSocket = socket
        pool = Executors.newCachedThreadPool()
        running = true
        log("Server started on port $port")

        Thread {
            while (running) {
                try {
                    val client = socket.accept()
                    pool?.execute { handle(client) }
                } catch (e: IOException) {
                    if (running) log("Accept error: ${e.message}")
                }
            }
        }.apply { name = "local-server-accept"; isDaemon = true }.start()
    }

    fun stop() {
        if (!running) return
        running = false
        try {
            serverSocket?.close()
        } catch (_: IOException) {
        }
        pool?.shutdownNow()
        serverSocket = null
        pool = null
        log("Server stopped")
    }

    fun isRunning(): Boolean = running

    private fun handle(socket: Socket) {
        socket.use { sock ->
            try {
                val reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return

                val method = parts[0].uppercase()
                val path = parts[1].substringBefore("?")

                var contentLength = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                    }
                }

                val body = if (contentLength > 0) {
                    val buffer = CharArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val n = reader.read(buffer, read, contentLength - read)
                        if (n < 0) break
                        read += n
                    }
                    String(buffer, 0, read)
                } else {
                    ""
                }

                log("$method $path")
                val (status, type, response) = route(method, path, body)
                write(sock.getOutputStream(), status, type, response)
            } catch (e: Exception) {
                log("Request error: ${e.message}")
            }
        }
    }

    private fun route(method: String, path: String, body: String): Triple<String, String, String> {
        return when {
            path == "/" ->
                Triple("200 OK", "text/html; charset=utf-8", INDEX_HTML)

            path == "/api/health" && method == "GET" ->
                Triple(
                    "200 OK",
                    "application/json",
                    JSONObject()
                        .put("status", "ok")
                        .put("time", System.currentTimeMillis())
                        .toString()
                )

            path == "/api/echo" && method == "POST" ->
                Triple(
                    "200 OK",
                    "application/json",
                    JSONObject().put("received", body).toString()
                )

            else ->
                Triple(
                    "404 Not Found",
                    "application/json",
                    JSONObject().put("error", "not found").toString()
                )
        }
    }

    private fun write(out: OutputStream, status: String, type: String, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $status\r\n" +
                "Content-Type: $type\r\n" +
                "Content-Length: ${bytes.size}\r\n" +
                "Access-Control-Allow-Origin: *\r\n" +
                "Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.flush()
    }

    companion object {
        private const val INDEX_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Local Host Server</title>
</head>
<body style="font-family:sans-serif;padding:16px">
<h2>Local Host Server is running</h2>
<p>Available endpoints:</p>
<ul>
<li><a href="/api/health">GET /api/health</a></li>
<li>POST /api/echo (send any text body)</li>
</ul>
<pre id="out"></pre>
<script>
fetch('/api/health')
  .then(function (r) { return r.json(); })
  .then(function (d) { document.getElementById('out').textContent = JSON.stringify(d, null, 2); });
</script>
</body>
</html>
"""
    }
}
