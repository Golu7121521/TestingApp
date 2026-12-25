package com.stremio.client.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.data.torrent.TorrentStreamEngine
import com.stremio.client.ui.components.History
import com.stremio.client.ui.viewmodel.MainViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class Item(val name: String, val info: String, val progress: Float?, val uri: String?, val delete: () -> Unit)

private fun downloads(c: Context): List<Item> {
    val dm = c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val list = mutableListOf<Item>()
    dm.query(DownloadManager.Query())?.use { q ->
        fun num(col: String) = q.getLong(q.getColumnIndexOrThrow(col))
        while (q.moveToNext()) {
            val id = num(DownloadManager.COLUMN_ID)
            val done = num(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val total = num(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val status = num(DownloadManager.COLUMN_STATUS).toInt()
            val complete = status == DownloadManager.STATUS_SUCCESSFUL
            val label = when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> "Ready to watch"
                DownloadManager.STATUS_FAILED -> "Failed"
                DownloadManager.STATUS_PAUSED -> "Waiting for network"
                else -> "Downloading"
            }
            val mb = if (total > 0) "${done / 1_048_576} / ${total / 1_048_576} MB" else "${done / 1_048_576} MB"
            list += Item(
                q.getString(q.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)).orEmpty(),
                "$label • $mb",
                if (complete) null else if (total > 0) done.toFloat() / total else 0f,
                if (complete) dm.getUriForDownloadedFile(id)?.toString() else null
            ) { dm.remove(id) }
        }
    }
    // Torrent downloads live in the app's own folder
    val finished = c.getSharedPreferences("torrent_done", 0)
    c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.walk()
        ?.filter { it.isFile && it.extension.lowercase() in setOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts") }
        ?.forEach { file: File ->
            val p = TorrentStreamEngine.downloads[file.name]
            val complete = finished.getBoolean(file.name, false)
            val label = if (complete) "Ready to watch" else if (p != null) "Downloading ${(p * 100).toInt()}%" else "Stopped, download again to resume"
            list += Item(file.name, label, if (complete) null else p ?: 0f, if (complete) file.toURI().toString() else null) { file.delete() }
        }
    return list
}

@Composable
private fun ListRow(title: String, subtitle: String, poster: String?, progress: Float? = null, onClick: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(64.dp, 92.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.background), Alignment.Center) {
            if (poster.isNullOrBlank()) Icon(Icons.Default.PlayArrow, null)
            else AsyncImage(poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
        trailing()
    }
}

@Composable
fun LibraryScreen(viewModel: MainViewModel, onOpen: (String, String, String) -> Unit, onPlay: (String, String) -> Unit) {
    val context = LocalContext.current
    val saved by viewModel.library.collectAsState()
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("Downloads") }
    var files by remember { mutableStateOf<List<Item>>(emptyList()) }
    LaunchedEffect(Unit) {
        while (true) {
            files = withContext(Dispatchers.IO) { runCatching { downloads(context) }.getOrDefault(emptyList()) }
            delay(1000)
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Downloads", "Recent", "Saved").forEach { FilterChip(selected = tab == it, onClick = { tab = it }, label = { Text(it) }) }
        }
        val titles = if (tab == "Saved") saved else History.read(context, "recent")
        if (if (tab == "Downloads") files.isEmpty() else titles.isEmpty()) Text("Nothing here yet.", Modifier.padding(16.dp))
        LazyColumn(contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (tab == "Downloads") items(files) { f ->
                ListRow(f.name, f.info, null, f.progress, { f.uri?.let { onPlay(it, f.name) } }) {
                    IconButton(onClick = f.delete) { Icon(Icons.Default.Delete, "Delete") }
                }
            } else items(titles) { e ->
                ListRow(e[3], if (e[1] == "series") "Series" else "Movie", e[4], onClick = { onOpen(e[0], e[1], e[2]) })
            }
        }
    }
}

@Composable
fun SearchResults(results: List<Pair<String, MetaPreview>>, onOpen: (String, String, String) -> Unit) {
    var filter by remember { mutableStateOf("All") }
    Column {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Movies", "Series").forEach { FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) }) }
        }
        val shown = results.filter { filter == "All" || it.second.type == if (filter == "Movies") "movie" else "series" }
        LazyColumn(contentPadding = PaddingValues(bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(shown) { (base, m) ->
                val info = listOfNotNull(
                    if (m.type == "series") "Series" else "Movie",
                    m.displayYear.ifBlank { null },
                    m.imdbRating?.ifBlank { null }?.let { "★ $it" }
                ).joinToString(" • ")
                ListRow(m.name, info, m.poster, onClick = { onOpen(base, m.type, m.id) })
            }
        }
    }
}
