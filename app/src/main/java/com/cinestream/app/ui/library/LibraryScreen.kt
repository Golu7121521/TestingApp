package com.cinestream.app.ui.library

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.AppContainer
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.launch

private enum class LibraryTab(val label: String) {
    WATCHLIST("Watchlist"),
    CONTINUE("Continue Watching"),
    WATCHED("Watched")
}

@Composable
fun LibraryScreen(
    container: AppContainer,
    onOpenDetail: (type: String, id: String) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit
) {
    val watchlist by container.storage.watchlist.collectAsStateWithLifecycle()
    val history by container.storage.watchHistory.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableStateOf(LibraryTab.WATCHLIST) }
    val scope = rememberCoroutineScope()

    val inProgress = remember(history) { history.filter { !it.isCompleted } }
    val completed = remember(history) { history.filter { it.isCompleted } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.headlineMedium,
                color = CineColors.TextPrimary
            )
            if (selectedTab != LibraryTab.WATCHLIST && history.isNotEmpty()) {
                TextButton(onClick = { scope.launch { container.storage.clearWatchHistory() } }) {
                    Text("Clear History", color = CineColors.CoralAccent)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LibraryTab.entries.forEach { tab ->
                val count = when (tab) {
                    LibraryTab.WATCHLIST -> watchlist.size
                    LibraryTab.CONTINUE -> inProgress.size
                    LibraryTab.WATCHED -> completed.size
                }
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text("${tab.label} ($count)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CineColors.CrimsonPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineColors.SurfaceDark,
                        labelColor = CineColors.TextSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when (selectedTab) {
            LibraryTab.WATCHLIST -> {
                if (watchlist.isEmpty()) {
                    LibraryEmptyState(
                        title = "Your Watchlist is Empty",
                        subtitle = "Save movies and shows from Home or Search to access them quickly here."
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 108.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(watchlist, key = { "${it.type}:${it.id}" }) { item ->
                            Box {
                                PosterCard(
                                    item = MetaSummary(
                                        id = item.id,
                                        type = item.type,
                                        name = item.name,
                                        poster = item.poster,
                                        background = item.background,
                                        year = item.year,
                                        imdbRating = item.imdbRating,
                                        moviedbId = item.moviedbId
                                    ),
                                    showTypeBadge = true,
                                    onClick = { onOpenDetail(item.type, item.id) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            LibraryTab.CONTINUE, LibraryTab.WATCHED -> {
                val list = if (selectedTab == LibraryTab.CONTINUE) inProgress else completed
                if (list.isEmpty()) {
                    LibraryEmptyState(
                        title = if (selectedTab == LibraryTab.CONTINUE) "Nothing in Progress" else "No Watched Titles Yet",
                        subtitle = "Titles you start watching will appear here with automatic playback resume."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(list, key = { it.key }) { item ->
                            HistoryRowCard(
                                item = item,
                                onPlay = { onResumeHistory(item) },
                                onOpenDetail = { onOpenDetail(item.type, item.metaId) },
                                onDelete = { scope.launch { container.storage.removeWatchHistory(item.key) } }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRowCard(
    item: WatchHistoryItem,
    onPlay: () -> Unit,
    onOpenDetail: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.DividerSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpenDetail)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(124.dp)
                .height(74.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CineColors.SurfaceElevated)
                .clickable(onClick = onPlay)
        ) {
            AsyncImage(
                model = item.background ?: item.poster,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color.Black.copy(alpha = 0.65f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(20.dp)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                color = CineColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.season != null && item.episode != null) {
                Text(
                    text = "S${item.season.toString().padStart(2, '0')}E${item.episode.toString().padStart(2, '0')}" +
                        (item.episodeTitle?.let { " • $it" } ?: ""),
                    color = CineColors.SkyAccent,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.remainingLabel.isNotBlank() && !item.isCompleted) {
                Text(
                    text = item.remainingLabel,
                    color = CineColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (item.isCompleted) 1f else item.progressFraction },
                color = if (item.isCompleted) CineColors.EmeraldBadge else CineColors.CrimsonPrimary,
                trackColor = CineColors.SurfaceHighlight,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }

        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "Remove",
                tint = CineColors.TextMuted
            )
        }
    }
}

@Composable
private fun LibraryEmptyState(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.BookmarkBorder,
                contentDescription = null,
                tint = CineColors.TextMuted,
                modifier = Modifier.size(52.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = CineColors.TextPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                color = CineColors.TextSecondary,
                fontSize = 13.sp
            )
        }
    }
}
