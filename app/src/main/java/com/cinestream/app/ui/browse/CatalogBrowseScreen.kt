package com.cinestream.app.ui.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cinestream.app.AppContainer
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.launch

@Composable
fun CatalogBrowseScreen(
    container: AppContainer,
    addonManifestUrl: String,
    type: String,
    catalogId: String,
    title: String,
    initialGenre: String?,
    onBack: () -> Unit,
    onOpenDetail: (type: String, id: String, addonUrl: String) -> Unit
) {
    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val downloadedMetaIds = remember(downloads) {
        downloads.filter { it.isCompleted }.map { it.meta.metaId }.toSet()
    }

    val addon = remember(addonManifestUrl) {
        container.storage.catalogAddons.value.firstOrNull { it.manifestUrl == addonManifestUrl }
    }
    val catalogDef = remember(addon, type, catalogId) {
        addon?.catalogs?.firstOrNull { it.type == type && it.id == catalogId }
    }
    val genreOptions = remember(catalogDef) { catalogDef?.genreOptions().orEmpty() }
    val isGenreRequired = remember(catalogDef) { catalogDef?.isGenreRequired() ?: false }

    var selectedGenre by remember { mutableStateOf(initialGenre) }
    val itemsList = remember { mutableStateListOf<MetaSummary>() }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var endReached by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    suspend fun loadPage(reset: Boolean) {
        if (addon == null) {
            isLoading = false
            return
        }
        if (reset) {
            isLoading = true
            endReached = false
            itemsList.clear()
        } else {
            if (isLoadingMore || endReached) return
            isLoadingMore = true
        }
        val skip = if (reset) 0 else itemsList.size
        val fetched = runCatching {
            container.catalogClient.fetchCatalog(
                addon = addon,
                type = type,
                catalogId = catalogId,
                genre = selectedGenre,
                skip = if (skip > 0) skip else null
            )
        }.getOrDefault(emptyList())

        if (fetched.isEmpty()) {
            endReached = true
        } else {
            val existingIds = itemsList.map { it.id }.toSet()
            itemsList.addAll(fetched.filter { it.id !in existingIds })
        }
        isLoading = false
        isLoadingMore = false
    }

    LaunchedEffect(addonManifestUrl, type, catalogId, selectedGenre) {
        loadPage(reset = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                size = 40.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = CineColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = addon?.name ?: "Catalog",
                    color = CineColors.TextMuted,
                    fontSize = 12.sp
                )
            }
        }

        if (genreOptions.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!isGenreRequired) {
                    item {
                        FilterChip(
                            selected = selectedGenre == null,
                            onClick = { selectedGenre = null },
                            label = { Text("All") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CineColors.Accent,
                                selectedLabelColor = Color.White,
                                containerColor = CineColors.SurfaceDark,
                                labelColor = CineColors.TextSecondary
                            )
                        )
                    }
                }
                items(genreOptions) { genre ->
                    FilterChip(
                        selected = selectedGenre == genre,
                        onClick = { selectedGenre = genre },
                        label = { Text(genre) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CineColors.Accent,
                            selectedLabelColor = Color.White,
                            containerColor = CineColors.SurfaceDark,
                            labelColor = CineColors.TextSecondary
                        )
                    )
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CineColors.AccentBright)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 106.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(itemsList, key = { idx, item -> "${item.id}_$idx" }) { index, item ->
                    if (index >= itemsList.size - 6 && !isLoadingMore && !endReached) {
                        LaunchedEffect(itemsList.size) {
                            scope.launch { loadPage(reset = false) }
                        }
                    }
                    PosterCard(
                        item = item,
                        onClick = { onOpenDetail(item.type, item.id, addonManifestUrl) },
                        modifier = Modifier.fillMaxWidth(),
                        isDownloaded = item.id in downloadedMetaIds
                    )
                }
            }
        }
    }
}
