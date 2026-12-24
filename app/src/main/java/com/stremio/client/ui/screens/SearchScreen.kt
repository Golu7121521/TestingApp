package com.stremio.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.ui.components.CinemaFilterPill
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.PosterCardSkeleton
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.CardBackground
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
import com.stremio.client.ui.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    val searchPrefs = remember { context.getSharedPreferences("search_history", 0) }
    var recentSearches by remember {
        mutableStateOf(
            searchPrefs.getString("recent", "").orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotBlank() }
        )
    }
    var selectedGenre by rememberSaveable { mutableStateOf<String?>(null) }

    fun saveRecent(term: String) {
        val cleaned = term.trim()
        if (cleaned.isBlank()) return
        val updated = (listOf(cleaned) + recentSearches.filterNot { it.equals(cleaned, ignoreCase = true) }).take(8)
        recentSearches = updated
        searchPrefs.edit().putString("recent", updated.joinToString("\n")).apply()
    }

    fun removeRecent(term: String) {
        val updated = recentSearches.filterNot { it == term }
        recentSearches = updated
        searchPrefs.edit().putString("recent", updated.joinToString("\n")).apply()
    }

    fun clearRecents() {
        recentSearches = emptyList()
        searchPrefs.edit().remove("recent").apply()
    }

    fun runSearch(term: String) {
        val cleaned = term.trim()
        if (cleaned.isBlank()) return
        selectedGenre = null
        saveRecent(cleaned)
        viewModel.updateSearchQuery(cleaned)
        viewModel.performSearch()
        focusManager.clearFocus()
    }

    // Ensure at least a couple catalogs are loaded so Browse by Genre & Popular Searches use real titles
    LaunchedEffect(state.catalogs) {
        state.catalogs.take(3).forEach { viewModel.loadRow(it) }
    }

    // Collect real loaded items with their addonBaseUrl for genre browsing & popular suggestions
    val loadedCatalogItems: List<Pair<String, MetaPreview>> = remember(state.catalogs, rows) {
        state.catalogs.flatMap { cat ->
            val items = rows[viewModel.rowKey(cat)]?.items.orEmpty()
            items.map { cat.addonBaseUrl to it }
        }.distinctBy { it.second.id }
    }

    val availableGenres: List<String> = remember(loadedCatalogItems) {
        val fromData = loadedCatalogItems
            .flatMap { it.second.genres }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }
            .take(12)
        if (fromData.isNotEmpty()) fromData
        else listOf("Action", "Drama", "Comedy", "Thriller", "Sci-Fi", "Horror", "Adventure", "Animation")
    }

    val popularSuggestions: List<String> = remember(loadedCatalogItems) {
        loadedCatalogItems.map { it.second.name }.filter { it.isNotBlank() }.take(6)
    }

    val genreFilteredItems: List<Pair<String, MetaPreview>> = remember(selectedGenre, loadedCatalogItems) {
        val g = selectedGenre ?: return@remember emptyList()
        loadedCatalogItems.filter { (_, meta) ->
            meta.genres.any { it.equals(g, ignoreCase = true) }
        }
    }

    BackHandler(enabled = state.searchQuery.isNotEmpty() || selectedGenre != null) {
        if (selectedGenre != null) {
            selectedGenre = null
        } else {
            viewModel.updateSearchQuery("")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .statusBarsPadding()
    ) {
        // Header + Search Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineMedium,
                color = PrimaryText
            )
            Spacer(Modifier.height(12.dp))
            ModernSearchBar(
                query = state.searchQuery,
                onQueryChange = {
                    selectedGenre = null
                    viewModel.updateSearchQuery(it)
                },
                onSearch = { runSearch(state.searchQuery) },
                onClear = {
                    selectedGenre = null
                    viewModel.updateSearchQuery("")
                }
            )
        }

        val query = state.searchQuery.trim()
        when {
            state.isSearching -> {
                SearchSkeletonGrid()
            }

            query.isNotEmpty() && state.searchResults.isNotEmpty() -> {
                Text(
                    text = "${state.searchResults.size} results for \"${state.searchedQuery.ifBlank { query }}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = state.searchResults,
                        key = { "${it.first}_${it.second.id}" }
                    ) { (addonBaseUrl, meta) ->
                        PosterCard(
                            name = meta.name,
                            poster = meta.poster,
                            year = meta.displayYear,
                            rating = meta.imdbRating,
                            typeBadge = meta.type.takeIf { it.isNotBlank() }
                        ) {
                            onMetaClick(addonBaseUrl, meta.type, meta.id)
                        }
                    }
                }
            }

            query.isNotEmpty() && query == state.searchedQuery -> {
                EmptyState(
                    title = "No results found",
                    subtitle = "We couldn't find anything matching \"$query\". Try another title or check your spelling.",
                    icon = Icons.Default.SearchOff,
                    actionLabel = "Clear Search",
                    onAction = { viewModel.updateSearchQuery("") }
                )
            }

            selectedGenre != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    SectionHeader(
                        title = selectedGenre.orEmpty(),
                        subtitle = "${genreFilteredItems.size} titles in your catalogs",
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { selectedGenre = null }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (genreFilteredItems.isEmpty()) {
                    EmptyState(
                        title = "No $selectedGenre titles loaded",
                        subtitle = "Search directly for \"$selectedGenre\" across your installed addons.",
                        icon = Icons.Default.Search,
                        actionLabel = "Search \"$selectedGenre\"",
                        onAction = { runSearch(selectedGenre.orEmpty()) }
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 112.dp),
                        contentPadding = PaddingValues(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 112.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(
                            items = genreFilteredItems,
                            key = { "genre_${it.second.id}" }
                        ) { (addonBaseUrl, meta) ->
                            PosterCard(
                                name = meta.name,
                                poster = meta.poster,
                                year = meta.displayYear,
                                rating = meta.imdbRating
                            ) {
                                onMetaClick(addonBaseUrl, meta.type.ifBlank { "movie" }, meta.id)
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (recentSearches.isNotEmpty()) {
                        item(key = "recent_searches") {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SectionHeader("Recent Searches", modifier = Modifier.weight(1f))
                                    Text(
                                        text = "Clear all",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SecondaryAccent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = ::clearRecents)
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    recentSearches.forEach { term ->
                                        RecentSearchChip(
                                            term = term,
                                            onClick = { runSearch(term) },
                                            onRemove = { removeRecent(term) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (popularSuggestions.isNotEmpty()) {
                        item(key = "popular_searches") {
                            Column {
                                SectionHeader("Popular Right Now")
                                Spacer(Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    popularSuggestions.forEach { title ->
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(50))
                                                .background(CardBackground)
                                                .border(1.dp, BorderColor, RoundedCornerShape(50))
                                                .clickable { runSearch(title) }
                                                .padding(horizontal = 13.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.TrendingUp,
                                                contentDescription = null,
                                                tint = SecondaryAccent,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = PrimaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "browse_genres") {
                        Column {
                            SectionHeader("Browse by Genre")
                            Spacer(Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                availableGenres.forEach { genre ->
                                    CinemaFilterPill(
                                        label = genre,
                                        selected = selectedGenre == genre,
                                        onClick = { selectedGenre = genre }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModernSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(
                width = 1.dp,
                color = if (focused) PrimaryAccent else BorderColor,
                shape = shape
            )
            .onFocusChanged { focused = it.isFocused },
        placeholder = {
            Text(
                text = "Search movies, series, and more...",
                style = MaterialTheme.typography.bodyMedium,
                color = SecondaryText
            )
        },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = PrimaryText),
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = if (focused) SecondaryAccent else SecondaryText
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = onClear) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(SecondaryBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Clear search",
                            tint = SecondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = CardBackground,
            unfocusedContainerColor = CardBackground,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            cursorColor = SecondaryAccent
        )
    )
}

@Composable
private fun RecentSearchChip(
    term: String,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(SecondaryBackground)
            .border(1.dp, BorderColor, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = SecondaryText,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = term,
            style = MaterialTheme.typography.labelMedium,
            color = PrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(4.dp))
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove",
                tint = SecondaryText,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

@Composable
private fun SearchSkeletonGrid() {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        userScrollEnabled = false
    ) {
        items(9) {
            PosterCardSkeleton()
        }
    }
}
