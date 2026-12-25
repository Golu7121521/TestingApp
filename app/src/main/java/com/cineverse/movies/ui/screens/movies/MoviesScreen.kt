package com.cineverse.movies.ui.screens.movies

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cineverse.movies.data.repository.MovieCategory
import com.cineverse.movies.data.repository.MovieSortOption
import com.cineverse.movies.ui.components.EmptyStateView
import com.cineverse.movies.ui.components.ErrorStateView
import com.cineverse.movies.ui.components.GridLoadingShimmer
import com.cineverse.movies.ui.components.LoadingFooter
import com.cineverse.movies.ui.components.PosterCard
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineBorder
import com.cineverse.movies.ui.theme.CineCard
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineSurface
import com.cineverse.movies.ui.theme.CineTextPrimary
import com.cineverse.movies.ui.theme.CineTextSecondary

@Composable
fun MoviesScreen(
    viewModel: MoviesViewModel,
    bottomBarPadding: Dp,
    onMovieClick: (Int) -> Unit,
    onSearchClick: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gridState = rememberLazyGridState()
    var showSortMenu by remember { mutableStateOf(false) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val totalItems = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisible >= totalItems - 6
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadNextPage()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBlack)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Movies",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CineTextPrimary
                )
                Text(
                    text = if (state.selectedSort != MovieSortOption.DEFAULT) {
                        "Sorted by ${state.selectedSort.label}"
                    } else {
                        state.selectedCategory.label
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = CineTextSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(CineCard)
                            .border(0.75.dp, CineBorder, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sort,
                            contentDescription = "Sort movies",
                            tint = if (state.selectedSort != MovieSortOption.DEFAULT) CineCrimson else CineTextPrimary
                        )
                    }

                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false },
                        modifier = Modifier.background(CineSurface)
                    ) {
                        MovieSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option.label,
                                        color = if (state.selectedSort == option) CineCrimson else CineTextPrimary
                                    )
                                },
                                onClick = {
                                    showSortMenu = false
                                    viewModel.selectSort(option)
                                }
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CineCard)
                        .border(0.75.dp, CineBorder, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search movies",
                        tint = CineTextPrimary
                    )
                }
            }
        }

        // Category Tabs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MovieCategory.entries) { category ->
                val isSelected = state.selectedCategory == category &&
                    state.selectedGenreId == null &&
                    state.selectedSort == MovieSortOption.DEFAULT
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.selectCategory(category) },
                    label = { Text(category.label) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CineCard,
                        labelColor = CineTextSecondary,
                        selectedContainerColor = CineCrimson,
                        selectedLabelColor = CineTextPrimary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = CineBorder,
                        selectedBorderColor = CineCrimson
                    )
                )
            }
        }

        // Genre Filter Chips
        if (state.genres.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    val allSelected = state.selectedGenreId == null
                    FilterChip(
                        selected = allSelected,
                        onClick = { viewModel.selectGenre(null) },
                        label = { Text("All Genres") },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineSurface,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CineCard,
                            selectedLabelColor = CineTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = allSelected,
                            borderColor = CineBorder,
                            selectedBorderColor = CineTextPrimary
                        )
                    )
                }
                items(state.genres, key = { it.id }) { genre ->
                    val selected = state.selectedGenreId == genre.id
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectGenre(if (selected) null else genre.id) },
                        label = { Text(genre.name) },
                        shape = RoundedCornerShape(20.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineSurface,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CineCrimson.copy(alpha = 0.25f),
                            selectedLabelColor = CineTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CineBorder,
                            selectedBorderColor = CineCrimson
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        when {
            state.isLoading -> {
                GridLoadingShimmer(modifier = Modifier.fillMaxSize())
            }

            state.errorMessage != null && state.movies.isEmpty() -> {
                ErrorStateView(
                    message = state.errorMessage.orEmpty(),
                    onRetry = { viewModel.retry() },
                    modifier = Modifier.padding(bottom = bottomBarPadding)
                )
            }

            state.movies.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Rounded.Movie,
                    title = "No movies found",
                    subtitle = "Try choosing a different genre or category.",
                    modifier = Modifier.padding(bottom = bottomBarPadding)
                )
            }

            else -> {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = bottomBarPadding + 20.dp
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.movies, key = { it.id }) { movie ->
                        PosterCard(
                            item = movie.toMediaCardItem(),
                            onClick = { onMovieClick(movie.id) }
                        )
                    }

                    if (state.isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            LoadingFooter()
                        }
                    }
                }
            }
        }
    }
}
