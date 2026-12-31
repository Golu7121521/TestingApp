package com.cinestream.app.data.download

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.offline.DefaultDownloadIndex
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadHelper
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.offline.DownloaderFactory
import androidx.media3.exoplayer.scheduler.Scheduler
import com.cinestream.app.MainActivity
import com.cinestream.app.R
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.network.NetworkClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

@Serializable
data class DownloadMeta(
    val metaId: String,
    val type: String,
    val name: String,
    val poster: String? = null,
    val background: String? = null,
    val year: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val quality: String = "Auto",
    val provider: String = "",
    val stream: StreamSource
) {
    val key: String
        get() = if (season != null && episode != null) "$metaId:$season:$episode" else metaId
}

/** Immutable snapshot so Compose sees every download progress and speed tick. */
data class DownloadEntry(
    val request: DownloadRequest,
    val meta: DownloadMeta,
    val state: Int,
    val percent: Float,
    val bytes: Long,
    val contentLength: Long,
    val speedBytesPerSec: Long,
    val paused: Boolean,
    val failureReason: Int,
    val startTimeMs: Long
) {
    val isCompleted: Boolean get() = state == Download.STATE_COMPLETED
    val isFailed: Boolean get() = state == Download.STATE_FAILED
    val isDownloading: Boolean get() = state == Download.STATE_DOWNLOADING
    val isQueued: Boolean get() = state == Download.STATE_QUEUED || state == Download.STATE_RESTARTING
    val isPaused: Boolean get() = paused || state == Download.STATE_STOPPED
    val isActive: Boolean get() = isDownloading || isQueued

    val progressFraction: Float
        get() = computeProgressFraction(isCompleted, percent, bytes, contentLength)

    companion object {
        fun computeProgressFraction(
            isCompleted: Boolean,
            percent: Float,
            bytes: Long,
            contentLength: Long
        ): Float = when {
            isCompleted -> 1f
            percent >= 0f -> (percent / 100f).coerceIn(0f, 1f)
            contentLength > 0L -> (bytes.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
    }
}

@OptIn(UnstableApi::class)
object Downloads {
    private const val PAUSED = 1
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _items = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val items = _items.asStateFlow()

    private val _storageBytes = MutableStateFlow(0L)
    val storageBytes = _storageBytes.asStateFlow()

    private val speedSamples = ConcurrentHashMap<String, Pair<Long, Long>>() // id -> (bytes, timestampMs)

    private val downloadsDir: File
        get() = File(app.noBackupFilesDir, "downloads")

    private val subtitlesRootDir: File
        get() = File(app.noBackupFilesDir, "subtitles")

    private val database by lazy { StandaloneDatabaseProvider(app) }
    val cache by lazy {
        SimpleCache(downloadsDir, NoOpCacheEvictor(), database)
    }

    private fun mergedHeaders(headers: Map<String, String>): Map<String, String> {
        val hasUa = headers.keys.any { it.equals("User-Agent", ignoreCase = true) }
        return if (hasUa) headers else mapOf("User-Agent" to NetworkClient.CHROME_USER_AGENT) + headers
    }

    private fun upstream(headers: Map<String, String>) = DefaultDataSource.Factory(
        app,
        OkHttpDataSource.Factory(NetworkClient.okHttpClient)
            .setDefaultRequestProperties(mergedHeaders(headers))
    )

    private fun cacheFactory(headers: Map<String, String>) =
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream(headers))

    /** Read-only factory for offline playback inside the app's private storage. */
    fun playbackFactory(headers: Map<String, String>) =
        cacheFactory(headers).setCacheWriteDataSinkFactory(null)

    private fun decode(request: DownloadRequest): DownloadMeta? = runCatching {
        NetworkClient.json.decodeFromString<DownloadMeta>(request.data.decodeToString())
    }.getOrNull()

    val manager: DownloadManager by lazy {
        val executor = Executors.newFixedThreadPool(4)
        val factory = DownloaderFactory { request ->
            val headers = decode(request)?.stream?.headers.orEmpty()
            DefaultDownloaderFactory(cacheFactory(headers), executor).createDownloader(request)
        }
        DownloadManager(app, DefaultDownloadIndex(database), factory).apply {
            maxParallelDownloads = 2
        }
    }

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        manager.addListener(object : DownloadManager.Listener {
            override fun onInitialized(downloadManager: DownloadManager) = refresh()
            override fun onDownloadChanged(
                downloadManager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) {
                if (download.state != Download.STATE_DOWNLOADING) {
                    speedSamples.remove(download.request.id)
                }
                refresh()
            }

            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                speedSamples.remove(download.request.id)
                subtitleDir(download.request.id).deleteRecursively()
                legacySubtitleDir(download.request.id).deleteRecursively()
                refresh()
            }
        })

        scope.launch {
            while (true) {
                val hasActive = manager.currentDownloads.any {
                    it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED
                }
                if (hasActive) refresh()
                delay(850)
            }
        }
        refresh()
    }

    /** Starts the foreground DownloadService only if there are non-paused downloads waiting. */
    fun resumeServiceIfPending() {
        if (!::app.isInitialized) return
        scope.launch {
            val hasPending = withContext(Dispatchers.IO) {
                runCatching {
                    manager.downloadIndex.getDownloads(
                        Download.STATE_QUEUED,
                        Download.STATE_DOWNLOADING,
                        Download.STATE_RESTARTING
                    ).use { cursor ->
                        cursor.moveToNext()
                    }
                }.getOrDefault(false)
            }
            if (hasPending) {
                runCatching { DownloadService.start(app, MediaDownloadService::class.java) }
            }
        }
    }

    private fun refresh() {
        scope.launch {
            val (stored, diskBytes) = withContext(Dispatchers.IO) {
                val list = runCatching {
                    buildList {
                        manager.downloadIndex.getDownloads().use { c ->
                            while (c.moveToNext()) add(c.download)
                        }
                    }
                }.getOrDefault(emptyList())
                val used = computeDirectorySize(downloadsDir) + computeDirectorySize(subtitlesRootDir)
                list to used
            }

            val now = System.currentTimeMillis()
            val live = manager.currentDownloads.associateBy { it.request.id }
            val nextItems = stored.map { live[it.request.id] ?: it }
                .filter { it.state != Download.STATE_REMOVING }
                .sortedByDescending { it.startTimeMs }
                .mapNotNull { d ->
                    val meta = decode(d.request) ?: return@mapNotNull null
                    val speed = if (d.state == Download.STATE_DOWNLOADING) {
                        val prev = speedSamples[d.request.id]
                        speedSamples[d.request.id] = d.bytesDownloaded to now
                        if (prev != null && now > prev.second) {
                            val dtMs = now - prev.second
                            val dBytes = (d.bytesDownloaded - prev.first).coerceAtLeast(0L)
                            (dBytes * 1000L) / dtMs
                        } else 0L
                    } else {
                        speedSamples.remove(d.request.id)
                        0L
                    }
                    DownloadEntry(
                        request = d.request,
                        meta = meta,
                        state = d.state,
                        percent = if (d.percentDownloaded < 0f) -1f
                        else d.percentDownloaded.coerceIn(0f, 100f),
                        bytes = d.bytesDownloaded.coerceAtLeast(0L),
                        contentLength = d.contentLength,
                        speedBytesPerSec = speed,
                        paused = d.stopReason == PAUSED,
                        failureReason = d.failureReason,
                        startTimeMs = d.startTimeMs
                    )
                }

            _items.value = nextItems
            _storageBytes.value = diskBytes
        }
    }

    private fun computeDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun findEntry(metaId: String, season: Int? = null, episode: Int? = null): DownloadEntry? {
        val key = if (season != null && episode != null) "$metaId:$season:$episode" else metaId
        return _items.value.firstOrNull { it.request.id == key }
    }

    fun findCompleted(metaId: String, season: Int? = null, episode: Int? = null): DownloadEntry? {
        return findEntry(metaId, season, episode)?.takeIf { it.isCompleted }
    }

    private fun toast(text: String) = Toast.makeText(app, text, Toast.LENGTH_SHORT).show()

    fun enqueue(meta: DownloadMeta) {
        val existing = _items.value.firstOrNull { it.request.id == meta.key }
        if (existing != null) {
            when {
                existing.isCompleted -> toast("Already downloaded inside CineStream")
                existing.isPaused -> {
                    resume(existing.request.id)
                    toast("Resuming download...")
                }
                existing.isFailed -> {
                    retry(existing.request)
                    toast("Retrying download...")
                }
                else -> toast("Already downloading. Check Library tab.")
            }
            return
        }

        val url = meta.stream.url.trim()
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            toast("This stream URL cannot be downloaded offline.")
            return
        }

        toast("Preparing in-app download...")
        scope.launch {
            val stream = meta.stream.copy(subtitles = saveSubtitles(meta))
            val data = NetworkClient.json.encodeToString(meta.copy(stream = stream)).encodeToByteArray()
            val item = MediaItem.Builder()
                .setMediaId(meta.key)
                .setUri(Uri.parse(stream.url))
                .setMimeType(
                    when {
                        stream.isHls -> MimeTypes.APPLICATION_M3U8
                        stream.isDash -> MimeTypes.APPLICATION_MPD
                        else -> null
                    }
                )
                .build()
            if (!stream.isHls && !stream.isDash) {
                add(DownloadRequest.Builder(meta.key, Uri.parse(stream.url)).setData(data).build())
                return@launch
            }

            // HLS/DASH: pick best track up to 1080p instead of pulling every bitrate variant.
            val helper = DownloadHelper.Factory()
                .setDataSourceFactory(upstream(stream.headers))
                .setRenderersFactory(DefaultRenderersFactory(app))
                .setTrackSelectionParameters(
                    TrackSelectionParameters.Builder()
                        .setMaxVideoSize(Int.MAX_VALUE, 1080)
                        .setForceHighestSupportedBitrate(true)
                        .build()
                )
                .create(item)
            helper.prepare(object : DownloadHelper.Callback {
                override fun onPrepared(helper: DownloadHelper, tracksInfoAvailable: Boolean) {
                    val built = helper.getDownloadRequest(data)
                    add(
                        DownloadRequest.Builder(meta.key, built.uri)
                            .setMimeType(built.mimeType)
                            .setStreamKeys(built.streamKeys)
                            .setData(data)
                            .build()
                    )
                    helper.release()
                }

                override fun onPrepareError(helper: DownloadHelper, e: IOException) {
                    toast("This source can't be downloaded. Try another source.")
                    helper.release()
                }
            })
        }
    }

    private fun add(request: DownloadRequest) {
        runCatching {
            DownloadService.sendAddDownload(app, MediaDownloadService::class.java, request, false)
        }.onSuccess { toast("Downloading inside CineStream › Library") }
            .onFailure { toast("Couldn't start the download") }
    }

    private fun legacySubtitleDir(id: String) =
        File(subtitlesRootDir, "${id.hashCode()}")

    private fun subtitleDir(id: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(id.toByteArray())
            .take(12).joinToString("") { "%02x".format(it) }
        return File(subtitlesRootDir, digest)
    }

    private suspend fun saveSubtitles(meta: DownloadMeta) = withContext(Dispatchers.IO) {
        val dir = subtitleDir(meta.key).apply { mkdirs() }
        meta.stream.subtitles.take(8).mapIndexedNotNull { i, sub ->
            runCatching {
                val lower = sub.url.lowercase()
                val ext = listOf("vtt", "ass", "ssa").firstOrNull { ".$it" in lower } ?: "srt"
                val file = File(dir, "$i.$ext")
                val request = Request.Builder().url(sub.url)
                    .header("User-Agent", NetworkClient.CHROME_USER_AGENT).build()
                NetworkClient.okHttpClient.newCall(request).execute().use { r ->
                    check(r.isSuccessful)
                    file.writeBytes(r.body!!.bytes())
                }
                sub.copy(url = Uri.fromFile(file).toString())
            }.getOrNull()
        }
    }

    fun pause(id: String) {
        runCatching {
            DownloadService.sendSetStopReason(app, MediaDownloadService::class.java, id, PAUSED, false)
        }
    }

    fun resume(id: String) {
        runCatching {
            DownloadService.sendSetStopReason(
                app, MediaDownloadService::class.java, id, Download.STOP_REASON_NONE, false
            )
            DownloadService.start(app, MediaDownloadService::class.java)
        }
    }

    fun pauseAll() {
        _items.value.filter { it.isActive }.forEach { pause(it.request.id) }
    }

    fun resumeAll() {
        _items.value.filter { it.isPaused && !it.isCompleted && !it.isFailed }.forEach { resume(it.request.id) }
    }

    /** Re-adding a failed request restarts it and keeps the bytes already cached. */
    fun retry(request: DownloadRequest) {
        runCatching {
            DownloadService.sendAddDownload(app, MediaDownloadService::class.java, request, false)
        }
    }

    fun delete(id: String) {
        runCatching {
            DownloadService.sendRemoveDownload(app, MediaDownloadService::class.java, id, false)
        }
    }

    fun clearAll() {
        runCatching {
            DownloadService.sendRemoveAllDownloads(app, MediaDownloadService::class.java, false)
        }
        scope.launch(Dispatchers.IO) {
            subtitlesRootDir.deleteRecursively()
        }
    }
}

@OptIn(UnstableApi::class)
class MediaDownloadService : DownloadService(
    41, 1000L, CHANNEL, R.string.download_channel, 0
) {
    override fun getDownloadManager(): DownloadManager = Downloads.manager

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", "library")
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return DownloadNotificationHelper(this, CHANNEL).buildProgressNotification(
            this,
            android.R.drawable.stat_sys_download,
            openIntent,
            null,
            downloads,
            notMetRequirements
        )
    }

    private companion object {
        const val CHANNEL = "downloads"
    }
}
