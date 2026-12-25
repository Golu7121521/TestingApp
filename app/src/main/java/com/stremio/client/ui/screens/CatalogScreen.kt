package com.stremio.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocalMovies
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
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.theme.OttColors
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
        containerColor = OttColors.BackgroundPrimary,
        topBar = {
            CinemaTopBar(
                title = title,
                onBack = onBack,
                subtitle = if (!state.isLoading && state.items.isNotEmpty()) "${state.items.size} titles" else null
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OttColors.BackgroundPrimary)
                .padding(padding)
        ) {
            when {
                state.isLoading -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        contentPadding = PaddingValues(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        userScrollEnabled = false
                    ) {
                        items(List(12) { it }) {
                            Column {
                                ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                                Spacer(Modifier.height(8.dp))
                                ShimmerBox(Modifier.fillMaxWidth(0.75f).height(12.dp))
                            }
                        }
                    }
                }

                state.errorMessage != null -> {
                    EmptyState(
                        title = "Couldn't load catalog",
                        subtitle = state.errorMessage ?: "Please check your connection and try again.",
                        icon = Icons.Rounded.ErrorOutline,
                        actionLabel = "Retry",
                        onAction = { viewModel.loadCatalog(addonBaseUrl, type, catalogId, title) }
                    )
                }

                state.items.isEmpty() -> {
                    EmptyState(
                        title = "Catalog is empty",
                        subtitle = "No titles were returned for this category.",
                        icon = Icons.Rounded.LocalMovies
                    )
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 110.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        items(state.items, key = { "${it.type}|${it.id}" }) { meta ->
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
