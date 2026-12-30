package com.stremio.client.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.client.data.download.InAppDownloadItem
import com.stremio.client.data.download.VideoDownloader
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.History
import com.stremio.client.ui.viewmodel.MainViewModel
import java.io.File

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / 1_048_576.0
    return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.1f MB".format(mb)
}

private fun formatSpeed(kbps: Int): String {
    if (kbps <= 0) return ""
    return if (kbps >= 1024) "%.1f MB/s".format(kbps / 1024.0) else "$kbps KB/s"
}

@Composable
private fun LibraryRow(
    title: String,
    subtitle: String,
    poster: String?,
    progress: Float? = null,
    isIndeterminate: Boolean = false,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(64.dp, 92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.background),
            Alignment.Center
        ) {
            if (poster.isNullOrBlank()) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            } else {
                AsyncImage(poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isIndeterminate) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(CircleShape)
                )
            } else if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(CircleShape)
                )
            }
        }
        trailing()
    }
}

@Composable
fun LibraryScreen(
    viewModel: MainViewModel,
    onOpen: (String, String, String) -> Unit,
    onPlay: (String, String) -> Unit
) {
    val context = LocalContext.current
    val saved by viewModel.library.collectAsState()
    val downloads by VideoDownloader.downloadsState.collectAsState()
    var tab by rememberSaveable { mutableStateOf("Downloads") }

    LaunchedEffect(Unit) {
        VideoDownloader.init(context)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Text(
            text = "Library",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 6.dp)
        )

        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Downloads", "Recent", "Saved").forEach { label ->
                val selected = tab == label
                val countSuffix = if (label == "Downloads" && downloads.isNotEmpty()) " (${downloads.size})" else ""
                FilterChip(
                    selected = selected,
                    onClick = { tab = label },
                    label = { Text("$label$countSuffix", fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        val titles = if (tab == "Saved") saved else History.read(context, "recent")

        if (tab == "Downloads" && downloads.isEmpty()) {
            EmptyState(
                title = "No downloads yet",
                subtitle = "Downloaded movies and episodes will be saved inside the app and appear here with live progress."
            )
        } else if (tab != "Downloads" && titles.isEmpty()) {
            EmptyState(
                title = if (tab == "Saved") "Nothing saved yet" else "No recent history",
                subtitle = if (tab == "Saved") "Bookmark movies or series to build your watchlist." else "Movies and series you watch will appear here."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(top = 6.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tab == "Downloads") {
                    items(downloads, key = { it.id }) { item: InAppDownloadItem ->
                        val percent = (item.progress * 100).toInt()
                        val subtitle = when {
                            item.isCompleted -> "Ready to watch offline • ${formatBytes(item.totalBytes.coerceAtLeast(item.downloadedBytes))}"
                            item.isFailed -> "Failed${item.errorMessage?.let { ": $it" }.orEmpty()}"
                            else -> {
                                val sizePart = if (item.totalBytes > 0L) {
                                    "${formatBytes(item.downloadedBytes)} / ${formatBytes(item.totalBytes)}"
                                } else {
                                    formatBytes(item.downloadedBytes)
                                }
                                val speedPart = formatSpeed(item.speedKbps)
                                val pctPart = if (item.totalBytes > 0L) "$percent%" else "Starting..."
                                listOf(pctPart, sizePart, speedPart).filter { it.isNotBlank() }.joinToString(" • ")
                            }
                        }

                        LibraryRow(
                            title = item.title,
                            subtitle = subtitle,
                            poster = item.poster,
                            progress = if (item.isDownloading && item.totalBytes > 0L) item.progress else null,
                            isIndeterminate = item.isDownloading && item.totalBytes <= 0L,
                            onClick = {
                                if (item.isCompleted) {
                                    val file = File(item.filePath)
                                    if (file.exists()) {
                                        onPlay(Uri.fromFile(file).toString(), item.title)
                                    } else {
                                        Toast.makeText(context, "Downloaded file not found.", Toast.LENGTH_SHORT).show()
                                    }
                                } else if (item.isDownloading) {
                                    Toast.makeText(context, "Downloading ($percent%)... Please wait.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            trailing = {
                                IconButton(onClick = { VideoDownloader.cancelOrDelete(context, item.id) }) {
                                    Icon(
                                        imageVector = if (item.isDownloading) Icons.Default.Close else Icons.Default.Delete,
                                        contentDescription = if (item.isDownloading) "Cancel download" else "Delete download"
                                    )
                                }
                            }
                        )
                    }
                } else {
                    items(titles) { e ->
                        LibraryRow(
                            title = e[3],
                            subtitle = if (e[1] == "series") "Web Series" else "Movie",
                            poster = e[4],
                            onClick = { onOpen(e[0], e[1], e[2]) }
                        )
                    }
                }
            }
        }
    }
}
