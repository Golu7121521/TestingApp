package com.stremio.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.stremio.client.ui.components.CinemaTopBar
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.PosterCardSkeleton
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun CatalogScreen(
    addonBaseUrl: String,
    type: String,
    catalogId: String,
    title: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit
) {
    val state by viewModel.catalogState.collectAsState()

    LaunchedEffect(addonBaseUrl, type, catalogId) {
        viewModel.loadCatalog(addonBaseUrl, type, catalogId, title)
    }

    Scaffold(
        containerColor = MainBackground,
        topBar = { CinemaTopBar(title = title, onBack = onBack) }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MainBackground)
                .padding(padding)
        ) {
            when {
                state.isLoading -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        userScrollEnabled = false
                    ) {
                        items(12) {
                            PosterCardSkeleton()
                        }
                    }
                }

                state.errorMessage != null -> {
                    EmptyState(
                        title = "Couldn't load catalog",
                        subtitle = state.errorMessage,
                        icon = Icons.Default.ErrorOutline,
                        actionLabel = "Retry",
                        onAction = { viewModel.loadCatalog(addonBaseUrl, type, catalogId, title) }
                    )
                }

                state.items.isEmpty() -> {
                    EmptyState(
                        title = "No titles found",
                        subtitle = "This catalog doesn't have any items right now.",
                        icon = Icons.Default.LocalMovies
                    )
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(
                            items = state.items,
                            key = { it.id }
                        ) { meta ->
                            PosterCard(
                                name = meta.name,
                                poster = meta.poster,
                                year = meta.displayYear,
                                rating = meta.imdbRating
                            ) {
                                onMetaClick(addonBaseUrl, meta.type.ifBlank { type }, meta.id)
                            }
                        }
                    }
                }
            }
        }
    }
}
