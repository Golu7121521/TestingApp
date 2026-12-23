package com.stremio.client.ui.screens

import androidx.compose.ui.graphics.graphicsLayer
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.TmdbShelf
import com.stremio.client.ui.components.Loader
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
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
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.viewmodel.CatalogRowState
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onCatalogClick: (addonBaseUrl: String, type: String, catalogId: String, title: String) -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit,
    searchMode: Boolean = false
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()

    BackHandler(enabled = searchMode && state.searchQuery.isNotEmpty()) { viewModel.updateSearchQuery("") }

    // Preload the first few rows so the hero banner has something to feature
    LaunchedEffect(state.catalogs) {
        state.catalogs.take(3).forEach { viewModel.loadRow(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (searchMode) {
            Spacer(Modifier.statusBarsPadding().height(12.dp))
            SearchField(state.searchQuery, viewModel::updateSearchQuery, viewModel::performSearch)
        }

        val query = if (searchMode) state.searchQuery.trim() else ""
        when {
            searchMode && state.isSearching -> Loading()

            query.isNotEmpty() && state.searchResults.isNotEmpty() -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 110.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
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

            searchMode -> EmptyState("Search", "Type a movie or series name.")

            state.isLoadingAddons -> Loading()

            state.catalogs.isEmpty() -> EmptyState(
                title = state.errorMessage ?: "Your cinema is empty",
                subtitle = "Open Settings, then Plugins and addons."
            )

            else -> {
                val featuredRow = state.catalogs.take(3).firstOrNull {
                    !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty()
                }
                val featured = featuredRow?.let { rows[viewModel.rowKey(it)]?.items?.take(5) }.orEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    item {
                        Column(Modifier.statusBarsPadding().padding(start = 20.dp, top = 12.dp)) {
                            Text("Aaj kya dekhein?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                            Text("Your personal cinema", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (featuredRow != null) {
                        item {
                            HeroPager(featured) { meta ->
                                onMetaClick(
                                    featuredRow.addonBaseUrl,
                                    meta.type.ifBlank { featuredRow.catalog.type },
                                    meta.id
                                )
                            }
                        }
                    }
                    item {
                        val recent = History.read(androidx.compose.ui.platform.LocalContext.current, "recent")
                        if (recent.isNotEmpty()) Column {
                            SectionHeader("Continue watching", Modifier.padding(start = 16.dp, bottom = 10.dp))
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(recent) { e -> PosterCard(e[3], e[4], "", null, modifier = Modifier.width(100.dp)) { onMetaClick(e[0], e[1], e[2]) } }
                            }
                        }
                    }
                    val open = { id: String -> onMetaClick("https://v3-cinemeta.strem.io", "movie", id) }
                    item { TmdbShelf("Top 10 today", "trending/movie/day", true, open) }
                    item { TmdbShelf("Hindi hits", "discover/movie?with_original_language=hi&sort_by=popularity.desc", false, open) }
                    item { TmdbShelf("All time best", "movie/top_rated", false, open) }
                    items(state.catalogs) { item ->
                        CatalogRow(
                            item = item,
                            row = rows[viewModel.rowKey(item)],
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        placeholder = { Text("Search movies and series") },
        singleLine = true,
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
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
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroPager(items: List<MetaPreview>, onClick: (MetaPreview) -> Unit) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 48.dp),
            pageSpacing = 4.dp
        ) { page ->
            val meta = items[page]
            val shape = RoundedCornerShape(28.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
                    .graphicsLayer {
                        val off = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(-1f, 1f)
                        rotationZ = off * -6f
                        scaleY = 1f - 0.1f * kotlin.math.abs(off)
                    }
                    .clip(shape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable { onClick(meta) }
            ) {
                AsyncImage(
                    model = meta.poster?.takeIf { it.isNotBlank() } ?: meta.background,
                    contentDescription = meta.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.2f to Color.Transparent,
                            0.5f to Color.Transparent,
                            0.75f to Color.Black.copy(alpha = 0.75f),
                            1f to Color.Black.copy(alpha = 0.96f)
                        )
                    )
                )
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val info = (listOf(
                        meta.displayYear,
                        meta.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it" }.orEmpty()
                    ) + meta.genres.take(2)).filter { it.isNotBlank() }.joinToString("  •  ")
                    if (info.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            info,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { onClick(meta) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Watch Now", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Row(
            modifier = Modifier.padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(items.size) { index ->
                val active = index == pagerState.currentPage
                Box(
                    Modifier
                        .size(width = if (active) 20.dp else 6.dp, height = 6.dp)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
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
    onLoad: () -> Unit,
    onRetry: () -> Unit,
    onSeeAll: (title: String) -> Unit,
    onMetaClick: (MetaPreview) -> Unit
) {
    // Keyed on "row == null" so a row reloads after the cache is cleared
    LaunchedEffect(item, row == null) { onLoad() }

    val typeLabel = item.catalog.type.replaceFirstChar { it.uppercase() }
    val title = item.catalog.name.ifBlank { item.catalog.id }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionHeader("$title · $typeLabel", Modifier.weight(1f))
            TextButton(onClick = { onSeeAll("$title · $typeLabel") }) { Text("See all") }
        }
        Text(
            text = item.addonName,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 29.dp, bottom = 10.dp)
        )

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
                items(List(4) { it }) { ShimmerBox(Modifier.size(width = 122.dp, height = 183.dp)) }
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
                        modifier = Modifier.width(122.dp)
                    ) { onMetaClick(meta) }
                }
            }
        }
    }
}
