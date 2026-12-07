package com.localhost.server

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val MAX_BODY = 5 * 1024 * 1024

private const val SAMPLE_INDEX_HTML = """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Hosted Page</title>
</head>
<body style="font-family:sans-serif;padding:16px">
<h2>Hosted from your phone</h2>
<p>This file lives in the app's www folder. Edit it in Files and it is served at the root URL.</p>
<p>Live API check (same origin):</p>
<pre id="out">Loading...</pre>
<script>
fetch('/search?query=nova')
  .then(function (r) { return r.json(); })
  .then(function (data) { document.getElementById('out').textContent = JSON.stringify(data.slice(0, 3), null, 2); })
  .catch(function (e) { document.getElementById('out').textContent = 'Error: ' + e; });
</script>
</body>
</html>
"""

/** Returns the www folder used for hosted files, creating it with a sample page on first run. */
fun wwwDirOf(context: Context): File {
    val dir = File(context.filesDir, "www")
    if (!dir.exists()) {
        dir.mkdirs()
        File(dir, "index.html").writeText(SAMPLE_INDEX_HTML)
    }
    return dir
}

/**
 * Small HTTP server. Serves files from the www folder, plus the API routes in [ApiRouter].
 */
class LocalServer(
    private val port: Int,
    private val wwwRoot: File,
    private val log: (String) -> Unit
) {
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
                sock.soTimeout = 15_000
                val input = BufferedInputStream(sock.getInputStream())
                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return

                val method = parts[0].uppercase()
                val target = parts[1]
                val path = decodePath(target.substringBefore("?"))
                val query = parseQuery(target.substringAfter("?", ""))

                val headers = HashMap<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                }

                val length = (headers["content-length"]?.toIntOrNull() ?: 0).coerceIn(0, MAX_BODY)
                val bodyBytes = ByteArray(length)
                var read = 0
                while (read < length) {
                    val n = input.read(bodyBytes, read, length - read)
                    if (n < 0) break
                    read += n
                }
                val body = String(bodyBytes, 0, read, Charsets.UTF_8)

                log("$method $path")
                val response = route(method, path, query, body)
                writeResponse(sock.getOutputStream(), response)
            } catch (e: Exception) {
                log("Request error: ${e.message}")
            }
        }
    }

    private fun route(method: String, path: String, query: Map<String, String>, body: String): HttpResponse {
        if (method == "OPTIONS") return HttpResponse(204, "text/plain", ByteArray(0))
        if (method == "GET" || method == "HEAD") {
            staticFile(path)?.let { return it }
        }
        ApiRouter.handle(method, path, query, body)?.let { return it }
        return jsonResponse(404, JSONObject().put("detail", "Not found"))
    }

    private fun staticFile(path: String): HttpResponse? {
        val rel = path.trimStart('/').ifEmpty { "index.html" }
        try {
            val root = wwwRoot.canonicalFile
            val file = File(root, rel).canonicalFile
            if (!file.path.startsWith(root.path + File.separator) || !file.isFile) return null
            return HttpResponse(200, mimeFor(file.name), file.readBytes())
        } catch (e: IOException) {
            return null
        }
    }

    private fun mimeFor(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js", "mjs" -> "application/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "txt", "md" -> "text/plain; charset=utf-8"
            "svg" -> "image/svg+xml"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "webp" -> "image/webp"
            "mp3" -> "audio/mpeg"
            "mp4" -> "video/mp4"
            "pdf" -> "application/pdf"
            else -> "application/octet-stream"
        }
    }

    private fun writeResponse(out: OutputStream, response: HttpResponse) {
        val header = StringBuilder()
        header.append("HTTP/1.1 ${response.status} ${statusText(response.status)}\r\n")
        header.append("Content-Type: ${response.contentType}\r\n")
        header.append("Content-Length: ${response.body.size}\r\n")
        header.append("Access-Control-Allow-Origin: *\r\n")
        header.append("Access-Control-Allow-Methods: GET, POST, PUT, DELETE, OPTIONS\r\n")
        header.append("Access-Control-Allow-Headers: *\r\n")
        header.append("Connection: close\r\n\r\n")
        out.write(header.toString().toByteArray(Charsets.UTF_8))
        out.write(response.body)
        out.flush()
    }

    private fun statusText(code: Int): String = when (code) {
        200 -> "OK"
        204 -> "No Content"
        400 -> "Bad Request"
        404 -> "Not Found"
        422 -> "Unprocessable Entity"
        500 -> "Internal Server Error"
        502 -> "Bad Gateway"
        else -> "OK"
    }

    private fun readLine(input: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = input.read()
            if (c == -1) return if (sb.isEmpty()) null else sb.toString()
            if (c == '\n'.code) return sb.toString()
            if (c != '\r'.code) sb.append(c.toChar())
            if (sb.length > 16_384) return null
        }
    }

    private fun decodePath(raw: String): String {
        return try {
            URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
        } catch (e: Exception) {
            raw
        }
    }

    private fun parseQuery(raw: String): Map<String, String> {
        val out = HashMap<String, String>()
        if (raw.isEmpty()) return out
        for (pair in raw.split("&")) {
            if (pair.isEmpty()) continue
            val key = pair.substringBefore("=")
            val value = pair.substringAfter("=", "")
            try {
                out[URLDecoder.decode(key, "UTF-8")] = URLDecoder.decode(value, "UTF-8")
            } catch (e: Exception) {
                out[key] = value
            }
        }
        return out
    }
}
