package com.cinestream.app.player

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

data class TorrentHudState(
    val active: Boolean = false,
    val ready: Boolean = false,
    val progressPercent: Int = 0,
    val downloadRateKbps: Int = 0,
    val seeds: Int = 0,
    val statusText: String = "Preparing P2P Stream",
    val localStreamUrl: String? = null,
    val error: String? = null
)

class TorrentStreamEngine(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheRoot = File(context.cacheDir, "p2p_stream_tmp").apply { mkdirs() }

    private val _hudState = MutableStateFlow(TorrentHudState())
    val hudState: StateFlow<TorrentHudState> = _hudState.asStateFlow()

    private var sessionManager: SessionManager? = null
    private var torrentHandle: TorrentHandle? = null
    private var httpServer: LocalHttpStreamServer? = null
    private var monitorJob: Job? = null
    private var selectedFile: File? = null
    private var selectedFileLength: Long = 0L
    private var pieceLength: Int = 262_144
    private var fileStartPiece: Int = 0
    private var fileEndPiece: Int = 0

    fun startMagnet(magnetUri: String, preferredFileIdx: Int?) {
        stop()
        _hudState.value = TorrentHudState(
            active = true,
            ready = false,
            statusText = "Fetching torrent metadata..."
        )

        monitorJob = scope.launch {
            runCatching {
                cacheRoot.listFiles()?.forEach { it.deleteRecursively() }
                val saveDir = File(cacheRoot, "session_${System.currentTimeMillis()}").apply { mkdirs() }

                val sm = SessionManager()
                sessionManager = sm
                sm.start()

                val metadataBytes = sm.fetchMagnet(magnetUri, 25, saveDir)
                if (metadataBytes == null || metadataBytes.isEmpty()) {
                    _hudState.value = TorrentHudState(
                        active = true,
                        error = "Unable to fetch torrent metadata from peers."
                    )
                    return@launch
                }

                val torrentInfo = TorrentInfo(metadataBytes)
                val files = torrentInfo.files()
                val numFiles = files.numFiles()
                val targetIndex = when {
                    preferredFileIdx != null && preferredFileIdx in 0 until numFiles -> preferredFileIdx
                    else -> pickLargestVideoFileIndex(torrentInfo)
                }

                val priorities = Array(numFiles) { idx ->
                    if (idx == targetIndex) Priority.TOP_PRIORITY else Priority.IGNORE
                }
                sm.download(torrentInfo, saveDir, null, priorities, null, TorrentFlags.SEQUENTIAL_DOWNLOAD)

                var handle: TorrentHandle? = null
                repeat(40) {
                    handle = sm.find(torrentInfo.infoHash())
                    if (handle != null && handle!!.isValid) return@repeat
                    delay(150)
                }
                val activeHandle = handle ?: run {
                    _hudState.value = TorrentHudState(active = true, error = "Failed to initialize torrent handle.")
                    return@launch
                }
                torrentHandle = activeHandle

                selectedFile = File(saveDir, files.filePath(targetIndex))
                selectedFileLength = files.fileSize(targetIndex)
                pieceLength = torrentInfo.pieceLength().coerceAtLeast(16_384)
                val fileOffset = files.fileOffset(targetIndex)
                fileStartPiece = (fileOffset / pieceLength).toInt()
                fileEndPiece = (((fileOffset + selectedFileLength) / pieceLength).toInt())
                    .coerceAtMost(torrentInfo.numPieces() - 1)

                // Prioritize initial & tail pieces for instant container header parsing
                prioritizeWindow(activeHandle, fileStartPiece, 10)
                if (fileEndPiece > fileStartPiece + 1) {
                    activeHandle.setPieceDeadline(fileEndPiece, 200)
                }

                val server = LocalHttpStreamServer(
                    fileProvider = { selectedFile },
                    totalLengthProvider = { selectedFileLength },
                    onByteRequested = { byteOffset ->
                        val piece = (fileStartPiece + (byteOffset / pieceLength).toInt())
                            .coerceIn(fileStartPiece, fileEndPiece)
                        runCatching { prioritizeWindow(activeHandle, piece, 8) }
                    }
                )
                httpServer = server
                val streamUrl = server.start()

                var announcedReady = false
                while (isActive) {
                    val status = activeHandle.status()
                    val dlKbps = (status.downloadPayloadRate() / 1024).coerceAtLeast(0)
                    val seeds = status.numSeeds()
                    val progress = (status.progress() * 100f).toInt().coerceIn(0, 100)
                    val firstPiecesReady = activeHandle.havePiece(fileStartPiece) &&
                        (fileStartPiece + 1 > fileEndPiece || activeHandle.havePiece(fileStartPiece + 1))

                    if (!announcedReady && (firstPiecesReady || progress >= 3)) {
                        announcedReady = true
                    }

                    _hudState.value = TorrentHudState(
                        active = true,
                        ready = announcedReady,
                        progressPercent = progress,
                        downloadRateKbps = dlKbps,
                        seeds = seeds,
                        statusText = if (announcedReady) {
                            "$progress% • $dlKbps KB/s • $seeds seeds"
                        } else {
                            "Preparing P2P Stream • $progress% • $dlKbps KB/s • $seeds seeds"
                        },
                        localStreamUrl = if (announcedReady) streamUrl else null
                    )
                    delay(800L)
                }
            }.onFailure { err ->
                _hudState.value = TorrentHudState(
                    active = true,
                    error = err.message ?: "P2P stream initialization failed."
                )
            }
        }
    }

    private fun prioritizeWindow(handle: TorrentHandle, startPiece: Int, count: Int) {
        val end = (startPiece + count).coerceAtMost(fileEndPiece)
        for (p in startPiece..end) {
            if (!handle.havePiece(p)) {
                handle.setPieceDeadline(p, (p - startPiece) * 250)
            }
        }
    }

    private fun pickLargestVideoFileIndex(info: TorrentInfo): Int {
        val files = info.files()
        val videoExts = setOf(".mkv", ".mp4", ".avi", ".mov", ".webm", ".m4v", ".ts")
        var bestIdx = 0
        var bestSize = -1L
        for (i in 0 until files.numFiles()) {
            val path = files.filePath(i).lowercase()
            val size = files.fileSize(i)
            val isVideo = videoExts.any { path.endsWith(it) }
            val weighted = if (isVideo) size else size / 10L
            if (weighted > bestSize) {
                bestSize = weighted
                bestIdx = i
            }
        }
        return bestIdx
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
        runCatching { httpServer?.stop() }
        httpServer = null
        torrentHandle = null
        runCatching { sessionManager?.stop() }
        sessionManager = null
        selectedFile = null
        selectedFileLength = 0L
        runCatching { cacheRoot.listFiles()?.forEach { it.deleteRecursively() } }
        _hudState.value = TorrentHudState()
    }
}
