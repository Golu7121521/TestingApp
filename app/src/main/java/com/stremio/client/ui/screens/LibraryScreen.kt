package com.stremio.client.ui.screens

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.VideoFile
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.data.torrent.TorrentStreamEngine
import com.stremio.client.ui.components.ContinueWatchingCard
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.MediaBadge
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.theme.OttColors
import com.stremio.client.ui.viewmodel.MainViewModel
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private data class DownloadItem(
    val name: String,
    val statusLabel: String,
    val sizeInfo: String,
    val isComplete: Boolean,
    val isFailed: Boolean,
    val isPaused: Boolean,
    val progress: Float?,
    val uri: String?,
    val delete: () -> Unit
)

private fun downloads(c: Context): List<DownloadItem> {
    val dm = c.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    val list = mutableListOf<DownloadItem>()
    dm.query(DownloadManager.Query())?.use { q ->
        fun num(col: String) = q.getLong(q.getColumnIndexOrThrow(col))
        while (q.moveToNext()) {
            val id = num(DownloadManager.COLUMN_ID)
            val done = num(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val total = num(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val status = num(DownloadManager.COLUMN_STATUS).toInt()
            val complete = status == DownloadManager.STATUS_SUCCESSFUL
            val failed = status == DownloadManager.STATUS_FAILED
            val paused = status == DownloadManager.STATUS_PAUSED
            val label = when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> "Ready to watch"
                DownloadManager.STATUS_FAILED -> "Failed"
                DownloadManager.STATUS_PAUSED -> "Waiting for network"
                else -> "Downloading"
            }
            val mb = if (total > 0) "${done / 1_048_576} / ${total / 1_048_576} MB" else "${done / 1_048_576} MB"
            list += DownloadItem(
                name = q.getString(q.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)).orEmpty(),
                statusLabel = label,
                sizeInfo = mb,
                isComplete = complete,
                isFailed = failed,
                isPaused = paused,
                progress = if (complete) null else if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f,
                uri = if (complete) dm.getUriForDownloadedFile(id)?.toString() else null,
                delete = { dm.remove(id) }
            )
        }
    }
    // Torrent downloads live in the app's own folder
    val finished = c.getSharedPreferences("torrent_done", 0)
    c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.walk()
        ?.filter { it.isFile && it.extension.lowercase() in setOf("mp4", "mkv", "avi", "webm", "mov", "m4v", "ts") }
        ?.forEach { file: File ->
            val p = TorrentStreamEngine.downloads[file.name]
            val complete = finished.getBoolean(file.name, false)
            val sizeMb = "${file.length() / 1_048_576} MB"
            val label = when {
                complete -> "Ready to watch"
                p != null -> "Downloading ${(p * 100).toInt()}%"
                else -> "Paused • Download again to resume"
            }
            list += DownloadItem(
                name = file.name,
                statusLabel = label,
                sizeInfo = sizeMb,
                isComplete = complete,
                isFailed = false,
                isPaused = !complete && p == null,
                progress = if (complete) null else (p ?: 0f).coerceIn(0f, 1f),
                uri = if (complete) file.toURI().toString() else null,
                delete = { file.delete() }
            )
        }
    return list
}

