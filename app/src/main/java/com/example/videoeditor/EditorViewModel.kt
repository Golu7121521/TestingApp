package com.example.videoeditor

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

const val MIN_CLIP_MS = 500L

data class Clip(
    val uri: Uri,
    val name: String,
    val durationMs: Long,
    val startMs: Long = 0L,
    val endMs: Long = durationMs,
    val muted: Boolean = false,
    val id: String = UUID.randomUUID().toString()
) {
    val trimmedMs: Long get() = endMs - startMs
}

enum class ExportState { IDLE, RUNNING, DONE, FAILED }

fun formatTime(ms: Long): String =
    "%d:%02d.%d".format(ms / 60000, (ms / 1000) % 60, (ms % 1000) / 100)

class EditorViewModel(private val app: Application) : AndroidViewModel(app) {

    val clips = mutableStateListOf<Clip>()
    var selectedIndex by mutableStateOf(-1)
    var exportState by mutableStateOf(ExportState.IDLE)
    var exportProgress by mutableStateOf(0f)
    var message by mutableStateOf("")

    private var transformer: Transformer? = null
    private var progressJob: Job? = null

    fun addClips(uris: List<Uri>) {
        var skipped = 0
        for (uri in uris) {
            runCatching {
                app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val duration = readDuration(uri)
            if (duration != null && duration > 0) clips.add(Clip(uri, readName(uri), duration)) else skipped++
        }
        if (selectedIndex < 0 && clips.isNotEmpty()) selectedIndex = 0
        message = if (skipped > 0) "$skipped file(s) could not be read" else ""
    }

    fun remove(index: Int) {
        clips.removeAt(index)
        selectedIndex = if (clips.isEmpty()) -1 else index.coerceAtMost(clips.lastIndex)
    }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in clips.indices) return
        clips.add(target, clips.removeAt(index))
        selectedIndex = target
    }

    fun toggleMute(index: Int) {
        clips[index] = clips[index].copy(muted = !clips[index].muted)
    }

    fun setTrim(index: Int, startMs: Long, endMs: Long) {
        clips[index] = clips[index].copy(startMs = startMs, endMs = endMs)
    }

    fun startExport() {
        if (clips.isEmpty() || exportState == ExportState.RUNNING) return

        val outFile = File(app.cacheDir, "export_${System.currentTimeMillis()}.mp4")
        val items = clips.map { c ->
            val media = MediaItem.Builder()
                .setUri(c.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(c.startMs)
                        .setEndPositionMs(c.endMs)
                        .build()
                )
                .build()
            EditedMediaItem.Builder(media).setRemoveAudio(c.muted).build()
        }
        val composition = Composition.Builder(listOf(EditedMediaItemSequence(items))).build()

        val t = Transformer.Builder(app).build()
        t.addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                progressJob?.cancel()
                saveToGallery(outFile)
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                progressJob?.cancel()
                outFile.delete()
                if (exportState == ExportState.RUNNING) {
                    exportState = ExportState.FAILED
                    message = exportException.message ?: "Export failed"
                }
            }
        })
        transformer = t

        exportState = ExportState.RUNNING
        exportProgress = 0f
        message = ""

        val holder = ProgressHolder()
        progressJob = viewModelScope.launch {
            while (true) {
                if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    exportProgress = holder.progress / 100f
                }
                delay(400)
            }
        }
        t.start(composition, outFile.absolutePath)
    }

    fun cancelExport() {
        transformer?.cancel()
        progressJob?.cancel()
        exportState = ExportState.FAILED
        message = "Export cancelled"
    }

    override fun onCleared() {
        if (exportState == ExportState.RUNNING) transformer?.cancel()
        super.onCleared()
    }

    private fun saveToGallery(file: File) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { copyToGallery(file) }
            file.delete()
            exportState = if (ok) ExportState.DONE else ExportState.FAILED
            message = if (ok) "Saved to Movies/VideoEditor" else "Could not save to gallery"
        }
    }

    private fun copyToGallery(file: File): Boolean {
        val resolver = app.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, "Edit_${System.currentTimeMillis()}.mp4")
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/VideoEditor")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val out = resolver.openOutputStream(uri) ?: error("Cannot open output stream")
            out.use { o -> file.inputStream().use { it.copyTo(o) } }
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) },
                null,
                null
            )
            true
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            false
        }
    }

    private fun readDuration(uri: Uri): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(app, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun readName(uri: Uri): String {
        app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) return cursor.getString(0) ?: "Video"
            }
        return "Video"
    }
}
