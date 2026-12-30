package com.stremio.client.data.download

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.stremio.client.data.network.NetworkModule
import com.stremio.client.data.torrent.TorrentStreamEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

@Serializable
data class InAppDownloadItem(
    val id: String,
    val title: String,
    val poster: String? = null,
    val fileName: String,
    val filePath: String,
    val url: String = "",
    val isTorrent: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedKbps: Int = 0,
    val status: String = STATUS_DOWNLOADING,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f

    val isCompleted: Boolean get() = status == STATUS_COMPLETED
    val isDownloading: Boolean get() = status == STATUS_DOWNLOADING
    val isFailed: Boolean get() = status == STATUS_FAILED

    companion object {
        const val STATUS_DOWNLOADING = "DOWNLOADING"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_FAILED = "FAILED"
    }
}

object VideoDownloader {

    private const val PREFS_NAME = "inapp_downloads_meta"
    private const val KEY_ITEMS = "items_json"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _downloads = MutableStateFlow<List<InAppDownloadItem>>(emptyList())
    val downloadsState: StateFlow<List<InAppDownloadItem>> = _downloads.asStateFlow()

    @Volatile
    private var initialized = false

    private val downloadClient by lazy {
        NetworkModule.okHttpClient.newBuilder()
            .apply { interceptors().clear() }
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .build()
    }