@Composable
fun LibraryScreen(
    viewModel: MainViewModel,
    onOpen: (String, String, String) -> Unit,
    onPlay: (String, String) -> Unit
) {
    val context = LocalContext.current
    val saved by viewModel.library.collectAsState()
    var tab by rememberSaveable { mutableStateOf("Downloads") }
    var files by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        while (true) {
            files = withContext(Dispatchers.IO) { runCatching { downloads(context) }.getOrDefault(emptyList()) }
            delay(1000)
        }
    }

    val recent = remember(tab) { History.read(context, "recent") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OttColors.BackgroundPrimary)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "My Library",
                style = MaterialTheme.typography.headlineMedium,
                color = OttColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Your offline downloads, watch history, and saved watchlist",
                style = MaterialTheme.typography.bodySmall,
                color = OttColors.TextSecondary
            )
            Spacer(Modifier.height(16.dp))

            // Modern segmented tab control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(OttColors.BackgroundSecondary)
                    .border(1.dp, OttColors.Divider, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    "Downloads" to files.size,
                    "Recent" to recent.size,
                    "Saved" to saved.size
                )
                tabs.forEach { (label, count) ->
                    val selected = tab == label
                    val bg by animateColorAsState(
                        targetValue = if (selected) OttColors.AccentPrimary else Color.Transparent,
                        animationSpec = tween(200),
                        label = "libTabBg"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (selected) Color.White else OttColors.TextSecondary,
                        animationSpec = tween(200),
                        label = "libTabText"
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg)
                            .clickable { tab = label }
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (count > 0) "$label ($count)" else label,
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        when (tab) {
            "Downloads" -> {
                if (files.isEmpty()) {
                    EmptyState(
                        title = "No downloads yet",
                        subtitle = "Movies and episodes you download for offline viewing will appear here.",
                        icon = Icons.Rounded.DownloadDone
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(files) { item ->
                            DownloadCard(
                                item = item,
                                onPlay = { item.uri?.let { onPlay(it, item.name) } },
                                onDelete = item.delete
                            )
                        }
                    }
                }
            }

            "Recent" -> {
                if (recent.isEmpty()) {
                    EmptyState(
                        title = "No watch history yet",
                        subtitle = "Titles you start watching will appear here so you can pick up quickly.",
                        icon = Icons.Rounded.History
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(recent, key = { "${it[0]}|${it[2]}" }) { entry ->
                            ContinueWatchingCard(
                                title = entry[3],
                                poster = entry[4],
                                mediaType = entry[1],
                                onClick = { onOpen(entry[0], entry[1], entry[2]) }
                            )
                        }
                    }
                }
            }

            else -> {
                if (saved.isEmpty()) {
                    EmptyState(
                        title = "Your watchlist is empty",
                        subtitle = "Bookmark movies and series from their details page to save them here.",
                        icon = Icons.Rounded.BookmarkBorder
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(saved, key = { "${it[0]}|${it[2]}" }) { entry ->
                            Box {
                                PosterCard(
                                    name = entry[3],
                                    poster = entry[4],
                                    year = if (entry[1] == "series") "Series" else "Movie",
                                    rating = null,
                                    onClick = { onOpen(entry[0], entry[1], entry[2]) }
                                )
                                IconButton(
                                    onClick = { viewModel.toggleLibrary(entry) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC090A0F))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = "Remove from watchlist",
                                        tint = OttColors.AccentSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadCard(
    item: DownloadItem,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when {
        item.isComplete -> OttColors.Success
        item.isFailed -> OttColors.Error
        item.isPaused -> OttColors.Warning
        else -> OttColors.AccentSecondary
    }
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OttColors.CardSurface)
            .border(1.dp, OttColors.Divider, shape)
            .clickable(enabled = item.uri != null, onClick = onPlay)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (item.isComplete) OttColors.AccentContainer else OttColors.BackgroundSecondary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    item.isComplete -> Icons.Rounded.PlayArrow
                    item.progress != null -> Icons.Rounded.Downloading
                    else -> Icons.Rounded.VideoFile
                },
                contentDescription = null,
                tint = if (item.isComplete) OttColors.AccentSecondary else OttColors.TextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = OttColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MediaBadge(
                    text = item.statusLabel,
                    containerColor = statusColor.copy(alpha = 0.16f),
                    contentColor = statusColor
                )
                if (item.sizeInfo.isNotBlank()) {
                    Text(
                        text = item.sizeInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = OttColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
            if (item.progress != null) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { item.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                    color = OttColors.AccentPrimary,
                    trackColor = OttColors.Divider,
                    strokeCap = StrokeCap.Round
                )
            }
        }

        Spacer(Modifier.width(4.dp))

        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = "Delete download",
                tint = OttColors.TextSecondary
            )
        }
    }
}

@Composable
fun SearchResults(
    results: List<Pair<String, MetaPreview>>,
    onOpen: (String, String, String) -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    val shown = results.filter {
        filter == "All" || it.second.type == if (filter == "Movies") "movie" else "series"
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Movies", "Series").forEach { option ->
                val selected = filter == option
                val bg by animateColorAsState(
                    targetValue = if (selected) OttColors.AccentPrimary else OttColors.CardSurface,
                    animationSpec = tween(180),
                    label = "searchChipBg"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) Color.White else OttColors.TextSecondary,
                    animationSpec = tween(180),
                    label = "searchChipFg"
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .border(
                            width = 1.dp,
                            color = if (selected) OttColors.AccentPrimary else OttColors.Divider,
                            shape = CircleShape
                        )
                        .clickable { filter = option }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = option,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${shown.size} results",
                style = MaterialTheme.typography.bodySmall,
                color = OttColors.TextSecondary
            )
        }

        Spacer(Modifier.height(10.dp))

        if (shown.isEmpty()) {
            EmptyState(
                title = "No $filter matched",
                subtitle = "Switch the filter above to see other matching titles."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 110.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(shown, key = { "${it.first}|${it.second.type}|${it.second.id}" }) { (base, meta) ->
                    PosterCard(
                        name = meta.name,
                        poster = meta.poster,
                        year = meta.displayYear,
                        rating = meta.imdbRating,
                        badge = if (meta.type.equals("series", ignoreCase = true)) "SERIES" else "MOVIE",
                        onClick = { onOpen(base, meta.type, meta.id) }
                    )
                }
            }
        }
    }
}
