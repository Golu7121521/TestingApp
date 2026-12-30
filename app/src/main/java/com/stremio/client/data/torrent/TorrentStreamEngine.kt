package com.stremio.client.data.torrent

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
import java.util.concurrent.ConcurrentHashMap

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

data class TorrentDownloadProgress(
    val fileName: String,
    val filePath: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val speedKbps: Int,
    val isFinished: Boolean,
    val errorMessage: String? = null
)

object TorrentStreamEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var sessionManager: SessionManager? = null
    private var activeHandle: TorrentHandle? = null
    private var localServer: LocalHttpStreamServer? = null
    private var monitorJob: Job? = null

    private val _playbackState = MutableStateFlow(TorrentPlaybackState())
    val playbackState: StateFlow<TorrentPlaybackState> = _playbackState.asStateFlow()

    /** Progress (0 to 1) of running torrent downloads, by file name. */
    val downloads = ConcurrentHashMap<String, Float>()
    private val backgroundJobs = ConcurrentHashMap<String, Job>()
    private val backgroundHandles = ConcurrentHashMap<String, TorrentHandle>()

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
                val streamDir = File(context.cacheDir, "torrent_streams").apply { mkdirs() }

                val metadataBytes = sm.fetchMagnet(magnetUri, 30, streamDir)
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
                    _playbackState.value = TorrentPlaybackState(errorMessage = "This torrent has no playable video (.$ext file). Choose another link.")
                    return@launch
                }

                sm.download(torrentInfo, streamDir)

                var handle: TorrentHandle? = null
                repeat(20) {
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
                val pieceLen = torrentInfo.pieceLength().toLong()
                val firstPiece = (offset / pieceLen).toInt()
                val lastPiece = ((offset + targetSize - 1) / pieceLen).toInt()
                th.setPieceDeadline(firstPiece, 0)
                th.setPieceDeadline(lastPiece, 500)
                val readable: (Long) -> Long = { pos ->
                    runCatching {
                        val piece = ((offset + pos) / pieceLen).toInt()
                        if (th.havePiece(piece)) {
                            (piece + 1) * pieceLen - (offset + pos)
                        } else {
                            for (i in 0..3) if (piece + i <= lastPiece) th.setPieceDeadline(piece + i, i * 300)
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

                    if (serverUrl == null && targetFile.exists() &&
                        th.havePiece(firstPiece)
                    ) {
                        val server = LocalHttpStreamServer(targetFile, targetSize, readable)
                        localServer = server
                        serverUrl = server.start()
                    }

                    _playbackState.value = TorrentPlaybackState(
                        isPreparing = serverUrl == null,
                        statusText = if (serverUrl == null) {
                            "Buffering torrent... $progress% (${speedKbps} KB/s • $seeds seeds)"
                        } else {
                            "Streaming ($progress% • ${speedKbps} KB/s)"
                        },
                        progressPercent = progress,
                        downloadSpeedKbps = speedKbps,
                        peers = peers,
                        seeds = seeds,
                        localStreamUrl = serverUrl
                    )

                    delay(1000)
                }
            } catch (e: Exception) {
                _playbackState.value = TorrentPlaybackState(
                    isPreparing = false,
                    errorMessage = e.message ?: "Torrent streaming error"
                )
            }
        }
    }

    fun startBackgroundDownload(
        context: Context,
        downloadId: String,
        magnetUri: String,
        preferredFileIdx: Int? = null,
        onStatus: (String) -> Unit,
        onProgress: (TorrentDownloadProgress) -> Unit = {}
    ) {
        val job = scope.launch {
            try {
                onStatus("Connecting to peers...")
                val sm = ensureSession()
                val downloadDir = File(context.filesDir, "inapp_downloads/torrents").apply { mkdirs() }

                val metadataBytes = sm.fetchMagnet(magnetUri, 30, downloadDir)
                if (metadataBytes == null || metadataBytes.isEmpty()) {
                    val msg = "Could not fetch torrent metadata."
                    onStatus("Download failed: $msg")
                    onProgress(TorrentDownloadProgress("", "", 0L, 0L, 0, false, msg))
                    return@launch
                }

                val torrentInfo = TorrentInfo.bdecode(metadataBytes)
                val targetIndex = selectVideoFileIndex(torrentInfo, preferredFileIdx)
                val files = torrentInfo.files()
                val relPath = files.filePath(targetIndex)
                val targetFile = File(downloadDir, relPath)
                val fileName = targetFile.name
                val totalSize = files.fileSize(targetIndex)

                sm.download(torrentInfo, downloadDir)
                delay(500)
                val handle = sm.find(torrentInfo.infoHash())
                if (handle != null) {
                    backgroundHandles[downloadId] = handle
                    val priorities = Array(files.numFiles()) { idx ->
                        if (idx == targetIndex) Priority.TOP_PRIORITY else Priority.IGNORE
                    }
                    handle.prioritizeFiles(priorities)
                    handle.resume()
                }
                onStatus("Downloading $fileName in app. Check Library.")

                while (isActive) {
                    val th = sm.find(torrentInfo.infoHash()) ?: break
                    val status = th.status()
                    val prog = status.progress().coerceIn(0f, 1f)
                    val doneBytes = if (totalSize > 0L) (totalSize * prog).toLong() else status.totalDone()
                    val speedKbps = status.downloadRate() / 1024
                    downloads[fileName] = prog

                    onProgress(
                        TorrentDownloadProgress(
                            fileName = fileName,
                            filePath = targetFile.absolutePath,
                            downloadedBytes = doneBytes,
                            totalBytes = totalSize,
                            speedKbps = speedKbps,
                            isFinished = status.isFinished
                        )
                    )

                    if (status.isFinished) {
                        break
                    }
                    delay(1000)
                }
                downloads.remove(fileName)
            } catch (e: Exception) {
                val msg = e.message ?: "Unknown error"
                onStatus("Download error: $msg")
                onProgress(TorrentDownloadProgress("", "", 0L, 0L, 0, false, msg))
            } finally {
                backgroundJobs.remove(downloadId)
                backgroundHandles.remove(downloadId)
            }
        }
        backgroundJobs[downloadId] = job
    }

    fun cancelBackgroundDownload(downloadId: String) {
        backgroundJobs.remove(downloadId)?.cancel()
        backgroundHandles.remove(downloadId)?.let { th ->
            runCatching { sessionManager?.remove(th) }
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
        _playbackState.value = TorrentPlaybackState()
    }

    private fun selectVideoFileIndex(ti: TorrentInfo, preferredIdx: Int?): Int {
        val files = ti.files()
        val count = files.numFiles()
        if (preferredIdx != null && preferredIdx in 0 until count) {
            return preferredIdx
        }
        val videoExts = setOf("mp4", "mkv", "avi", "webm", "mov", "m4v")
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
