package com.stremio.client.data.torrent

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LocalHttpStreamServer(
    private val file: File,
    private val totalSize: Long,
    /** Waits for the piece at this offset, returns how many bytes from there are safe to read (0 = not yet). */
    private val readable: (Long) -> Long
) {
    private var serverSocket: ServerSocket? = null
    private val running = AtomicBoolean(false)
    private val executor: ExecutorService = Executors.newCachedThreadPool()

    fun start(): String {
        val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        serverSocket = socket
        running.set(true)

        executor.execute {
            while (running.get() && !socket.isClosed) {
                try {
                    val client = socket.accept()
                    executor.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running.get()) break
                }
            }
        }
        return "http://127.0.0.1:${socket.localPort}/stream"
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        executor.shutdownNow()
    }

    private fun handleClient(client: Socket) {
        client.use { sock ->
            try {
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                val requestLine = reader.readLine() ?: return
                if (!requestLine.startsWith("GET") && !requestLine.startsWith("HEAD")) return
                val isHead = requestLine.startsWith("HEAD")

                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(":").trim()
                    }
                }

                val fileLength = maxOf(totalSize, file.length())
                var start = 0L
                var end = fileLength - 1
                var isPartial = false

                if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                    isPartial = true
                    val rangeValue = rangeHeader.removePrefix("bytes=").substringBefore(",")
                    val parts = rangeValue.split("-")
                    start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    end = parts.getOrNull(1)?.toLongOrNull() ?: (fileLength - 1)
                    if (end >= fileLength) end = fileLength - 1
                }

                val contentLength = (end - start) + 1
                val mimeType = when (file.extension.lowercase()) {
                    "mkv" -> "video/x-matroska"
                    "webm" -> "video/webm"
                    "avi" -> "video/x-msvideo"
                    "mov" -> "video/quicktime"
                    else -> "video/mp4"
                }

                val out = sock.getOutputStream()
                val headers = buildString {
                    if (isPartial) {
                        append("HTTP/1.1 206 Partial Content\r\n")
                        append("Content-Range: bytes $start-$end/$fileLength\r\n")
                    } else {
                        append("HTTP/1.1 200 OK\r\n")
                    }
                    append("Content-Type: $mimeType\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Content-Length: $contentLength\r\n")
                    append("Connection: close\r\n\r\n")
                }
                out.write(headers.toByteArray(Charsets.UTF_8))
                out.flush()

                if (isHead) return

                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(start)
                    val buffer = ByteArray(64 * 1024)
                    var remaining = contentLength
                    while (remaining > 0 && running.get()) {
                        val pos = raf.filePointer
                        val ready = readable(pos)
                        if (ready <= 0) {
                            if (sock.isClosed) break
                            Thread.sleep(200)
                            continue
                        }
                        val toRead = minOf(buffer.size.toLong(), remaining, ready).toInt()
                        val read = raf.read(buffer, 0, toRead)
                        if (read == -1) {
                            Thread.sleep(250)
                            continue
                        }
                        out.write(buffer, 0, read)
                        remaining -= read
                    }
                    out.flush()
                }
            } catch (_: Exception) {
                // Client disconnected or seeked
            }
        }
    }
}
