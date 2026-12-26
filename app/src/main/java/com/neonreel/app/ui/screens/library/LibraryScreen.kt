package com.neonreel.app.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neonreel.app.domain.model.LibrarySection
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.SearchFilter
import com.neonreel.app.ui.components.EmptyStateView
import com.neonreel.app.ui.components.PosterCard

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onExploreClick: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)) {
                Text(
                    text = "My Library",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Saved locally on this device for offline access",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            TabRow(
                selectedTabIndex = state.section.ordinal,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                LibrarySection.entries.forEach { section ->
                    val count = if (section == LibrarySection.WATCHLIST) {
                        state.watchlistCount
                    } else {
                        state.favoritesCount
                    }
                    Tab(
                        selected = state.section == section,
                        onClick = { viewModel.selectSection(section) },
                        text = { Text("${section.label} ($count)") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SearchFilter.entries) { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { viewModel.selectFilter(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            if (state.items.isEmpty()) {
                val isWatchlist = state.section == LibrarySection.WATCHLIST
                EmptyStateView(
                    icon = if (isWatchlist) Icons.Rounded.BookmarkBorder else Icons.Rounded.FavoriteBorder,
                    title = if (isWatchlist) "Your Watchlist Is Empty" else "No Favorites Yet",
                    subtitle = if (isWatchlist) {
                        "Save movies and web series you want to watch next from any title's Details page."
                    } else {
                        "Mark your favorite movies and web series to keep them close at hand."
                    },
                    actionLabel = "Explore NeonReel",
                    onActionClick = onExploreClick
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        items = state.items,
                        key = { "${it.mediaType.routeValue}_${it.id}" }
                    ) { item ->
                        PosterCard(
                            item = item,
                            width = null,
                            showTypeBadge = true,
                            onClick = { onMediaClick(item) }
                        )
                    }
                }
            }
        }
    }
}
