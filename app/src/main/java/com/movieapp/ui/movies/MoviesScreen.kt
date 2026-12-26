package com.movieapp.ui.movies

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movieapp.domain.model.MediaType
import com.movieapp.ui.common.ErrorStateView
import com.movieapp.ui.common.PosterCard
import com.movieapp.ui.common.PosterGridShimmer
import com.movieapp.ui.theme.CinemaRed
import com.movieapp.ui.theme.DeepDark
import com.movieapp.ui.theme.SurfaceCharcoal
import com.movieapp.ui.theme.TextGray
import com.movieapp.ui.theme.TextWhite
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoviesScreen(
    viewModel: MoviesViewModel,
    onMediaClick: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState) {
        snapshotFlow {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 6
        }
            .distinctUntilChanged()
            .collect { shouldLoadMore ->
                if (shouldLoadMore) viewModel.loadNextPage()
            }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DeepDark)
            .statusBarsPadding()
    ) {
        Text(
            text = "Movies",
            style = MaterialTheme.typography.headlineMedium,
            color = TextWhite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        // Category Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MovieCategoryTab.entries) { tab ->
                val selected = state.selectedCategory == tab && state.selectedGenreId == null
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectCategory(tab) },
                    label = { Text(text = tab.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SurfaceCharcoal,
                        labelColor = TextGray,
                        selectedContainerColor = CinemaRed,
                        selectedLabelColor = TextWhite
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) CinemaRed else Color(0xFF282D3C)
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Genre Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(viewModel.movieGenres, key = { it.id }) { genre ->
                val selected = (genre.id == -1 && state.selectedGenreId == null) ||
                    state.selectedGenreId == genre.id
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectGenre(genre.id) },
                    label = { Text(text = genre.name, style = MaterialTheme.typography.labelMedium) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SurfaceCharcoal,
                        labelColor = TextGray,
                        selectedContainerColor = Color(0xFF2A2F42),
                        selectedLabelColor = TextWhite
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) TextWhite.copy(alpha = 0.6f) else Color(0xFF232735)
                    ),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when {
                state.isLoading && state.items.isEmpty() -> {
                    PosterGridShimmer()
                }

                state.errorMessage != null && state.items.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ErrorStateView(
                            message = state.errorMessage.orEmpty(),
                            onRetry = { viewModel.refresh() }
                        )
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.items, key = { it.id }) { movie ->
                            PosterCard(
                                item = movie,
                                onClick = { onMediaClick(movie.id, MediaType.MOVIE) }
                            )
                        }

                        if (state.isLoadingMore) {
                            item(span = { GridItemSpan(3) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = CinemaRed,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(28.dp)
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
