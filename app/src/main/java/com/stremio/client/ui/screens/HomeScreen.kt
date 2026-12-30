package com.stremio.client.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.stremio.client.data.model.CatalogCardItem
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.viewmodel.CatalogRowState
import com.stremio.client.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onCatalogClick: (addonBaseUrl: String, type: String, catalogId: String, title: String) -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()
    val savedLibrary by viewModel.library.collectAsState()
    val savedIds = savedLibrary.map { it[2] }.toSet()
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    // Preload the first few rows so the hero banner has something to feature
    LaunchedEffect(state.catalogs) {
        state.catalogs.take(3).forEach { viewModel.loadRow(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        when {
            state.isLoadingAddons -> Loading()

            state.catalogs.isEmpty() -> EmptyState(
                state.errorMessage ?: "No catalogs",
                "Add or switch on an addon in Settings."
            )

            else -> {
                val featuredRow = state.catalogs.take(3).firstOrNull { !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty() }
                val heroItems = featuredRow?.let { rows[viewModel.rowKey(it)]?.items?.take(6) }.orEmpty()
                val recent = History.read(LocalContext.current, "recent")

                val filteredCatalogs = state.catalogs.filter { item ->
                    when (selectedCategory) {
                        "Movies" -> item.catalog.type.equals("movie", ignoreCase = true)
                        "Series" -> item.catalog.type.equals("series", ignoreCase = true)
                        "Hindi" -> item.catalog.id.contains("hindi", true) || item.catalog.name.contains("hindi", true)
                        "South" -> item.catalog.id.contains("south", true) || item.catalog.name.contains("south", true)
                        else -> true
                    }
                }.ifEmpty { state.catalogs }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    if (featuredRow != null && heroItems.isNotEmpty()) {
                        item(key = "hero") {
                            HeroPager(
                                items = heroItems,
                                savedIds = savedIds,
                                onWatch = { meta ->
                                    onMetaClick(
                                        featuredRow.addonBaseUrl,
                                        meta.type.ifBlank { featuredRow.catalog.type },
                                        meta.id
                                    )
                                },
                                onToggleSave = { meta ->
                                    val resolvedType = meta.type.ifBlank { featuredRow.catalog.type }
                                    viewModel.toggleLibrary(
                                        listOf(
                                            featuredRow.addonBaseUrl,
                                            resolvedType,
                                            meta.id,
                                            meta.name,
                                            meta.poster.orEmpty()
                                        )
                                    )
                                }
                            )
                        }
                    }

                    item(key = "category_chips") {
                        val categories = listOf("All", "Movies", "Series", "Hindi", "South")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categories) { category ->
                                val selected = selectedCategory == category
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedCategory = category },
                                    label = {
                                        Text(
                                            text = category,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = Color.White.copy(alpha = 0.08f),
                                        selectedBorderColor = Color.Transparent
                                    )
                                )
                            }
                        }
                    }

                    if (recent.isNotEmpty() && selectedCategory == "All") {
                        item(key = "continue_watching") {
                            Column {
                                SectionHeader("Continue Watching", Modifier.padding(start = 16.dp, bottom = 10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recent) { e ->
                                        PosterCard(
                                            name = e[3],
                                            poster = e[4],
                                            year = if (e[1] == "series") "Series" else "Movie",
                                            rating = null,
                                            modifier = Modifier.width(108.dp)
                                        ) { onMetaClick(e[0], e[1], e[2]) }
                                    }
                                }
                            }
                        }
                    }

                    items(filteredCatalogs, key = { viewModel.rowKey(it) }) { item ->
                        CatalogRow(
                            item = item,
                            row = rows[viewModel.rowKey(item)],
                            onLoad = { viewModel.loadRow(item) },
                            onRetry = { viewModel.loadRow(item, force = true) },
                            onSeeAll = { title -> onCatalogClick(item.addonBaseUrl, item.catalog.type, item.catalog.id, title) },
                            onMetaClick = { meta -> onMetaClick(item.addonBaseUrl, meta.type.ifBlank { item.catalog.type }, meta.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Loader() }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroPager(
    items: List<MetaPreview>,
    savedIds: Set<String>,
    onWatch: (MetaPreview) -> Unit,
    onToggleSave: (MetaPreview) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val bgColor = MaterialTheme.colorScheme.background

    LaunchedEffect(pagerState.settledPage, items.size) {
        if (items.size > 1) {
            delay(5000)
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(500.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val meta = items[page]
            val isSaved = meta.id in savedIds
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onWatch(meta) }
            ) {
                AsyncImage(
                    model = meta.background?.takeIf { it.isNotBlank() } ?: meta.poster,
                    contentDescription = meta.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.60f),
                            0.22f to Color.Transparent,
                            0.48f to Color.Black.copy(alpha = 0.30f),
                            0.76f to bgColor.copy(alpha = 0.88f),
                            1f to bgColor
                        )
                    )
                )

                // Top brand pill & rank badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "★ TRENDING #${page + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primary, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                    if (!meta.imdbRating.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = meta.imdbRating,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                }

                // Bottom cinematic details & CTAs
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 30.dp)
                ) {
                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val info = (listOf(
                        if (meta.type == "series") "Web Series" else "Movie",
                        meta.displayYear
                    ) + meta.genres.take(2)).filter { it.isNotBlank() }.joinToString("  •  ")

                    if (info.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = info,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!meta.description.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = meta.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 18.sp
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onWatch(meta) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.weight(1.3f).height(46.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watch Now", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onToggleSave(meta) },
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.42f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Save to list",
                                tint = if (isSaved) MaterialTheme.colorScheme.primary else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSaved) "Saved" else "My List", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Bottom pill page indicator
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .animateContentSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(items.size) { index ->
                val active = index == pagerState.currentPage
                Box(
                    Modifier
                        .size(width = if (active) 24.dp else 6.dp, height = 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.30f)
                        )
                )
            }
        }
    }
}

@Composable
private fun CatalogRow(
    item: CatalogCardItem,
    row: CatalogRowState?,
    onLoad: () -> Unit,
    onRetry: () -> Unit,
    onSeeAll: (title: String) -> Unit,
    onMetaClick: (MetaPreview) -> Unit
) {
    LaunchedEffect(item, row == null) { onLoad() }

    val typeLabel = item.catalog.type.replaceFirstChar { it.uppercase() }
    val title = item.catalog.name.ifBlank { item.catalog.id }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader("$title · $typeLabel", Modifier.weight(1f))
            TextButton(onClick = { onSeeAll("$title · $typeLabel") }) {
                Text("See all", fontWeight = FontWeight.SemiBold)
            }
        }

        val metas = row?.items
        when {
            row?.failed == true -> TextButton(onClick = onRetry, modifier = Modifier.padding(start = 16.dp)) {
                Text("Couldn't load. Tap to retry")
            }

            metas == null -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false
            ) {
                items(List(4) { it }) { ShimmerBox(Modifier.size(width = 124.dp, height = 186.dp)) }
            }

            metas.isEmpty() -> Text(
                "Nothing here yet.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp)
            )

            else -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(metas.take(20)) { meta ->
                    PosterCard(
                        meta.name, meta.poster, meta.displayYear, meta.imdbRating,
                        modifier = Modifier.width(124.dp)
                    ) { onMetaClick(meta) }
                }
            }
        }
    }
}
