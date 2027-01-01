package com.cinestream.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.data.repository.GenreAliases
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.DownloadStatus
import com.cinestream.app.model.StremioCatalog
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.theme.CineColors

@Composable
fun CatalogBrowseScreen(
    repository: CineStreamRepository,
    addonId: String,
    addonName: String,
    catalog: StremioCatalog,
    initialGenre: String?,
    onBack: () -> Unit,
    onOpenDetail: (type: String, id: String) -> Unit
) {
    val availableGenres = remember(catalog) { catalog.allGenres() }
    val resolvedInitial = remember(initialGenre, availableGenres) {
        if (initialGenre.isNullOrBlank()) "All"
        else GenreAliases.resolveMatchingGenre(initialGenre, availableGenres) ?: initialGenre
    }

    var selectedGenre by remember { mutableStateOf(resolvedInitial) }
    var items by remember { mutableStateOf<List<CatalogItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }

    val downloads by repository.downloads.collectAsState()
    val downloadedIds = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED }.map { it.metaId }.toSet()
    }

    LaunchedEffect(addonId, catalog.id, selectedGenre) {
        isLoading = true
        endReached = false
        val firstPage = repository.fetchCatalogPage(
            addonId = addonId,
            catalog = catalog,
            genre = selectedGenre.takeUnless { it == "All" },
            skip = 0
        )
        items = firstPage
        endReached = firstPage.isEmpty()
        isLoading = false
    }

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
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = catalog.name.ifBlank { catalog.id },
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = addonName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CineColors.TextMuted,
                    maxLines = 1
                )
            }
        }

        val chipList = remember(availableGenres, selectedGenre) {
            (listOf("All") + availableGenres + listOfNotNull(selectedGenre.takeIf { it != "All" })).distinct()
        }

        if (chipList.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chipList) { genre ->
                    val selected = genre == selectedGenre
                    FilterChip(
                        selected = selected,
                        onClick = { selectedGenre = genre },
                        label = { Text(genre) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CineColors.Accent,
                            selectedLabelColor = Color.White,
                            containerColor = CineColors.SurfaceElevated,
                            labelColor = CineColors.TextSecondary
                        )
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        when {
            isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CineColors.AccentBright)
                }
            }
            items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Rounded.Movie,
                        title = "No Titles Found",
                        subtitle = "Try selecting a different genre filter."
                    )
                }
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(106.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(items, key = { idx, item -> "${item.id}_$idx" }) { index, item ->
                        if (index >= items.size - 6 && !isLoadingMore && !endReached) {
                            LaunchedEffect(items.size, selectedGenre) {
                                isLoadingMore = true
                                val next = repository.fetchCatalogPage(
                                    addonId = addonId,
                                    catalog = catalog,
                                    genre = selectedGenre.takeUnless { it == "All" },
                                    skip = items.size
                                )
                                if (next.isEmpty()) {
                                    endReached = true
                                } else {
                                    items = (items + next).distinctBy { it.id }
                                }
                                isLoadingMore = false
                            }
                        }

                        PosterCard(
                            item = item,
                            isDownloaded = item.id in downloadedIds,
                            width = null,
                            onClick = { onOpenDetail(item.type, item.id) }
                        )
                    }

                    if (isLoadingMore) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = CineColors.AccentBright)
                            }
                        }
                    }
                }
            }
        }
    }
}
