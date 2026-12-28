package com.premiumott.app.presentation.library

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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.premiumott.app.R
import com.premiumott.app.core.Formatters
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.WatchProgressItem
import com.premiumott.app.presentation.components.PosterCard
import com.premiumott.app.presentation.components.StatePlaceholder
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onContinueClick: (WatchProgressItem) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }

    val tabs = listOf(
        R.string.library_tab_watchlist,
        R.string.library_tab_favorites,
        R.string.library_tab_continue,
        R.string.library_tab_history
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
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
                text = stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineMedium,
                color = OttTextPrimary
            )
            if (selectedTab == 3 && uiState.watchHistory.isNotEmpty()) {
                TextButton(onClick = viewModel::clearWatchHistory) {
                    Text(stringResource(R.string.library_clear_history), color = OttPrimaryAccent)
                }
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.background,
            contentColor = OttPrimaryAccent,
            edgePadding = 16.dp
        ) {
            tabs.forEachIndexed { index, titleRes ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = stringResource(titleRes),
                            color = if (selectedTab == index) OttTextPrimary else OttTextSecondary
                        )
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (selectedTab) {
            0 -> {
                if (uiState.watchlist.isEmpty()) {
                    StatePlaceholder(
                        icon = Icons.Rounded.Bookmark,
                        title = stringResource(R.string.library_tab_watchlist),
                        subtitle = stringResource(R.string.library_empty_watchlist)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(uiState.watchlist, key = { it.id }) { item ->
                            Box {
                                PosterCard(item = item, onClick = { onMediaClick(item) }, width = 120.dp)
                                IconButton(
                                    onClick = { viewModel.removeFromWatchlist(item.id) },
                                    modifier = Modifier.align(Alignment.TopStart)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.library_remove),
                                        tint = OttTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (uiState.favorites.isEmpty()) {
                    StatePlaceholder(
                        icon = Icons.Rounded.Favorite,
                        title = stringResource(R.string.library_tab_favorites),
                        subtitle = stringResource(R.string.library_empty_favorites)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(uiState.favorites, key = { it.id }) { item ->
                            PosterCard(item = item, onClick = { onMediaClick(item) }, width = 120.dp)
                        }
                    }
                }
            }
            2 -> {
                if (uiState.continueWatching.isEmpty()) {
                    StatePlaceholder(
                        icon = Icons.Rounded.PlayCircleOutline,
                        title = stringResource(R.string.library_tab_continue),
                        subtitle = stringResource(R.string.library_empty_continue)
                    )
                } else {
                    WatchProgressList(items = uiState.continueWatching, onClick = onContinueClick)
                }
            }
            3 -> {
                if (uiState.watchHistory.isEmpty()) {
                    StatePlaceholder(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.library_tab_history),
                        subtitle = stringResource(R.string.library_empty_history)
                    )
                } else {
                    WatchProgressList(items = uiState.watchHistory, onClick = onContinueClick)
                }
            }
        }
    }
}

@Composable
private fun WatchProgressList(
    items: List<WatchProgressItem>,
    onClick: (WatchProgressItem) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { "${it.id}_${it.lastWatchedAt}" }) { item ->
            Surface(
                color = OttSurface,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClick(item) }
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = item.backdropUrl ?: item.posterUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 112.dp, height = 64.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = OttTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!item.episodeTitle.isNullOrBlank()) {
                            Text(
                                text = item.episodeTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OttTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { Formatters.progressFraction(item.positionMs, item.durationMs) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = OttPrimaryAccent,
                            trackColor = OttSurfaceSecondary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${Formatters.formatDurationMs(item.positionMs)} / ${Formatters.formatDurationMs(item.durationMs)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = OttTextSecondary
                        )
                    }
                }
            }
        }
    }
}
