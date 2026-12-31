package com.cinestream.app.data.download

import android.app.Notification
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.annotation.OptIn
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
import com.cinestream.app.R
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.network.NetworkClient
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Request
import java.io.File
import java.io.IOException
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
    val key: String get() = if (season != null && episode != null) "$metaId:$season:$episode" else metaId
}

/** Immutable snapshot, so Compose sees every progress change. */
data class DownloadEntry(
    val request: DownloadRequest,
    val meta: DownloadMeta,
    val state: Int,
    val percent: Float,
    val bytes: Long,
    val paused: Boolean
)

@OptIn(UnstableApi::class)
object Downloads {
    private const val PAUSED = 1
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _items = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val items = _items.asStateFlow()

    private val database by lazy { StandaloneDatabaseProvider(app) }
    val cache by lazy {
        SimpleCache(File(app.noBackupFilesDir, "downloads"), NoOpCacheEvictor(), database)
    }

    private fun upstream(headers: Map<String, String>) = DefaultDataSource.Factory(
        app,
        OkHttpDataSource.Factory(NetworkClient.okHttpClient).setDefaultRequestProperties(
            mapOf("User-Agent" to NetworkClient.CHROME_USER_AGENT) + headers
        )
    )

    private fun cacheFactory(headers: Map<String, String>) =
        CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(upstream(headers))

    /** Read-only factory for playing a downloaded title. */
    fun playbackFactory(headers: Map<String, String>) =
        cacheFactory(headers).setCacheWriteDataSinkFactory(null)

    private fun decode(request: DownloadRequest): DownloadMeta? = runCatching {
        NetworkClient.json.decodeFromString<DownloadMeta>(request.data.decodeToString())
    }.getOrNull()

    val manager: DownloadManager by lazy {
        val executor = Executors.newFixedThreadPool(4)
        // Each source needs its own HTTP headers, so build a downloader per request.
        val factory = DownloaderFactory { request ->
            val headers = decode(request)?.stream?.headers.orEmpty()
            DefaultDownloaderFactory(cacheFactory(headers), executor).createDownloader(request)
        }
        DownloadManager(app, DefaultDownloadIndex(database), factory).apply {
            maxParallelDownloads = 2
        }
    }

    fun init(context: Context) {
        app = context.applicationContext
        manager.addListener(object : DownloadManager.Listener {
            override fun onInitialized(downloadManager: DownloadManager) = refresh()
            override fun onDownloadChanged(
                downloadManager: DownloadManager, download: Download, finalException: Exception?
            ) = refresh()
            override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) {
                subtitleDir(download.request.id).deleteRecursively()
                refresh()
            }
        })
        // The manager has no progress callback, so poll while something is active.
        scope.launch {
            while (true) {
                if (manager.currentDownloads.any { it.state == Download.STATE_DOWNLOADING }) refresh()
                delay(1000)
            }
        }
        refresh()
    }

    private fun refresh() {
        scope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching {
                    buildList {
                        manager.downloadIndex.getDownloads().use { c ->
                            while (c.moveToNext()) add(c.download)
                        }
                    }
                }.getOrDefault(emptyList())
            }
            // In-memory downloads carry live progress; the index can lag behind.
            val live = manager.currentDownloads.associateBy { it.request.id }
            _items.value = stored.map { live[it.request.id] ?: it }
                .filter { it.state != Download.STATE_REMOVING }
                .sortedByDescending { it.startTimeMs }
                .mapNotNull { d ->
                    val meta = decode(d.request) ?: return@mapNotNull null
                    DownloadEntry(
                        d.request, meta, d.state,
                        d.percentDownloaded.coerceAtLeast(0f), d.bytesDownloaded,
                        d.stopReason == PAUSED
                    )
                }
        }
    }

    private fun toast(text: String) = Toast.makeText(app, text, Toast.LENGTH_SHORT).show()

    fun enqueue(meta: DownloadMeta) {
        if (_items.value.any { it.request.id == meta.key }) {
            toast("Already in Downloads. Delete it first to change source.")
            return
        }
        toast("Preparing download…")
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
            // HLS/DASH: pick one rendition (up to 1080p) instead of downloading every variant.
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
                    toast("This source can't be downloaded. Try another one.")
                    helper.release()
                }
            })
        }
    }

    private fun add(request: DownloadRequest) {
        runCatching {
            DownloadService.sendAddDownload(app, MediaDownloadService::class.java, request, false)
        }.onSuccess { toast("Added to Library › Downloads") }
            .onFailure { toast("Couldn't start the download") }
    }

    private fun subtitleDir(id: String) =
        File(app.noBackupFilesDir, "subtitles/${id.hashCode()}")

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

    fun pause(id: String) = DownloadService.sendSetStopReason(
        app, MediaDownloadService::class.java, id, PAUSED, false
    )

    fun resume(id: String) = DownloadService.sendSetStopReason(
        app, MediaDownloadService::class.java, id, Download.STOP_REASON_NONE, false
    )

    /** Re-adding a failed request restarts it and keeps the bytes already cached. */
    fun retry(request: DownloadRequest) =
        DownloadService.sendAddDownload(app, MediaDownloadService::class.java, request, false)

    fun delete(id: String) =
        DownloadService.sendRemoveDownload(app, MediaDownloadService::class.java, id, false)
}

@OptIn(UnstableApi::class)
class MediaDownloadService : DownloadService(
    41, 1000L, CHANNEL, R.string.download_channel, 0
) {
    override fun getDownloadManager(): DownloadManager = Downloads.manager

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>, notMetRequirements: Int
    ): Notification = DownloadNotificationHelper(this, CHANNEL).buildProgressNotification(
        this, android.R.drawable.stat_sys_download, null, null, downloads, notMetRequirements
    )

    private companion object {
        const val CHANNEL = "downloads"
    }
}
