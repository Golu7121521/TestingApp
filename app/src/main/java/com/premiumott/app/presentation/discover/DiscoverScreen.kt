package com.premiumott.app.presentation.discover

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumott.app.R
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.presentation.components.PosterCard
import com.premiumott.app.presentation.components.StatePlaceholder
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    initialGenre: String?,
    onMediaClick: (MediaItem) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialGenre) {
        if (!initialGenre.isNullOrBlank()) {
            viewModel.selectGenre(initialGenre)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.discover_title),
            style = MaterialTheme.typography.headlineMedium,
            color = OttTextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        // Type Filter (Movies / TV Shows)
        Row(
            modifier = Modifier.padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf("movie" to R.string.discover_movies, "series" to R.string.discover_series).forEach { (type, labelRes) ->
                FilterChip(
                    selected = uiState.selectedType == type,
                    onClick = { viewModel.selectType(type) },
                    label = { Text(stringResource(labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OttPrimaryAccent,
                        selectedLabelColor = OttTextPrimary,
                        containerColor = OttSurfaceSecondary,
                        labelColor = OttTextSecondary
                    )
                )
            }
        }

        // Catalog selector row if multiple catalogs exist for this type
        val typeCatalogs = uiState.catalogs.filter { it.type.equals(uiState.selectedType, ignoreCase = true) }
        if (typeCatalogs.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(typeCatalogs, key = { "${it.addonManifestUrl}_${it.catalogId}" }) { cat ->
                    FilterChip(
                        selected = uiState.selectedCatalog == cat,
                        onClick = { viewModel.selectCatalog(cat) },
                        label = { Text(cat.catalogName) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OttPrimaryAccent.copy(alpha = 0.25f),
                            selectedLabelColor = OttTextPrimary,
                            containerColor = OttSurfaceSecondary,
                            labelColor = OttTextSecondary
                        )
                    )
                }
            }
        }

        // Genre Chips
        val genres = viewModel.availableGenres()
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = uiState.selectedGenre == null,
                    onClick = { viewModel.selectGenre(null) },
                    label = { Text(stringResource(R.string.discover_all_genres)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OttPrimaryAccent,
                        selectedLabelColor = OttTextPrimary,
                        containerColor = OttSurfaceSecondary,
                        labelColor = OttTextSecondary
                    )
                )
            }
            items(genres, key = { it }) { genre ->
                FilterChip(
                    selected = uiState.selectedGenre.equals(genre, ignoreCase = true),
                    onClick = { viewModel.selectGenre(genre) },
                    label = { Text(genre) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OttPrimaryAccent,
                        selectedLabelColor = OttTextPrimary,
                        containerColor = OttSurfaceSecondary,
                        labelColor = OttTextSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when {
            uiState.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = OttPrimaryAccent)
                }
            }
            uiState.items.isEmpty() -> {
                StatePlaceholder(
                    icon = Icons.Rounded.Explore,
                    title = stringResource(R.string.discover_title),
                    subtitle = uiState.errorMessage ?: stringResource(R.string.discover_empty),
                    actionLabel = stringResource(R.string.action_retry),
                    onAction = { viewModel.loadCatalogs() }
                )
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.items, key = { "${it.type}_${it.id}" }) { item ->
                        PosterCard(
                            item = item,
                            onClick = { onMediaClick(item) },
                            width = 120.dp
                        )
                    }
                    if (uiState.canLoadMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.isLoadingMore) {
                                    CircularProgressIndicator(color = OttPrimaryAccent)
                                } else {
                                    Button(
                                        onClick = { viewModel.loadMore() },
                                        colors = ButtonDefaults.buttonColors(containerColor = OttSurfaceSecondary),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(stringResource(R.string.discover_load_more), color = OttTextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