    @Synchronized
    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appCtx = context.applicationContext
        val raw = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_ITEMS, "").orEmpty()
        val restored = if (raw.isBlank()) {
            emptyList()
        } else {
            runCatching { NetworkModule.json.decodeFromString<List<InAppDownloadItem>>(raw) }.getOrDefault(emptyList())
        }.mapNotNull { item ->
            when {
                item.isCompleted && item.filePath.isNotBlank() && File(item.filePath).exists() -> item
                item.isDownloading && !activeJobs.containsKey(item.id) -> item.copy(
                    status = InAppDownloadItem.STATUS_FAILED,
                    speedKbps = 0,
                    errorMessage = "Interrupted"
                )
                item.isFailed -> item
                else -> null
            }
        }
        _downloads.value = restored
        persist(appCtx, restored)
    }

    private fun persist(context: Context, list: List<InAppDownloadItem>) {
        runCatching {
            val encoded = NetworkModule.json.encodeToString(list)
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ITEMS, encoded)
                .apply()
        }
    }

    private fun updateItem(context: Context, id: String, persistNow: Boolean = false, transform: (InAppDownloadItem) -> InAppDownloadItem) {
        var snapshot: List<InAppDownloadItem> = emptyList()
        _downloads.update { list ->
            val updated = list.map { if (it.id == id) transform(it) else it }
            snapshot = updated
            updated
        }
        if (persistNow) persist(context, snapshot)
    }

    private fun showToast(context: Context, message: String) {
        mainHandler.post {
            Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    fun downloadDirectVideo(
        context: Context,
        url: String,
        title: String,
        headers: Map<String, String> = emptyMap(),
        poster: String? = null
    ) {
        val appCtx = context.applicationContext
        init(appCtx)

        if (".m3u8" in url || ".mpd" in url) {
            showToast(appCtx, "Streaming playlist (.m3u8/.mpd) cannot be downloaded. Pick another link.")
            return
        }

        val safeName = title.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().take(55).ifBlank { "video" }
        val ext = Uri.parse(url).lastPathSegment?.substringAfterLast('.', "")
            ?.takeIf { it.length in 2..4 && it.all { c -> c.isLetterOrDigit() } }
            ?: "mp4"
        val id = UUID.randomUUID().toString()
        val downloadDir = File(appCtx.filesDir, "inapp_downloads").apply { mkdirs() }
        val fileName = "${safeName}_${id.take(6)}.$ext"
        val targetFile = File(downloadDir, fileName)

        val item = InAppDownloadItem(
            id = id,
            title = title,
            poster = poster?.takeIf { it.isNotBlank() },
            fileName = fileName,
            filePath = targetFile.absolutePath,
            url = url,
            isTorrent = false,
            status = InAppDownloadItem.STATUS_DOWNLOADING
        )

        val updatedList = listOf(item) + _downloads.value
        _downloads.value = updatedList
        persist(appCtx, updatedList)
        showToast(appCtx, "Downloading in app: $title. Check Library.")

        val job = scope.launch {
            try {
                val requestBuilder = Request.Builder().url(url)
                headers.forEach { (k, v) -> requestBuilder.addHeader(k, v) }
                if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
                    requestBuilder.addHeader("User-Agent", NetworkModule.DEFAULT_USER_AGENT)
                }

                downloadClient.newCall(requestBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("HTTP ${response.code}")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty response")
                    val total = body.contentLength().coerceAtLeast(0L)
                    updateItem(appCtx, id) { it.copy(totalBytes = total) }

                    var downloaded = 0L
                    var lastReportTime = System.currentTimeMillis()
                    var lastReportBytes = 0L
                    val buffer = ByteArray(64 * 1024)

                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            while (isActive) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastReportTime
                                if (elapsed >= 400L) {
                                    val deltaBytes = downloaded - lastReportBytes
                                    val speedKbps = ((deltaBytes * 1000L) / elapsed / 1024L).toInt().coerceAtLeast(0)
                                    lastReportTime = now
                                    lastReportBytes = downloaded
                                    updateItem(appCtx, id) {
                                        it.copy(
                                            downloadedBytes = downloaded,
                                            totalBytes = if (total > 0L) total else downloaded,
                                            speedKbps = speedKbps
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!isActive) {
                        targetFile.delete()
                        return@launch
                    }

                    val finalSize = targetFile.length().coerceAtLeast(downloaded)
                    updateItem(appCtx, id, persistNow = true) {
                        it.copy(
                            downloadedBytes = finalSize,
                            totalBytes = if (total > 0L) total else finalSize,
                            speedKbps = 0,
                            status = InAppDownloadItem.STATUS_COMPLETED,
                            errorMessage = null
                        )
                    }
                    showToast(appCtx, "Download complete: $title")
                }
            } catch (e: CancellationException) {
                targetFile.delete()
                throw e
            } catch (e: Exception) {
                targetFile.delete()
                updateItem(appCtx, id, persistNow = true) {
                    it.copy(
                        speedKbps = 0,
                        status = InAppDownloadItem.STATUS_FAILED,
                        errorMessage = e.message ?: "Download failed"
                    )
                }
                showToast(appCtx, "Download failed: ${e.message ?: "Error"}")
            } finally {
                activeJobs.remove(id)
            }
        }
        activeJobs[id] = job
    }

    fun downloadTorrentVideo(
        context: Context,
        magnetUri: String,
        fileIdx: Int?,
        title: String = "Torrent Video",
        poster: String? = null
    ) {
        val appCtx = context.applicationContext
        init(appCtx)

        val id = UUID.randomUUID().toString()
        val item = InAppDownloadItem(
            id = id,
            title = title,
            poster = poster?.takeIf { it.isNotBlank() },
            fileName = title,
            filePath = "",
            url = magnetUri,
            isTorrent = true,
            status = InAppDownloadItem.STATUS_DOWNLOADING
        )
        val updatedList = listOf(item) + _downloads.value
        _downloads.value = updatedList
        persist(appCtx, updatedList)

        TorrentStreamEngine.startBackgroundDownload(
            context = appCtx,
            downloadId = id,
            magnetUri = magnetUri,
            preferredFileIdx = fileIdx,
            onStatus = { status -> showToast(appCtx, status) },
            onProgress = { prog ->
                if (prog.errorMessage != null) {
                    updateItem(appCtx, id, persistNow = true) {
                        it.copy(
                            status = InAppDownloadItem.STATUS_FAILED,
                            speedKbps = 0,
                            errorMessage = prog.errorMessage
                        )
                    }
                } else {
                    updateItem(appCtx, id, persistNow = prog.isFinished) {
                        it.copy(
                            fileName = prog.fileName.ifBlank { it.fileName },
                            filePath = prog.filePath.ifBlank { it.filePath },
                            downloadedBytes = prog.downloadedBytes,
                            totalBytes = prog.totalBytes,
                            speedKbps = if (prog.isFinished) 0 else prog.speedKbps,
                            status = if (prog.isFinished) InAppDownloadItem.STATUS_COMPLETED else InAppDownloadItem.STATUS_DOWNLOADING
                        )
                    }
                    if (prog.isFinished) {
                        showToast(appCtx, "Download complete: $title")
                    }
                }
            }
        )
    }

    fun cancelOrDelete(context: Context, id: String) {
        val appCtx = context.applicationContext
        init(appCtx)
        activeJobs.remove(id)?.cancel()
        TorrentStreamEngine.cancelBackgroundDownload(id)
        val existing = _downloads.value.firstOrNull { it.id == id }
        if (existing != null && existing.filePath.isNotBlank()) {
            runCatching { File(existing.filePath).delete() }
        }
        val updated = _downloads.value.filterNot { it.id == id }
        _downloads.value = updated
        persist(appCtx, updated)
    }
}
