package com.stremio.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.stremio.client.data.model.CatalogCardItem
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.RankedPosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.viewmodel.CatalogRowState
import com.stremio.client.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onCatalogClick: (addonBaseUrl: String, type: String, catalogId: String, title: String) -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit,
    searchMode: Boolean = false
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()
    var selectedType by remember { mutableStateOf("All") }

    BackHandler(enabled = searchMode && state.searchQuery.isNotEmpty()) {
        viewModel.updateSearchQuery("")
    }

    LaunchedEffect(state.catalogs) {
        state.catalogs.take(3).forEach { viewModel.loadRow(it) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (searchMode) {
            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.statusBarsPadding().height(12.dp))
                SearchField(state.searchQuery, viewModel::updateSearchQuery, viewModel::performSearch)
                Spacer(Modifier.height(8.dp))

                val query = state.searchQuery.trim()
                when {
                    state.isSearching -> Loading()

                    query.isNotEmpty() && state.searchResults.isNotEmpty() -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 110.dp),
                            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 110.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            items(state.searchResults) { (addonBaseUrl, meta) ->
                                PosterCard(meta.name, meta.poster, meta.displayYear, meta.imdbRating) {
                                    onMetaClick(addonBaseUrl, meta.type, meta.id)
                                }
                            }
                        }
                    }

                    query.isNotEmpty() && query == state.searchedQuery ->
                        EmptyState("No results", "Nothing found for \"$query\". Try another title.")

                    else -> EmptyState("Search", "Type a movie or series name to explore.")
                }
            }
        } else {
            when {
                state.isLoadingAddons -> Loading()

                state.catalogs.isEmpty() -> EmptyState(
                    title = state.errorMessage ?: "Your cinema is empty",
                    subtitle = "Open Settings, then Plugins and addons."
                )

                else -> {
                    val availableTypes = remember(state.catalogs) {
                        listOf("All") + state.catalogs
                            .map { it.catalog.type.replaceFirstChar { c -> c.uppercase() } }
                            .distinct()
                    }
                    val filteredCatalogs = remember(state.catalogs, selectedType) {
                        if (selectedType == "All") state.catalogs
                        else state.catalogs.filter {
                            it.catalog.type.equals(selectedType, ignoreCase = true)
                        }
                    }

                    val featuredRow = filteredCatalogs.take(3).firstOrNull {
                        !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty()
                    }
                    val featured = featuredRow?.let { rows[viewModel.rowKey(it)]?.items?.take(6) }.orEmpty()

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 115.dp),
                        verticalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        if (featuredRow != null && featured.isNotEmpty()) {
                            item(key = "hero_banner") {
                                HeroCarousel(
                                    items = featured,
                                    onClick = { meta ->
                                        onMetaClick(
                                            featuredRow.addonBaseUrl,
                                            meta.type.ifBlank { featuredRow.catalog.type },
                                            meta.id
                                        )
                                    }
                                )
                            }
                        } else {
                            item { Spacer(Modifier.statusBarsPadding().height(56.dp)) }
                        }

                        itemsIndexed(
                            items = filteredCatalogs,
                            key = { _, item -> viewModel.rowKey(item) }
                        ) { index, item ->
                            CatalogRow(
                                item = item,
                                row = rows[viewModel.rowKey(item)],
                                isRankedRow = index == 0,
                                onLoad = { viewModel.loadRow(item) },
                                onRetry = { viewModel.loadRow(item, force = true) },
                                onSeeAll = { title ->
                                    onCatalogClick(item.addonBaseUrl, item.catalog.type, item.catalog.id, title)
                                },
                                onMetaClick = { meta ->
                                    onMetaClick(item.addonBaseUrl, meta.type.ifBlank { item.catalog.type }, meta.id)
                                }
                            )
                        }
                    }

                    // Floating translucent filter bar at the top
                    if (availableTypes.size > 2) {
                        CategoryFilterBar(
                            types = availableTypes,
                            selectedType = selectedType,
                            onSelect = { selectedType = it },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                            Color.Transparent
                                        )
                                    )
                                )
                                .statusBarsPadding()
                                .padding(vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryFilterBar(
    types: List<String>,
    selectedType: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(types) { type ->
            val selected = type == selectedType
            val bgColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.55f),
                label = "chipBg"
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White.copy(alpha = 0.9f),
                label = "chipText"
            )

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.18f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(type) }
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = type,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = textColor
                )
            }
        }
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Loader() }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onSearch: () -> Unit) {
    val focusManager = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape),
        placeholder = {
            Text(
                "Search movies, series...",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        singleLine = true,
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = "Search",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            focusManager.clearFocus()
            onSearch()
        }),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroCarousel(items: List<MetaPreview>, onClick: (MetaPreview) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val bg = MaterialTheme.colorScheme.background

    // Smooth auto-scroll every 6 seconds
    LaunchedEffect(pagerState.currentPage, items.size) {
        if (items.size > 1) {
            delay(6000)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 0.dp
        ) { page ->
            val meta = items[page]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(540.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onClick(meta) }
            ) {
                AsyncImage(
                    model = meta.poster?.takeIf { it.isNotBlank() } ?: meta.background,
                    contentDescription = meta.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Seamless cinematic vignette fading into background color
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to bg.copy(alpha = 0.55f),
                                0.22f to Color.Transparent,
                                0.50f to Color.Transparent,
                                0.78f to bg.copy(alpha = 0.85f),
                                1.0f to bg
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Featured badge
                    Box(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                RoundedCornerShape(50)
                            )
                            .border(
                                0.8.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "FEATURED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 28.sp, lineHeight = 34.sp),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(8.dp))

                    // Metadata row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        if (!meta.imdbRating.isNullOrBlank()) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = meta.imdbRating,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        val subInfo = (listOf(meta.displayYear) + meta.genres.take(2))
                            .filter { it.isNotBlank() }
                            .joinToString("  •  ")
                        if (subInfo.isNotEmpty()) {
                            Text(
                                text = subInfo,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    // Dual Action Buttons
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onClick(meta) },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watch Now", fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                                .clickable { onClick(meta) }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Details", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Animated pill pager indicators
        Row(
            modifier = Modifier.padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(items.size) { index ->
                val active = index == pagerState.currentPage
                val width by animateDpAsState(if (active) 22.dp else 6.dp, label = "dotWidth")
                Box(
                    Modifier
                        .size(width = width, height = 5.dp)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                            CircleShape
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
    isRankedRow: Boolean,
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
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                SectionHeader("$title · $typeLabel")
                Text(
                    text = item.addonName,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.padding(start = 14.dp, top = 2.dp)
                )
            }
            TextButton(onClick = { onSeeAll("$title · $typeLabel") }) {
                Text(
                    "See all",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        val metas = row?.items
        when {
            row?.failed == true -> TextButton(
                onClick = onRetry,
                modifier = Modifier.padding(start = 16.dp)
            ) {
                Text("Couldn't load. Tap to retry")
            }

            metas == null -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                userScrollEnabled = false
            ) {
                items(List(4) { it }) {
                    Column {
                        ShimmerBox(Modifier.size(width = 124.dp, height = 186.dp))
                        Spacer(Modifier.height(8.dp))
                        ShimmerBox(Modifier.size(width = 90.dp, height = 12.dp))
                    }
                }
            }

            metas.isEmpty() -> Text(
                "Nothing here yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp)
            )

            isRankedRow -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(metas.take(10)) { idx, meta ->
                    RankedPosterCard(
                        rank = idx + 1,
                        name = meta.name,
                        poster = meta.poster,
                        rating = meta.imdbRating
                    ) { onMetaClick(meta) }
                }
            }

            else -> LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(metas.take(20)) { meta ->
                    PosterCard(
                        name = meta.name,
                        poster = meta.poster,
                        year = meta.displayYear,
                        rating = meta.imdbRating,
                        modifier = Modifier.width(124.dp)
                    ) { onMetaClick(meta) }
                }
            }
        }
    }
}
