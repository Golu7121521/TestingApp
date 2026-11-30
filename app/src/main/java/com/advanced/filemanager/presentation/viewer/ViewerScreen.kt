@file:OptIn(ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.viewer

import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.model.categoryOf
import com.advanced.filemanager.data.model.fileExtension
import com.advanced.filemanager.filesystem.TextIO
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.appBarColors
import com.advanced.filemanager.utils.formatDate
import com.advanced.filemanager.utils.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.StringReader
import java.io.StringWriter
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.stream.StreamResult
import javax.xml.transform.stream.StreamSource

@Composable
fun ViewerScreen(path: String, vm: MainViewModel) {
    val file = remember(path) { File(path) }
    val ext = fileExtension(file.name)
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text(file.name, maxLines = 1) },
                actions = {
                    if (ext == "json" || ext == "xml") IconButton(onClick = { vm.openInEditor(file) }) { Icon(Icons.Default.Edit, "Edit") }
                    IconButton(onClick = { vm.share(listOf(file)) }) { Icon(Icons.Default.Share, "Share") }
                    TextButton(onClick = { vm.openExternal(file, true) }) { Text("Open with", color = Color.White) }
                }
            )
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            if (!file.exists()) {
                EmptyState(Icons.Default.Warning, "File not found")
            } else when {
                categoryOf(ext) == FileCategory.IMAGES -> ImageViewer(file)
                ext == "pdf" -> PdfViewer(file)
                categoryOf(ext) == FileCategory.AUDIO || categoryOf(ext) == FileCategory.VIDEOS -> MediaInfo(file, categoryOf(ext) == FileCategory.VIDEOS)
                ext == "json" || ext == "xml" -> StructuredText(file, ext)
                else -> StructuredText(file, ext)
            }
        }
    }
}

@Composable
private fun ImageViewer(file: File) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                scale = (scale * zoom).coerceIn(1f, 6f)
                offset = if (scale == 1f) Offset.Zero else offset + pan
            }
        }
    ) {
        AsyncImage(
            model = file,
            contentDescription = file.name,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
        )
    }
}

@Composable
private fun PdfViewer(file: File) {
    val mutex = remember { Mutex() }
    val holder = remember(file) {
        try {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd to PdfRenderer(pfd)
        } catch (e: Exception) {
            null
        }
    }
    DisposableEffect(holder) {
        onDispose {
            try { holder?.second?.close(); holder?.first?.close() } catch (_: Exception) {}
        }
    }
    if (holder == null) {
        EmptyState(Icons.Default.Warning, "Cannot open PDF", "The file may be damaged or password protected.")
        return
    }
    val renderer = holder.second
    LazyColumn(Modifier.fillMaxSize().background(Color(0xFF555555)), contentPadding = androidx.compose.foundation.layout.PaddingValues(8.dp)) {
        items(renderer.pageCount) { index ->
            val bmp by produceState<Bitmap?>(null, index) {
                value = withContext(Dispatchers.IO) {
                    mutex.withLock {
                        try {
                            val page = renderer.openPage(index)
                            try {
                                val w = 1080
                                val h = (w.toFloat() * page.height / page.width).toInt().coerceAtLeast(1)
                                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                b.eraseColor(AColor.WHITE)
                                page.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                b
                            } finally {
                                page.close()
                            }
                        } catch (e: Exception) {
                            null
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                val b = bmp
                if (b != null) {
                    Image(b.asImageBitmap(), "Page ${index + 1}", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                } else {
                    Box(Modifier.fillMaxWidth().height(300.dp).background(Color.White), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            }
        }
    }
}

@Composable
private fun MediaInfo(file: File, video: Boolean) {
    val rows by produceState<List<Pair<String, String>>?>(null, file) {
        value = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(file.absolutePath)
                fun m(k: Int) = r.extractMetadata(k)
                buildList {
                    add("Name" to file.name)
                    add("Size" to formatSize(file.length()))
                    add("Modified" to formatDate(file.lastModified()))
                    m(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)?.let { add("Type" to it) }
                    m(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                        val s = it / 1000
                        add("Duration" to String.format("%d:%02d:%02d", s / 3600, (s % 3600) / 60, s % 60))
                    }
                    m(MediaMetadataRetriever.METADATA_KEY_TITLE)?.let { add("Title" to it) }
                    m(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.let { add("Artist" to it) }
                    m(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.let { add("Album" to it) }
                    m(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()?.let { add("Bitrate" to "${it / 1000} kbps") }
                    if (video) {
                        val w = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        val h = m(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        if (w != null && h != null) add("Resolution" to "$w x $h")
                    }
                }
            } catch (e: Exception) {
                listOf("Name" to file.name, "Size" to formatSize(file.length()), "Info" to "Metadata could not be read.")
            } finally {
                try { r.release() } catch (_: Exception) {}
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        if (video) {
            AsyncImage(model = file, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth().height(220.dp))
        }
        val list = rows
        if (list == null) CircularProgressIndicator(Modifier.padding(16.dp)) else list.forEach { (k, v) ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(v)
            }
        }
        Text("Use \"Open with\" to play this file in a media app.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp))
    }
}

private fun prettyJson(t: String): String {
    val s = t.trim()
    return if (s.startsWith("[")) JSONArray(s).toString(2) else JSONObject(s).toString(2)
}

private fun prettyXml(t: String): String {
    val tf = TransformerFactory.newInstance().newTransformer()
    tf.setOutputProperty(OutputKeys.INDENT, "yes")
    tf.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2")
    val out = StringWriter()
    tf.transform(StreamSource(StringReader(t)), StreamResult(out))
    return out.toString()
}

@Composable
private fun StructuredText(file: File, ext: String) {
    val state by produceState<Triple<List<String>, String?, Boolean>?>(null, file) {
        value = withContext(Dispatchers.IO) {
            try {
                if (TextIO.isBinary(file)) {
                    Triple(emptyList(), "This is a binary file and cannot be shown as text.", false)
                } else {
                    val loaded = TextIO.load(file, 512 * 1024)
                    var text = loaded.text
                    var note: String? = null
                    if (!loaded.truncated) {
                        try {
                            if (ext == "json") text = prettyJson(text)
                            if (ext == "xml") text = prettyXml(text)
                        } catch (e: Exception) {
                            note = "Could not format as ${ext.uppercase()}: ${e.message}"
                        }
                    } else {
                        note = "Showing the first 512 KB only."
                    }
                    Triple(text.split('\n'), note, loaded.truncated)
                }
            } catch (e: Exception) {
                Triple(emptyList(), "Cannot read file: ${e.message}", false)
            }
        }
    }
    val s = state
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    Column(Modifier.fillMaxSize()) {
        s.second?.let { Text(it, Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp), style = MaterialTheme.typography.labelMedium) }
        SelectionContainer(Modifier.weight(1f)) {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
                itemsIndexed(s.first) { _, line ->
                    Text(line.ifEmpty { " " }, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                }
            }
        }
    }
}
