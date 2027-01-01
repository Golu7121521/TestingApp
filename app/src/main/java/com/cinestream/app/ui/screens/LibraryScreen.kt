package com.cinestream.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import coil3.compose.SubcomposeAsyncImage
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.DownloadRecord
import com.cinestream.app.model.DownloadStatus
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.player.PlayerActivity
import com.cinestream.app.player.PlayerLaunchPayload
import com.cinestream.app.ui.components.BadgePill
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.components.PosterFallback
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.PrimaryGradient
import java.util.Locale

@Composable
fun LibraryScreen(
    repository: CineStreamRepository,
    onOpenDetail: (type: String, id: String) -> Unit
) {
    val context = LocalContext.current
    val downloads by repository.downloads.collectAsState()
    val watchlist by repository.watchlist.collectAsState()
    val history by repository.watchHistory.collectAsState()

    var selectedTab by remember { mutableStateOf("Downloads") }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    val vaultSizeLabel = remember(downloads) {
        StremioClient.formatBytes(repository.downloadVault.getVaultSizeBytes())
    }
    val completedCount = downloads.count { it.status == DownloadStatus.COMPLETED }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Library", style = MaterialTheme.typography.headlineLarge)
            BadgePill(
                text = vaultSizeLabel,
                bgColor = CineColors.SkyAccent.copy(alpha = 0.2f),
                textColor = CineColors.SkyAccent
            )
        }
        Spacer(Modifier.height(14.dp))

        // 3-segment capsule switcher with live counters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceDark)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            val tabs = listOf(
                "Downloads" to downloads.size,
                "My List" to watchlist.size,
                "History" to history.size
            )
            tabs.forEach { (name, count) ->
                val active = name == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) CineColors.Accent else Color.Transparent)
                        .clickable { selectedTab = name }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$name ($count)",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color.White else CineColors.TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        when (selectedTab) {
            "Downloads" -> {
                // In-App Private Vault Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineColors.SurfaceDark)
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("In-App Private Vault", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "$completedCount ready • $vaultSizeLabel used",
                            style = MaterialTheme.typography.labelMedium,
                            color = CineColors.TextMuted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(CineColors.SurfaceElevated)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                                .clickable { repository.downloadVault.pauseAll() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Pause All", style = MaterialTheme.typography.labelMedium)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(CineColors.SkyAccent.copy(alpha = 0.2f))
                                .clickable { repository.downloadVault.resumeAll() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Resume All", style = MaterialTheme.typography.labelMedium, color = CineColors.SkyAccent)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (downloads.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.Download,
                        title = "No Offline Downloads",
                        subtitle = "Downloaded movies and episodes appear here for zero-network playback."
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(downloads, key = { it.downloadId }) { rec ->
                            DownloadItemCard(
                                record = rec,
                                onPlayOffline = {
                                    PlayerActivity.launch(
                                        context,
                                        PlayerLaunchPayload(
                                            metaId = rec.metaId,
                                            type = rec.type,
                                            title = rec.title,
                                            poster = rec.poster,
                                            backdrop = rec.thumbnail,
                                            season = rec.season,
                                            episode = rec.episode,
                                            episodeTitle = rec.episodeTitle,
                                            isOffline = true,
                                            offlineRecord = rec
                                        )
                                    )
                                },
                                onPause = { repository.downloadVault.pause(rec.downloadId) },
                                onResume = { repository.downloadVault.resume(rec.downloadId) },
                                onRetry = { repository.downloadVault.retry(rec.downloadId) },
                                onDelete = { repository.downloadVault.delete(rec.downloadId) }
                            )
                        }
                    }
                }
            }

            "My List" -> {
                if (watchlist.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.BookmarkBorder,
                        title = "Your List Is Empty",
                        subtitle = "Tap + My List on any movie or series to bookmark it here."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(106.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(watchlist, key = { it.id }) { item ->
                            Box {
                                PosterCard(
                                    item = CatalogItem(
                                        id = item.id,
                                        type = item.type,
                                        name = item.name,
                                        poster = item.poster,
                                        background = item.background,
                                        imdbRating = item.imdbRating,
                                        year = item.year
                                    ),
                                    width = null,
                                    onClick = { onOpenDetail(item.type, item.id) }
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xCC07090F))
                                        .clickable { repository.removeFromWatchlist(item.id) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = CineColors.CoralAccent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            "History" -> {
                if (history.isEmpty()) {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        title = "No Watch History",
                        subtitle = "Movies and episodes you watch will automatically appear here."
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "Clear History",
                            style = MaterialTheme.typography.labelMedium,
                            color = CineColors.CoralAccent,
                            modifier = Modifier
                                .clickable { showClearHistoryDialog = true }
                                .padding(bottom = 8.dp)
                        )
                    }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(history, key = { it.contentKey }) { item ->
                            HistoryItemCard(
                                item = item,
                                onClick = { onOpenDetail(item.type, item.metaId) },
                                onRemove = { repository.removeHistoryItem(item.contentKey) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Clear Watch History?") },
            text = { Text("This will remove all watch progress and continue-watching entries.") },
            confirmButton = {
                TextButton(onClick = {
                    repository.clearWatchHistory()
                    showClearHistoryDialog = false
                }) {
                    Text("Clear", color = CineColors.CoralAccent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    record: DownloadRecord,
    onPlayOffline: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
            .clickable(enabled = record.status == DownloadStatus.COMPLETED, onClick = onPlayOffline)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(96.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CineColors.SurfaceElevated)
            ) {
                SubcomposeAsyncImage(
                    model = record.thumbnail ?: record.poster,
                    contentDescription = record.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = { PosterFallback(record.title) }
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(record.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val metaLine = buildList {
                    if (record.season != null && record.episode != null) add("S%02dE%02d".format(record.season, record.episode))
                    if (record.qualityLabel.isNotBlank()) add(record.qualityLabel)
                    if (record.providerName.isNotBlank()) add(record.providerName)
                }.joinToString(" • ")
                if (metaLine.isNotBlank()) {
                    Text(metaLine, style = MaterialTheme.typography.labelMedium, color = CineColors.TextMuted, maxLines = 1)
                }
                Spacer(Modifier.height(4.dp))
                val speedText = if (record.status == DownloadStatus.DOWNLOADING && record.speedBytesPerSec > 0L) {
                    " • ${String.format(Locale.US, "%.1f", record.speedBytesPerSec / (1024.0 * 1024.0))} MB/s"
                } else ""
                val statusLabel = when (record.status) {
                    DownloadStatus.COMPLETED -> "Offline Ready • ${StremioClient.formatBytes(record.bytesDownloaded.coerceAtLeast(record.totalBytes))}"
                    DownloadStatus.DOWNLOADING -> "Downloading ${record.progressPercent.toInt()}%$speedText"
                    DownloadStatus.QUEUED -> "Queued"
                    DownloadStatus.PAUSED -> "Paused • ${record.progressPercent.toInt()}%"
                    DownloadStatus.FAILED -> "Failed"
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (record.status) {
                        DownloadStatus.COMPLETED -> CineColors.EmeraldBadge
                        DownloadStatus.FAILED -> CineColors.CoralAccent
                        else -> CineColors.SkyAccent
                    }
                )
            }

            Row {
                when (record.status) {
                    DownloadStatus.COMPLETED -> IconButton(onClick = onPlayOffline, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play Offline", tint = CineColors.EmeraldBadge)
                    }
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> IconButton(onClick = onPause, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                    }
                    DownloadStatus.PAUSED -> IconButton(onClick = onResume, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = CineColors.SkyAccent)
                    }
                    DownloadStatus.FAILED -> IconButton(onClick = onRetry, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = CineColors.GoldBadge)
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CineColors.CoralAccent)
                }
            }
        }
        if (record.status == DownloadStatus.DOWNLOADING || record.status == DownloadStatus.PAUSED) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (record.progressPercent / 100f).coerceIn(0f, 1f) },
                color = CineColors.SkyAccent,
                trackColor = CineColors.SurfaceHighlight,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
    }
}

@Composable
private fun HistoryItemCard(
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
                .width(120.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(CineColors.SurfaceElevated)
        ) {
            SubcomposeAsyncImage(
                model = item.backdrop ?: item.poster,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = { PosterFallback(item.title) }
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomStart)
                    .background(CineColors.SurfaceHighlight)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.progressFraction.coerceIn(0.03f, 1f))
                        .height(3.dp)
                        .background(PrimaryGradient)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.season != null && item.episode != null) {
                Text(
                    text = "S%02d · E%02d ${item.episodeTitle.orEmpty()}".trim().format(item.season, item.episode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = CineColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(4.dp))
            BadgePill(
                text = item.remainingLabel,
                bgColor = if (item.completed) CineColors.EmeraldBadge.copy(alpha = 0.2f) else CineColors.SurfaceHighlight,
                textColor = if (item.completed) CineColors.EmeraldBadge else CineColors.TextPrimary
            )
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Rounded.Close, contentDescription = "Remove from History", tint = CineColors.TextMuted)
        }
    }
}
