package com.cinestream.app.ui.library

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.model.*
import com.cinestream.app.ui.components.*
import com.cinestream.app.ui.theme.CineColors
import androidx.compose.ui.platform.LocalContext
import androidx.media3.exoplayer.offline.Download
import com.cinestream.app.AppContainer
import com.cinestream.app.data.download.DownloadEntry
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.ui.player.PlayerActivity
import com.cinestream.app.ui.player.PlayerLaunchPayload
import com.cinestream.app.ui.player.PlayerLaunchStore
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
    var tab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<DownloadEntry?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun play(entry: DownloadEntry) {
        val m = entry.meta
        val position = history.firstOrNull { it.key == m.key && !it.isCompleted }?.positionMs ?: 0L
        val id = PlayerLaunchStore.put(
            PlayerLaunchPayload(
                detail = MetaDetail(id = m.metaId, type = m.type, name = m.name, poster = m.poster,
                    background = m.background, year = m.year),
                streams = listOf(m.stream), season = m.season, episode = m.episode,
                episodeTitle = m.episodeTitle, startPositionMs = position, offline = entry.request
            )
        )
        PlayerActivity.launch(context, id)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenTitle("Library")
        TabRow(tab, containerColor = CineColors.ObsidianBg) {
            listOf("Downloads", "My List", "History").forEachIndexed { i, label ->
                Tab(tab == i, { tab = i }, text = { Text(label, maxLines = 1) })
            }
        }
        Spacer(Modifier.height(8.dp))
        when (tab) {
            0 -> if (downloads.isEmpty()) {
                EmptyState(Icons.Rounded.Download, "No downloads yet", "Open a title, tap Download and pick a source.")
            } else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(downloads, key = { it.request.id }) { d ->
                    DownloadRow(d, onPlay = { play(d) }, onDelete = { toDelete = d })
                }
            }
            1 -> if (watchlist.isEmpty()) {
                EmptyState(Icons.Rounded.BookmarkBorder, "Your list is empty", "Save titles with the My List button.")
            } else LazyVerticalGrid(
                GridCells.Adaptive(104.dp), contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(watchlist, key = { "${it.type}:${it.id}" }) { item ->
                    Box(Modifier.clickable { onOpenDetail(item.type, item.id) }) {
                        Art(item.poster, Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                        IconButton(
                            { scope.launch { container.storage.removeFromWatchlist(item.id, item.type) } },
                            Modifier.align(Alignment.TopEnd)
                        ) { Icon(Icons.Rounded.Cancel, "Remove", tint = Color.White) }
                    }
                }
            }
            else -> if (history.isEmpty()) {
                EmptyState(Icons.Rounded.History, "Nothing watched yet", "Titles you play show up here.")
            } else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { TextButton({ scope.launch { container.storage.clearWatchHistory() } }) { Text("Clear history") } }
                items(history, key = { it.key }) { h ->
                    Row(Modifier.fillMaxWidth().clickable { onResumeHistory(h) }, verticalAlignment = Alignment.CenterVertically) {
                        Art(h.background ?: h.poster, Modifier.width(120.dp).aspectRatio(16f / 9f))
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(h.name, fontWeight = FontWeight.Bold, maxLines = 1, color = CineColors.TextPrimary)
                            h.season?.let { Text("S$it E${h.episode}", fontSize = 12.sp, color = CineColors.TextSecondary) }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(progress = { if (h.isCompleted) 1f else h.progressFraction }, modifier = Modifier.fillMaxWidth())
                        }
                        IconButton({ scope.launch { container.storage.removeWatchHistory(h.key) } }) {
                            Icon(Icons.Rounded.Close, "Remove", tint = CineColors.TextMuted)
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { d ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete download?") },
            text = { Text("${d.meta.name} will be removed from this device.") },
            confirmButton = { TextButton({ Downloads.delete(d.request.id); toDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton({ toDelete = null }) { Text("Keep") } }
        )
    }
}

@Composable
private fun DownloadRow(d: DownloadEntry, onPlay: () -> Unit, onDelete: () -> Unit) {
    val m = d.meta
    val done = d.state == Download.STATE_COMPLETED
    val failed = d.state == Download.STATE_FAILED
    val size = "%.0f MB".format(d.bytes / 1048576.0)
    val status = when {
        done -> "Downloaded, $size"
        failed -> "Failed. Tap retry, or delete and pick another source."
        d.paused -> "Paused at ${d.percent.toInt()}%, $size"
        d.state == Download.STATE_DOWNLOADING -> "Downloading ${d.percent.toInt()}%, $size"
        else -> "Waiting for network or queue"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CineColors.SurfaceDark)
            .clickable(enabled = done, onClick = onPlay).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Art(m.poster, Modifier.width(60.dp).height(88.dp), 10)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(m.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = CineColors.TextPrimary)
            Text(
                listOfNotNull(m.season?.let { "S$it E${m.episode}" }, m.quality).joinToString(", "),
                fontSize = 12.sp, color = CineColors.TextSecondary
            )
            Text(status, fontSize = 11.sp, color = if (failed) CineColors.CoralAccent else CineColors.TextMuted)
            if (!done) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(progress = { d.percent / 100f }, modifier = Modifier.fillMaxWidth())
            }
        }
        val id = d.request.id
        when {
            done -> IconButton(onPlay) { Icon(Icons.Rounded.PlayCircle, "Play", tint = CineColors.Accent) }
            failed -> IconButton({ Downloads.retry(d.request) }) { Icon(Icons.Rounded.Refresh, "Retry") }
            d.paused -> IconButton({ Downloads.resume(id) }) { Icon(Icons.Rounded.PlayArrow, "Resume") }
            else -> IconButton({ Downloads.pause(id) }) { Icon(Icons.Rounded.Pause, "Pause") }
        }
        IconButton(onDelete) { Icon(Icons.Rounded.DeleteOutline, "Delete", tint = CineColors.TextMuted) }
    }
}
