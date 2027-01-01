package com.cinestream.app.data.download

import android.content.Context
import android.net.Uri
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
import com.cinestream.app.data.network.HttpClientProvider
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.storage.AppStorage
import com.cinestream.app.model.DownloadRecord
import com.cinestream.app.model.DownloadStatus
import com.cinestream.app.model.LocalSubtitleFile
import com.cinestream.app.model.ResolvedStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class DownloadVaultManager(
    private val context: Context,
    private val storage: AppStorage
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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

    private val _downloads = MutableStateFlow(storage.loadDownloads())
    val downloads: StateFlow<List<DownloadRecord>> = _downloads.asStateFlow()

    private val lastBytesMap = mutableMapOf<String, Pair<Long, Long>>()

    init {
        downloadManager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) {
                syncFromExoDownload(download, finalException?.message)
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                val updated = _downloads.value.filterNot { it.downloadId == download.request.id }
                persist(updated)
            }
        })

        // Periodic live progress & speed poller
        scope.launch {
            while (true) {
                val active = downloadManager.currentDownloads
                if (active.isNotEmpty()) {
                    active.forEach { dl -> syncFromExoDownload(dl, null) }
                }
                delay(1_000L)
            }
        }
    }

    fun makeDownloadId(metaId: String, season: Int?, episode: Int?): String =
        if (season != null && episode != null) "${metaId}_s${season}e${episode}" else metaId

    fun enqueueDownload(
        metaId: String,
        type: String,
        title: String,
        episodeTitle: String?,
        season: Int?,
        episode: Int?,
        poster: String?,
        thumbnail: String?,
        stream: ResolvedStream
    ): Boolean {
        val url = stream.url ?: return false
        if (stream.isTorrent) return false

        val downloadId = makeDownloadId(metaId, season, episode)
        val record = DownloadRecord(
            downloadId = downloadId,
            metaId = metaId,
            type = type,
            title = title,
            episodeTitle = episodeTitle,
            season = season,
            episode = episode,
            poster = poster,
            thumbnail = thumbnail,
            streamUrl = url,
            headers = stream.headers,
            providerName = stream.providerName,
            qualityLabel = stream.quality.shortLabel,
            formatLabel = stream.format.label,
            status = DownloadStatus.QUEUED,
            totalBytes = stream.sizeBytes ?: 0L
        )

        val current = _downloads.value.filterNot { it.downloadId == downloadId }
        persist(listOf(record) + current)

        // Download external subtitles into private vault for zero-network offline playback
        if (stream.subtitles.isNotEmpty()) {
            scope.launch {
                val savedSubs = stream.subtitles.mapIndexedNotNull { idx, sub ->
                    val content = StremioClient.fetchText(sub.url, stream.headers) ?: return@mapIndexedNotNull null
                    val ext = when {
                        sub.url.contains(".srt", true) -> "srt"
                        sub.url.contains(".ass", true) -> "ass"
                        else -> "vtt"
                    }
                    val file = File(subtitleDir, "${downloadId}_sub_${idx}.$ext")
                    file.writeText(content)
                    LocalSubtitleFile(label = sub.displayLabel, lang = sub.lang, filePath = file.absolutePath)
                }
                if (savedSubs.isNotEmpty()) {
                    val updated = _downloads.value.map {
                        if (it.downloadId == downloadId) it.copy(localSubtitles = savedSubs) else it
                    }
                    persist(updated)
                }
            }
        }

        val request = DownloadRequest.Builder(downloadId, Uri.parse(url)).build()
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
        updateStatus(downloadId, DownloadStatus.PAUSED)
    }

    fun resume(downloadId: String) {
        downloadManager.setStopReason(downloadId, Download.STOP_REASON_NONE)
        updateStatus(downloadId, DownloadStatus.QUEUED)
    }

    fun retry(downloadId: String) {
        val rec = _downloads.value.firstOrNull { it.downloadId == downloadId } ?: return
        val request = DownloadRequest.Builder(downloadId, Uri.parse(rec.streamUrl)).build()
        downloadManager.addDownload(request)
        updateStatus(downloadId, DownloadStatus.QUEUED)
    }

    fun pauseAll() {
        downloadManager.pauseDownloads()
        val updated = _downloads.value.map {
            if (it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED) {
                it.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L)
            } else it
        }
        persist(updated)
    }

    fun resumeAll() {
        downloadManager.resumeDownloads()
        val updated = _downloads.value.map {
            if (it.status == DownloadStatus.PAUSED) it.copy(status = DownloadStatus.QUEUED) else it
        }
        persist(updated)
    }

    fun delete(downloadId: String) {
        val rec = _downloads.value.firstOrNull { it.downloadId == downloadId }
        rec?.localSubtitles?.forEach { File(it.filePath).delete() }
        downloadManager.removeDownload(downloadId)
        persist(_downloads.value.filterNot { it.downloadId == downloadId })
    }

    fun deleteAll() {
        _downloads.value.forEach { rec ->
            rec.localSubtitles.forEach { File(it.filePath).delete() }
        }
        downloadManager.removeAllDownloads()
        persist(emptyList())
    }

    fun getRecord(metaId: String, season: Int?, episode: Int?): DownloadRecord? {
        val id = makeDownloadId(metaId, season, episode)
        return _downloads.value.firstOrNull { it.downloadId == id }
    }

    fun hasOfflineDownload(metaId: String): Boolean =
        _downloads.value.any { it.metaId == metaId && it.status == DownloadStatus.COMPLETED }

    fun getVaultSizeBytes(): Long =
        vaultDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun createOfflineDataSourceFactory(): DataSource.Factory {
        return CacheDataSource.Factory()
            .setCache(downloadCache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun syncFromExoDownload(download: Download, errorMsg: String?) {
        val id = download.request.id
        val now = System.currentTimeMillis()
        val bytes = download.bytesDownloaded
        val prev = lastBytesMap[id]
        val speed = if (prev != null && now > prev.first && download.state == Download.STATE_DOWNLOADING) {
            (((bytes - prev.second).coerceAtLeast(0L) * 1000L) / (now - prev.first))
        } else 0L
        lastBytesMap[id] = now to bytes

        val status = when (download.state) {
            Download.STATE_QUEUED -> DownloadStatus.QUEUED
            Download.STATE_DOWNLOADING -> DownloadStatus.DOWNLOADING
            Download.STATE_STOPPED -> DownloadStatus.PAUSED
            Download.STATE_COMPLETED -> DownloadStatus.COMPLETED
            Download.STATE_FAILED -> DownloadStatus.FAILED
            else -> DownloadStatus.QUEUED
        }
        val percent = if (status == DownloadStatus.COMPLETED) {
            100f
        } else {
            download.percentDownloaded.takeIf { it >= 0f } ?: 0f
        }

        val updated = _downloads.value.map { rec ->
            if (rec.downloadId == id) {
                rec.copy(
                    status = status,
                    progressPercent = percent,
                    bytesDownloaded = bytes,
                    totalBytes = download.contentLength.takeIf { it > 0L } ?: rec.totalBytes,
                    speedBytesPerSec = speed,
                    errorMessage = errorMsg ?: rec.errorMessage
                )
            } else rec
        }
        persist(updated)
    }

    private fun updateStatus(downloadId: String, status: DownloadStatus) {
        val updated = _downloads.value.map {
            if (it.downloadId == downloadId) it.copy(status = status, speedBytesPerSec = 0L) else it
        }
        persist(updated)
    }

    private fun persist(records: List<DownloadRecord>) {
        _downloads.value = records
        storage.saveDownloads(records)
    }
}
