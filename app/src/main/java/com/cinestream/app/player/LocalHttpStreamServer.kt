package com.cinestream.app.player

import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class LocalHttpStreamServer(
    private val fileProvider: () -> File?,
    private val totalLengthProvider: () -> Long,
    private val onByteRequested: (Long) -> Unit
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val executor = Executors.newCachedThreadPool()

    var port: Int = 0
        private set

    fun start(): String {
        if (running.compareAndSet(false, true)) {
            val socket = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
            serverSocket = socket
            port = socket.localPort
            executor.submit {
                while (running.get()) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    executor.submit { handleClient(client) }
                }
            }
        }
        return "http://127.0.0.1:$port/stream.mkv"
    }

    fun stop() {
        running.set(false)
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val requestLine = reader.readLine() ?: return
                val isHead = requestLine.startsWith("HEAD", ignoreCase = true)
                var rangeHeader: String? = null
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Range:", ignoreCase = true)) {
                        rangeHeader = line.substringAfter(":").trim()
                    }
                }

                val file = fileProvider()
                val totalLength = totalLengthProvider()
                val out = client.getOutputStream()

                if (file == null || totalLength <= 0L) {
                    val resp = "HTTP/1.1 503 Service Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    out.write(resp.toByteArray())
                    out.flush()
                    return
                }

                var start = 0L
                var end = totalLength - 1L
                var isPartial = false
                if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=", ignoreCase = true)) {
                    val rangeSpec = rangeHeader.removePrefix("bytes=").substringBefore(",")
                    val parts = rangeSpec.split("-")
                    start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
                    end = parts.getOrNull(1)?.toLongOrNull() ?: (totalLength - 1L)
                    if (end >= totalLength) end = totalLength - 1L
                    if (start > end) start = 0L
                    isPartial = true
                }

                val contentLength = (end - start + 1L).coerceAtLeast(0L)
                val statusLine = if (isPartial) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK"
                val headers = buildString {
                    append("$statusLine\r\n")
                    append("Content-Type: video/x-matroska\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    append("Content-Length: $contentLength\r\n")
                    if (isPartial) {
                        append("Content-Range: bytes $start-$end/$totalLength\r\n")
                    }
                    append("Connection: close\r\n\r\n")
                }
                out.write(headers.toByteArray())
                out.flush()
                if (isHead) return

                onByteRequested(start)

                var waitedMs = 0
                while (!file.exists() && running.get() && waitedMs < 15_000) {
                    Thread.sleep(150)
                    waitedMs += 150
                }
                if (!file.exists()) return

                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(start)
                    val buffer = ByteArray(64 * 1024)
                    var remaining = contentLength
                    var currentPos = start
                    while (remaining > 0L && running.get()) {
                        onByteRequested(currentPos)
                        val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = raf.read(buffer, 0, toRead)
                        if (read <= 0) {
                            Thread.sleep(120)
                            continue
                        }
                        out.write(buffer, 0, read)
                        remaining -= read
                        currentPos += read
                    }
                    out.flush()
                }
            }
        }
    }
}
