package com.cinestream.app

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class DownloadVaultManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val vaultDir = File(context.noBackupFilesDir, "downloads").apply { mkdirs() }
    private val cacheDir = File(vaultDir, "media_cache").apply { mkdirs() }
    private val subtitleDir = File(vaultDir, "subtitles").apply { mkdirs() }

    private val databaseProvider = StandaloneDatabaseProvider(context)
    val downloadCache: SimpleCache = SimpleCache(cacheDir, NoOpCacheEvictor(), databaseProvider)

    private val upstreamFactory = OkHttpDataSource.Factory(HttpClientProvider.okHttpClient)
        .setUserAgent(HttpClientProvider.CHROME_USER_AGENT)

    val downloadManager: DownloadManager = DownloadManager(
        context,
        databaseProvider,
        downloadCache,
        upstreamFactory,
        Executors.newFixedThreadPool(3)
    ).apply {
        maxParallelDownloads = 2
    }

    private val lastBytesMap = ConcurrentHashMap<String, Pair<Long, Long>>()
    private val localSubtitlesMap = ConcurrentHashMap<String, List<Map<String, String>>>()

    @Volatile
    var onDownloadEvent: ((Map<String, Any?>) -> Unit)? = null

    init {
        downloadManager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) {
                emitDownloadState(download, finalException?.message)
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                emitMap(
                    mapOf(
                        "event" to "removed",
                        "downloadId" to download.request.id
                    )
                )
            }
        })

        scope.launch {
            while (true) {
                val active = downloadManager.currentDownloads
                if (active.isNotEmpty()) {
                    active.forEach { dl -> emitDownloadState(dl, null) }
                }
                delay(1_000L)
            }
        }
    }

    private fun emitMap(payload: Map<String, Any?>) {
        mainHandler.post { onDownloadEvent?.invoke(payload) }
    }

    private fun mapDownloadToEvent(download: Download, errorMsg: String?): Map<String, Any?> {
        val id = download.request.id
        val now = System.currentTimeMillis()
        val bytes = download.bytesDownloaded
        val prev = lastBytesMap[id]
        val speed = if (prev != null && now > prev.first && download.state == Download.STATE_DOWNLOADING) {
            (((bytes - prev.second).coerceAtLeast(0L) * 1000L) / (now - prev.first))
        } else {
            0L
        }
        lastBytesMap[id] = now to bytes

        val status = when (download.state) {
            Download.STATE_COMPLETED -> "COMPLETED"
            Download.STATE_FAILED -> "FAILED"
            Download.STATE_STOPPED -> "PAUSED"
            Download.STATE_DOWNLOADING, Download.STATE_RESTARTING -> "DOWNLOADING"
            Download.STATE_QUEUED -> "QUEUED"
            Download.STATE_REMOVING -> "PAUSED"
            else -> "QUEUED"
        }

        val total = download.contentLength.takeIf { it > 0L } ?: 0L
        val pct = download.percentDownloaded.takeIf { !it.isNaN() && it >= 0f } ?: 0f

        return mapOf(
            "event" to "changed",
            "downloadId" to id,
            "status" to status,
            "downloadedBytes" to bytes,
            "totalBytes" to total,
            "percent" to pct.toDouble(),
            "speedBytesPerSec" to speed,
            "error" to errorMsg,
            "localSubtitles" to localSubtitlesMap[id]
        )
    }

    private fun emitDownloadState(download: Download, errorMsg: String?) {
        emitMap(mapDownloadToEvent(download, errorMsg))
    }

    fun getSnapshotStates(): List<Map<String, Any?>> {
        val out = mutableListOf<Map<String, Any?>>()
        runCatching {
            val cursor = downloadManager.downloadIndex.getDownloads()
            cursor.use {
                while (it.moveToNext()) {
                    out.add(mapDownloadToEvent(it.download, null))
                }
            }
        }
        return out
    }

    fun enqueueDownload(
        downloadId: String,
        streamUrl: String,
        headers: Map<String, String>,
        subtitles: List<Map<String, String>>
    ): Boolean {
        if (downloadId.isBlank() || streamUrl.isBlank()) return false
        HttpClientProvider.registerHeaders(streamUrl, headers)

        if (subtitles.isNotEmpty()) {
            scope.launch {
                val savedSubs = subtitles.mapIndexedNotNull { idx, sub ->
                    val subUrl = sub["url"] ?: return@mapIndexedNotNull null
                    val content = runCatching {
                        val b = Request.Builder().url(subUrl)
                        headers.forEach { (k, v) -> b.header(k, v) }
                        HttpClientProvider.okHttpClient.newCall(b.build()).execute().use { resp ->
                            if (resp.isSuccessful) resp.body?.string() else null
                        }
                    }.getOrNull() ?: return@mapIndexedNotNull null

                    val ext = when {
                        subUrl.contains(".srt", true) -> "srt"
                        subUrl.contains(".ass", true) -> "ass"
                        else -> "vtt"
                    }
                    val file = File(subtitleDir, "${downloadId}_sub_${idx}.$ext")
                    file.writeText(content)
                    mapOf(
                        "label" to (sub["label"]?.ifBlank { null } ?: sub["lang"] ?: "Subtitle"),
                        "lang" to (sub["lang"] ?: "English"),
                        "filePath" to file.absolutePath
                    )
                }
                if (savedSubs.isNotEmpty()) {
                    localSubtitlesMap[downloadId] = savedSubs
                    emitMap(
                        mapOf(
                            "event" to "subtitles",
                            "downloadId" to downloadId,
                            "localSubtitles" to savedSubs
                        )
                    )
                }
            }
        }

        val request = DownloadRequest.Builder(downloadId, Uri.parse(streamUrl)).build()
        runCatching {
            DownloadService.sendAddDownload(
                context,
                MediaDownloadService::class.java,
                request,
                false
            )
        }.onFailure {
            downloadManager.addDownload(request)
        }
        return true
    }

    fun pause(downloadId: String) {
        downloadManager.setStopReason(downloadId, 1)
    }

    fun resume(downloadId: String) {
        downloadManager.setStopReason(downloadId, Download.STOP_REASON_NONE)
    }

    fun retry(downloadId: String, streamUrl: String, headers: Map<String, String>) {
        HttpClientProvider.registerHeaders(streamUrl, headers)
        val request = DownloadRequest.Builder(downloadId, Uri.parse(streamUrl)).build()
        downloadManager.addDownload(request)
    }

    fun pauseAll() {
        downloadManager.pauseDownloads()
    }

    fun resumeAll() {
        downloadManager.resumeDownloads()
    }

    fun delete(downloadId: String) {
        subtitleDir.listFiles { f -> f.name.startsWith("${downloadId}_sub_") }?.forEach { it.delete() }
        localSubtitlesMap.remove(downloadId)
        downloadManager.removeDownload(downloadId)
    }

    fun deleteAll() {
        subtitleDir.listFiles()?.forEach { it.delete() }
        localSubtitlesMap.clear()
        downloadManager.removeAllDownloads()
    }

    fun getVaultSizeBytes(): Long =
        vaultDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun createOfflineDataSourceFactory(): DataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(downloadCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }
}
