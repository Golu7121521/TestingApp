package com.cinestream.app.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.AppContainer
import com.cinestream.app.data.download.DownloadEntry
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.MetadataBadge
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.player.PlayerActivity
import com.cinestream.app.ui.player.PlayerLaunchPayload
import com.cinestream.app.ui.player.PlayerLaunchStore
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    container: AppContainer,
    onOpenDetail: (type: String, id: String) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit
) {
    val watchlist by container.storage.watchlist.collectAsStateWithLifecycle()
    val history by container.storage.watchHistory.collectAsStateWithLifecycle()
    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val storageBytes by Downloads.storageBytes.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<DownloadEntry?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val completedMetaIds = remember(downloads) {
        downloads.filter { it.isCompleted }.map { it.meta.metaId }.toSet()
    }
    val activeCount = remember(downloads) { downloads.count { it.isActive } }
    val pausedCount = remember(downloads) { downloads.count { it.isPaused && !it.isCompleted && !it.isFailed } }

    fun playOffline(entry: DownloadEntry) {
        val m = entry.meta
        val position = history.firstOrNull { it.key == m.key && !it.isCompleted }?.positionMs ?: 0L
        val id = PlayerLaunchStore.put(
            PlayerLaunchPayload(
                detail = MetaDetail(
                    id = m.metaId,
                    type = m.type,
                    name = m.name,
                    poster = m.poster,
                    background = m.background,
                    year = m.year
                ),
                streams = listOf(m.stream),
                season = m.season,
                episode = m.episode,
                episodeTitle = m.episodeTitle,
                startPositionMs = position,
                offline = entry.request
            )
        )
        PlayerActivity.launch(context, id)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
    ) {
        // Editorial Header with In-App Storage summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.displaySmall,
                    color = CineColors.TextPrimary
                )
                Text(
                    text = "Offline downloads, watchlist & history",
                    color = CineColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            MetadataBadge(
                text = formatBytes(storageBytes),
                color = CineColors.SkyAccent,
                containerColor = CineColors.SurfaceDark,
                icon = Icons.Rounded.FolderZip,
                iconTint = CineColors.SkyAccent
            )
        }

        // Sleek Segmented Capsule Tab Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceDark)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val tabItems = listOf(
                Triple("Downloads", downloads.size, activeCount > 0),
                Triple("My List", watchlist.size, false),
                Triple("History", history.size, false)
            )
            tabItems.forEachIndexed { idx, (label, count, pulse) ->
                val selected = selectedTab == idx
                val bg by animateColorAsState(
                    targetValue = if (selected) CineColors.Accent else Color.Transparent,
                    label = "libTabBg"
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bg)
                        .clickable { selectedTab = idx }
                        .padding(vertical = 9.dp, horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        color = if (selected) Color.White else CineColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                    if (count > 0) {
                        Spacer(Modifier.width(5.dp))
                        Surface(
                            color = when {
                                selected -> Color.White.copy(alpha = 0.22f)
                                pulse -> CineColors.SkyAccent.copy(alpha = 0.25f)
                                else -> CineColors.SurfaceHighlight
                            },
                            shape = CircleShape
                        ) {
                            Text(
                                text = count.toString(),
                                color = if (selected) Color.White else if (pulse) CineColors.SkyAccent else CineColors.TextSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            0 -> {
                if (downloads.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.DownloadForOffline,
                        title = "No In-App Downloads",
                        hint = "Open any movie or episode, tap Download, and pick a source. Files are saved privately inside CineStream."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // In-App Download Status & Batch Controls Bar
                        item(key = "dl_controls_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CineColors.SurfaceDark)
                                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = CineColors.EmeraldBadge,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "In-App Private Vault",
                                        color = CineColors.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${downloads.count { it.isCompleted }} ready • ${formatBytes(storageBytes)} used",
                                        color = CineColors.TextMuted,
                                        fontSize = 11.sp
                                    )
                                }
                                if (activeCount > 0) {
                                    BatchActionChip(
                                        icon = Icons.Rounded.Pause,
                                        label = "Pause All",
                                        color = CineColors.GoldBadge,
                                        onClick = Downloads::pauseAll
                                    )
                                }
                                if (pausedCount > 0) {
                                    if (activeCount > 0) Spacer(Modifier.width(6.dp))
                                    BatchActionChip(
                                        icon = Icons.Rounded.PlayArrow,
                                        label = "Resume All",
                                        color = CineColors.SkyAccent,
                                        onClick = Downloads::resumeAll
                                    )
                                }
                            }
                        }

                        items(downloads, key = { it.request.id }) { entry ->
                            DownloadCard(
                                entry = entry,
                                onOpenDetail = { onOpenDetail(entry.meta.type, entry.meta.metaId) },
                                onPlay = { playOffline(entry) },
                                onDelete = { toDelete = entry }
                            )
                        }
                    }
                }
            }

            1 -> {
                if (watchlist.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.BookmarkBorder,
                        title = "Your Watchlist Is Empty",
                        hint = "Tap + My List on any movie or series to bookmark it here."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(106.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(watchlist, key = { "${it.type}:${it.id}" }) { item ->
                            val summary = MetaSummary(
                                id = item.id,
                                type = item.type,
                                name = item.name,
                                poster = item.poster,
                                background = item.background,
                                year = item.year,
                                imdbRating = item.imdbRating,
                                moviedbId = item.moviedbId
                            )
                            Box {
                                PosterCard(
                                    item = summary,
                                    onClick = { onOpenDetail(item.type, item.id) },
                                    modifier = Modifier.fillMaxWidth(),
                                    showTypeBadge = true,
                                    isDownloaded = item.id in completedMetaIds
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 6.dp, bottom = 28.dp)
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .border(1.dp, CineColors.GlassBorder, CircleShape)
                                        .clickable {
                                            scope.launch { container.storage.removeFromWatchlist(item.id, item.type) }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.BookmarkRemove,
                                        contentDescription = "Remove from list",
                                        tint = CineColors.CoralAccent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (history.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        title = "No Watch History Yet",
                        hint = "Movies and episodes you start watching appear here for quick resume."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item(key = "history_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${history.size} watched titles",
                                    color = CineColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(onClick = { confirmClearHistory = true }) {
                                    Text("Clear History", color = CineColors.CoralAccent, fontSize = 12.sp)
                                }
                            }
                        }
                        items(history, key = { it.key }) { item ->
                            HistoryCard(
                                item = item,
                                onClick = { onResumeHistory(item) },
                                onRemove = {
                                    scope.launch { container.storage.removeWatchHistory(item.key) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Delete Offline Download?", color = CineColors.TextPrimary) },
            text = {
                Text(
                    "\"${entry.meta.name}\" will be removed from CineStream's internal storage.",
                    color = CineColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        Downloads.delete(entry.request.id)
                        toDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) {
                    Text("Keep", color = CineColors.TextSecondary)
                }
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Clear Watch History?", color = CineColors.TextPrimary) },
            text = { Text("This removes your resume timestamps across all titles.", color = CineColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch { container.storage.clearWatchHistory() }
                        confirmClearHistory = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancel", color = CineColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun BatchActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DownloadCard(
    entry: DownloadEntry,
    onOpenDetail: () -> Unit,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    val m = entry.meta
    val done = entry.isCompleted
    val failed = entry.isFailed
    val paused = entry.isPaused && !done && !failed
    val downloading = entry.isDownloading

    val downloadedText = formatBytes(entry.bytes)
    val totalText = if (entry.contentLength > 0L) " / ${formatBytes(entry.contentLength)}" else ""
    val speedText = if (downloading && entry.speedBytesPerSec > 0L) " • ${formatBytes(entry.speedBytesPerSec)}/s" else ""
    val pctLabel = if (entry.percent >= 0f) "${entry.percent.toInt()}%" else ""

    val statusText = when {
        done -> "Offline Ready • $downloadedText"
        failed -> "Download failed • Tap retry"
        paused -> "Paused${if (pctLabel.isNotBlank()) " at $pctLabel" else ""} • $downloadedText saved"
        downloading -> listOfNotNull(
            pctLabel.takeIf { it.isNotBlank() },
            "$downloadedText$totalText"
        ).joinToString(" • ") + speedText
        else -> "Queued • Starting..."
    }

    val statusColor = when {
        done -> CineColors.EmeraldBadge
        failed -> CineColors.CoralAccent
        paused -> CineColors.GoldBadge
        else -> CineColors.SkyAccent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CineColors.SurfaceDark)
            .border(
                width = 1.dp,
                color = if (done) CineColors.EmeraldBadge.copy(alpha = 0.25f) else CineColors.GlassBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { if (done) onPlay() else onOpenDetail() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(66.dp)
                .height(98.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CineColors.SurfaceElevated)
        ) {
            AsyncImage(
                model = m.poster ?: m.background,
                contentDescription = m.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (done) 0.22f else 0.45f)),
                contentAlignment = Alignment.Center
            ) {
                if (done) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp))
                } else if (paused) {
                    Icon(Icons.Rounded.Pause, null, tint = CineColors.GoldBadge, modifier = Modifier.size(24.dp))
                } else if (failed) {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = CineColors.CoralAccent, modifier = Modifier.size(24.dp))
                }
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = m.name,
                color = CineColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = listOfNotNull(
                m.season?.let { s ->
                    "S${s.toString().padStart(2, '0')} E${(m.episode ?: 1).toString().padStart(2, '0')}"
                },
                m.episodeTitle?.takeIf { it.isNotBlank() },
                m.quality.takeIf { it.isNotBlank() },
                m.provider.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = CineColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = statusText,
                color = statusColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (!done) {
                Spacer(Modifier.height(6.dp))
                if (entry.percent >= 0f || entry.contentLength > 0L || paused || failed) {
                    LinearProgressIndicator(
                        progress = { entry.progressFraction },
                        color = statusColor,
                        trackColor = CineColors.SurfaceHighlight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                } else {
                    LinearProgressIndicator(
                        color = statusColor,
                        trackColor = CineColors.SurfaceHighlight,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val id = entry.request.id
            when {
                done -> {
                    FilledIconButton(
                        onClick = onPlay,
                        modifier = Modifier.size(38.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = CineColors.Accent)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, "Play Offline", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                failed -> {
                    FilledIconButton(
                        onClick = { Downloads.retry(entry.request) },
                        modifier = Modifier.size(38.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = CineColors.SurfaceHighlight)
                    ) {
                        Icon(Icons.Rounded.Refresh, "Retry", tint = CineColors.SkyAccent, modifier = Modifier.size(20.dp))
                    }
                }
                paused -> {
                    FilledIconButton(
                        onClick = { Downloads.resume(id) },
                        modifier = Modifier.size(38.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = CineColors.SkyAccent)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, "Resume", tint = Color.Black, modifier = Modifier.size(22.dp))
                    }
                }
                else -> {
                    FilledIconButton(
                        onClick = { Downloads.pause(id) },
                        modifier = Modifier.size(38.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = CineColors.SurfaceHighlight)
                    ) {
                        Icon(Icons.Rounded.Pause, "Stop / Pause", tint = CineColors.GoldBadge, modifier = Modifier.size(20.dp))
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete",
                    tint = CineColors.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun HistoryCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(CineColors.SurfaceElevated)
        ) {
            AsyncImage(
                model = item.background ?: item.poster,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
            )
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(28.dp)
            )
            LinearProgressIndicator(
                progress = { if (item.isCompleted) 1f else item.progressFraction },
                color = if (item.isCompleted) CineColors.EmeraldBadge else CineColors.AccentBright,
                trackColor = Color.White.copy(alpha = 0.25f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp)
        ) {
            Text(
                text = item.name,
                color = CineColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val epInfo = listOfNotNull(
                item.season?.let { "S$it E${item.episode}" },
                item.episodeTitle?.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (epInfo.isNotBlank()) {
                Text(
                    text = epInfo,
                    color = CineColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (item.isCompleted) "Completed" else item.remainingLabel.ifBlank { "In progress" },
                color = if (item.isCompleted) CineColors.EmeraldBadge else CineColors.SkyAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Remove",
                tint = CineColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / 1_048_576.0
    return if (mb >= 1024.0) "%.2f GB".format(mb / 1024.0) else "%.0f MB".format(mb)
}
