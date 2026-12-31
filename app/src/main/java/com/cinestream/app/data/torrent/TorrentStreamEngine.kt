package com.cinestream.app.data.torrent

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionManager
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import java.io.File

data class TorrentPlaybackState(
    val isPreparing: Boolean = false,
    val statusText: String = "",
    val progressPercent: Int = 0,
    val downloadSpeedKbps: Int = 0,
    val peers: Int = 0,
    val seeds: Int = 0,
    val localStreamUrl: String? = null,
    val errorMessage: String? = null
)

object TorrentStreamEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sessionManager: SessionManager? = null
    private var activeHandle: TorrentHandle? = null
    private var localServer: LocalHttpStreamServer? = null
    private var monitorJob: Job? = null
    private var activeStreamDir: File? = null

    private val _playbackState = MutableStateFlow(TorrentPlaybackState())
    val playbackState: StateFlow<TorrentPlaybackState> = _playbackState.asStateFlow()

    @Synchronized
    private fun ensureSession(): SessionManager {
        val existing = sessionManager
        if (existing != null && existing.isRunning) {
            return existing
        }
        val sm = SessionManager()
        sm.start()
        sessionManager = sm
        return sm
    }

    fun startStreaming(
        context: Context,
        magnetUri: String,
        preferredFileIdx: Int? = null
    ) {
        stopStreaming()
        _playbackState.value = TorrentPlaybackState(
            isPreparing = true,
            statusText = "Connecting to peers & fetching torrent metadata..."
        )

        monitorJob = scope.launch {
            try {
                val sm = ensureSession()
                val streamDir = File(context.cacheDir, "torrent_streams").apply {
                    deleteRecursively()
                    mkdirs()
                }
                activeStreamDir = streamDir

                val metadataBytes = sm.fetchMagnet(magnetUri, 35, streamDir)
                if (metadataBytes == null || metadataBytes.isEmpty()) {
                    _playbackState.value = TorrentPlaybackState(
                        isPreparing = false,
                        errorMessage = "Timed out fetching torrent metadata. Try another stream with more seeds."
                    )
                    return@launch
                }

                val torrentInfo = TorrentInfo.bdecode(metadataBytes)
                val targetIndex = selectVideoFileIndex(torrentInfo, preferredFileIdx)
                val files = torrentInfo.files()
                val targetRelPath = files.filePath(targetIndex)
                val targetSize = files.fileSize(targetIndex)

                val ext = targetRelPath.substringAfterLast('.', "").lowercase()
                if (ext !in setOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts")) {
                    _playbackState.value = TorrentPlaybackState(
                        isPreparing = false,
                        errorMessage = "This torrent has no playable video (.$ext file). Choose another source."
                    )
                    return@launch
                }

                sm.download(torrentInfo, streamDir)

                var handle: TorrentHandle? = null
                repeat(25) {
                    handle = sm.find(torrentInfo.infoHash())
                    if (handle != null) return@repeat
                    delay(200)
                }

                val th = handle ?: run {
                    _playbackState.value = TorrentPlaybackState(
                        isPreparing = false,
                        errorMessage = "Failed to initialize torrent handle."
                    )
                    return@launch
                }

                activeHandle = th
                th.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)

                val priorities = Array(files.numFiles()) { idx ->
                    if (idx == targetIndex) Priority.TOP_PRIORITY else Priority.IGNORE
                }
                th.prioritizeFiles(priorities)
                th.resume()

                val targetFile = File(streamDir, targetRelPath)
                val offset = files.fileOffset(targetIndex)
                val pieceLen = torrentInfo.pieceLength().toLong().coerceAtLeast(1L)
                val firstPiece = (offset / pieceLen).toInt()
                val lastPiece = ((offset + targetSize - 1) / pieceLen).toInt()
                th.setPieceDeadline(firstPiece, 0)
                if (lastPiece > firstPiece) {
                    th.setPieceDeadline(lastPiece, 500)
                }

                val readable: (Long) -> Long = { pos ->
                    runCatching {
                        val piece = ((offset + pos) / pieceLen).toInt()
                        if (th.havePiece(piece)) {
                            (piece + 1) * pieceLen - (offset + pos)
                        } else {
                            for (i in 0..3) {
                                if (piece + i <= lastPiece) th.setPieceDeadline(piece + i, i * 300)
                            }
                            0L
                        }
                    }.getOrDefault(0L)
                }
                var serverUrl: String? = null

                while (isActive) {
                    val status = th.status()
                    val progress = (status.progress() * 100f).toInt().coerceIn(0, 100)
                    val speedKbps = status.downloadRate() / 1024
                    val peers = status.numPeers()
                    val seeds = status.numSeeds()

                    if (serverUrl == null && targetFile.exists() && th.havePiece(firstPiece)) {
                        val server = LocalHttpStreamServer(targetFile, targetSize, readable)
                        localServer = server
                        serverUrl = server.start()
                    }

                    _playbackState.value = TorrentPlaybackState(
                        isPreparing = serverUrl == null,
                        statusText = if (serverUrl == null) {
                            "Buffering P2P stream... $progress% (${speedKbps} KB/s • $seeds seeds)"
                        } else {
                            "P2P ($progress% • ${speedKbps} KB/s)"
                        },
                        progressPercent = progress,
                        downloadSpeedKbps = speedKbps,
                        peers = peers,
                        seeds = seeds,
                        localStreamUrl = serverUrl
                    )

                    delay(500)
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) return@launch
                _playbackState.value = TorrentPlaybackState(
                    isPreparing = false,
                    errorMessage = e.message ?: "Torrent playback failed"
                )
            }
        }
    }

    fun stopStreaming() {
        monitorJob?.cancel()
        monitorJob = null
        localServer?.stop()
        localServer = null
        activeHandle?.let { th ->
            runCatching { sessionManager?.remove(th) }
        }
        activeHandle = null
        activeStreamDir?.let { dir ->
            scope.launch { runCatching { dir.deleteRecursively() } }
        }
        activeStreamDir = null
        _playbackState.value = TorrentPlaybackState()
    }

    private fun selectVideoFileIndex(ti: TorrentInfo, preferredIdx: Int?): Int {
        val files = ti.files()
        val count = files.numFiles()
        if (preferredIdx != null && preferredIdx in 0 until count) {
            return preferredIdx
        }
        val videoExts = setOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts")
        var bestVideoIdx = -1
        var bestVideoSize = -1L
        var largestIdx = 0
        var largestSize = -1L

        for (i in 0 until count) {
            val size = files.fileSize(i)
            val path = files.filePath(i).lowercase()
            val ext = path.substringAfterLast('.', "")
            if (size > largestSize) {
                largestSize = size
                largestIdx = i
            }
            if (ext in videoExts && size > bestVideoSize) {
                bestVideoSize = size
                bestVideoIdx = i
            }
        }
        return if (bestVideoIdx != -1) bestVideoIdx else largestIdx
    }
}
