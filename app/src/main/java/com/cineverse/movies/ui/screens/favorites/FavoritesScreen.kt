package com.cineverse.movies.ui.screens.favorites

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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.ui.components.EmptyStateView
import com.cineverse.movies.ui.components.PosterCard
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineBorder
import com.cineverse.movies.ui.theme.CineCard
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineTextPrimary
import com.cineverse.movies.ui.theme.CineTextSecondary

@Composable
fun FavoritesScreen(
    viewModel: FavoritesViewModel,
    bottomBarPadding: Dp,
    onMovieClick: (Int) -> Unit,
    onTvClick: (Int) -> Unit,
    onExploreClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val allFavorites by viewModel.favorites.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()

    val displayed = when (selectedFilter) {
        FavoritesFilter.ALL -> allFavorites
        FavoritesFilter.MOVIES -> allFavorites.filter { it.mediaType == MediaType.MOVIE.apiValue }
        FavoritesFilter.TV -> allFavorites.filter { it.mediaType == MediaType.TV.apiValue }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBlack)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Favorites",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CineTextPrimary
                )
                Text(
                    text = "${allFavorites.size} saved title${if (allFavorites.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = CineTextSecondary
                )
            }

            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CineCard)
                    .border(0.75.dp, CineBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = CineTextPrimary
                )
            }
        }

        // Filter Chips: All / Movies / TV Shows
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(FavoritesFilter.entries) { filter ->
                val selected = selectedFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectFilter(filter) },
                    label = { Text(filter.label) },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = CineCard,
                        labelColor = CineTextSecondary,
                        selectedContainerColor = CineCrimson,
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

        Spacer(modifier = Modifier.height(10.dp))

        if (displayed.isEmpty()) {
            EmptyStateView(
                icon = Icons.Rounded.FavoriteBorder,
                title = when (selectedFilter) {
                    FavoritesFilter.ALL -> "No Favorites Yet"
                    FavoritesFilter.MOVIES -> "No Favorite Movies"
                    FavoritesFilter.TV -> "No Favorite TV Shows"
                },
                subtitle = "Tap the heart button on any movie or TV series to save it here for quick access.",
                actionLabel = "Explore Now",
                onActionClick = onExploreClick,
                modifier = Modifier.padding(bottom = bottomBarPadding)
            )
        } else {
            LazyVerticalGrid(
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
                items(displayed, key = { it.compositeKey }) { entity ->
                    val card = entity.toMediaCardItem()
                    Box {
                        PosterCard(
                            item = card,
                            showTypeBadge = selectedFilter == FavoritesFilter.ALL,
                            onClick = {
                                when (card.mediaType) {
                                    MediaType.MOVIE -> onMovieClick(card.id)
                                    MediaType.TV -> onTvClick(card.id)
                                }
                            }
                        )
                        IconButton(
                            onClick = { viewModel.removeFavorite(card.mediaType, card.id) },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(0xCC0A0B0E))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Remove from favorites",
                                tint = CineCrimson,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
