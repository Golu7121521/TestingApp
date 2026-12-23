package com.stremio.client.ui.screens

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
    onOpenAddons: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()

    BackHandler(enabled = state.searchQuery.isNotEmpty()) { viewModel.updateSearchQuery("") }

    // Preload the first few rows so the hero banner has something to feature
    LaunchedEffect(state.catalogs) {
        state.catalogs.take(3).forEach { viewModel.loadRow(it) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        BrandBar(onOpenAddons, onOpenSettings)
        SearchField(
            query = state.searchQuery,
            onChange = viewModel::updateSearchQuery,
            onSearch = viewModel::performSearch
        )

        val query = state.searchQuery.trim()
        when {
            state.isSearching -> Loading()

            query.isNotEmpty() && state.searchResults.isNotEmpty() -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    modifier = Modifier.navigationBarsPadding(),
                    contentPadding = PaddingValues(16.dp),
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

            state.isLoadingAddons -> Loading()

            state.catalogs.isEmpty() -> EmptyState(
                title = state.errorMessage ?: "Your cinema is empty",
                subtitle = "Tap the Addons icon above to install a Stremio addon."
            )

            else -> {
                val featuredRow = state.catalogs.take(3).firstOrNull {
                    !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty()
                }
                val featured = featuredRow?.let { rows[viewModel.rowKey(it)]?.items?.take(5) }.orEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun BrandBar(onOpenAddons: () -> Unit, onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "STREMIO",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Black,
            fontSize = 22.sp,
            letterSpacing = 4.sp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onOpenAddons) { Icon(Icons.Default.Extension, contentDescription = "Addons") }
        IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, contentDescription = "Settings") }
    }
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
            contentPadding = PaddingValues(horizontal = 24.dp),
            pageSpacing = 12.dp
        ) { page ->
            val meta = items[page]
            val shape = RoundedCornerShape(22.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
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
                            0.4f to Color.Transparent,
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
