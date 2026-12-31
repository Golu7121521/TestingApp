package com.cinestream.app.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.SentimentVerySatisfied
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cinestream.app.AppContainer
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.AppSettings
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.Pills
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.components.ScreenTitle
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SearchTypeFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SERIES("Series")
}

data class SearchUiState(
    val query: String = "",
    val typeFilter: SearchTypeFilter = SearchTypeFilter.ALL,
    val selectedGenre: String? = null,
    val isSearching: Boolean = false,
    val results: List<MetaSummary> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val error: String? = null
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _filter = MutableStateFlow(SearchTypeFilter.ALL)
    private val _selectedGenre = MutableStateFlow<String?>(null)
    private val _isSearching = MutableStateFlow(false)
    private val _results = MutableStateFlow<List<MetaSummary>>(emptyList())
    private val _error = MutableStateFlow<String?>(null)

    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        _query,
        _filter,
        _selectedGenre,
        _isSearching,
        _results,
        container.storage.settings,
        _error
    ) { values ->
        val q = values[0] as String
        val f = values[1] as SearchTypeFilter
        val g = values[2] as String?
        val searching = values[3] as Boolean
        @Suppress("UNCHECKED_CAST")
        val res = values[4] as List<MetaSummary>
        val settings = values[5] as AppSettings
        val err = values[6] as String?

        val filtered = when (f) {
            SearchTypeFilter.ALL -> res
            SearchTypeFilter.MOVIES -> res.filter { it.type == "movie" }
            SearchTypeFilter.SERIES -> res.filter { it.type != "movie" }
        }

        SearchUiState(
            query = q,
            typeFilter = f,
            selectedGenre = g,
            isSearching = searching,
            results = filtered,
            recentSearches = settings.recentSearches,
            error = err
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchUiState())

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
        _selectedGenre.value = null
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            _results.value = emptyList()
            _isSearching.value = false
            _error.value = null
            return
        }
        searchJob = viewModelScope.launch {
            delay(380)
            executeSearch(trimmed, saveToHistory = false)
        }
    }

    fun submitSearch() {
        val trimmed = _query.value.trim()
        if (trimmed.length < 2) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(trimmed, saveToHistory = true)
        }
    }

    fun selectRecentSearch(term: String) {
        _query.value = term
        _selectedGenre.value = null
        submitSearch()
    }

    fun clearQuery() {
        searchJob?.cancel()
        _query.value = ""
        _selectedGenre.value = null
        _results.value = emptyList()
        _isSearching.value = false
        _error.value = null
    }

    fun setFilter(filter: SearchTypeFilter) {
        _filter.value = filter
    }

    fun browseByGenre(genre: String) {
        searchJob?.cancel()
        _query.value = ""
        _selectedGenre.value = genre
        searchJob = viewModelScope.launch {
            _isSearching.value = true
            _error.value = null
            val aliases = when (genre.lowercase()) {
                "sci-fi" -> listOf("Sci-Fi", "Science Fiction", "Sci-Fi & Fantasy")
                "action" -> listOf("Action", "Action & Adventure")
                else -> listOf(genre)
            }
            val addons = container.storage.catalogAddons.value.filter { it.enabled }
            val catalogTargets = addons.flatMap { addon ->
                addon.catalogs.mapNotNull { cat ->
                    if (!cat.supportsGenre() || cat.isGenreRequired()) return@mapNotNull null
                    val options = cat.genreOptions()
                    val matched = aliases.firstOrNull { alias ->
                        options.any { it.equals(alias, ignoreCase = true) }
                    } ?: return@mapNotNull null
                    Triple(addon, cat, matched)
                }.distinctBy { "${it.first.manifestUrl}:${it.second.type}" }
            }
            val merged = coroutineScope {
                catalogTargets.map { (addon, cat, matchedGenre) ->
                    async {
                        runCatching {
                            container.catalogClient.fetchCatalog(
                                addon = addon,
                                type = cat.type,
                                catalogId = cat.id,
                                genre = matchedGenre
                            )
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll().flatten().distinctBy { "${it.type}:${it.id}" }
            }
            _results.value = merged
            _isSearching.value = false
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            container.storage.clearSearchHistory()
        }
    }

    private suspend fun executeSearch(query: String, saveToHistory: Boolean) {
        _isSearching.value = true
        _error.value = null
        if (saveToHistory) {
            container.storage.addSearchQuery(query)
        }

        val addons = container.storage.catalogAddons.value.filter { it.enabled }
        val searchCatalogs = addons.flatMap { addon ->
            addon.catalogs
                .filter { it.supportsSearch() }
                .distinctBy { "${it.type}:${it.id}" }
                .map { addon to it }
        }

        val found = runCatching {
            coroutineScope {
                searchCatalogs.map { (addon, cat) ->
                    async {
                        runCatching {
                            container.catalogClient.fetchCatalog(
                                addon = addon,
                                type = cat.type,
                                catalogId = cat.id,
                                search = query
                            )
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll().flatten().distinctBy { "${it.type}:${it.id}" }
            }
        }.getOrElse {
            _error.value = "Search failed. Please check your connection."
            emptyList()
        }

        _results.value = found
        _isSearching.value = false
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SearchViewModel(container) as T
        }
    }
}

private data class GenreCardSpec(
    val name: String,
    val startColor: Color,
    val endColor: Color,
    val icon: ImageVector
)

private val GENRE_CARDS = listOf(
    GenreCardSpec("Action", Color(0xFFB91C1C), Color(0xFF450A0A), Icons.Rounded.LocalFireDepartment),
    GenreCardSpec("Sci-Fi", Color(0xFF0369A1), Color(0xFF082F49), Icons.Rounded.RocketLaunch),
    GenreCardSpec("Thriller", Color(0xFF0F766E), Color(0xFF042F2E), Icons.Rounded.Psychology),
    GenreCardSpec("Comedy", Color(0xFFB45309), Color(0xFF451A03), Icons.Rounded.SentimentVerySatisfied),
    GenreCardSpec("Drama", Color(0xFF4338CA), Color(0xFF1E1B4B), Icons.Rounded.TheaterComedy),
    GenreCardSpec("Horror", Color(0xFF6B21A8), Color(0xFF2E1065), Icons.Rounded.Visibility),
    GenreCardSpec("Animation", Color(0xFF15803D), Color(0xFF052E16), Icons.Rounded.AutoAwesome),
    GenreCardSpec("Romance", Color(0xFFBE185D), Color(0xFF500724), Icons.Rounded.Favorite),
    GenreCardSpec("Crime", Color(0xFF7C2D12), Color(0xFF27130A), Icons.Rounded.Gavel),
    GenreCardSpec("Documentary", Color(0xFF334155), Color(0xFF0F172A), Icons.Rounded.Public)
)

@Composable
fun SearchScreen(viewModel: SearchViewModel, onOpenDetail: (type: String, id: String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val downloadedMetaIds = remember(downloads) {
        downloads.filter { it.isCompleted }.map { it.meta.metaId }.toSet()
    }
    val keyboard = LocalSoftwareKeyboardController.current
    val showingBrowse = state.query.trim().length < 2 && state.selectedGenre == null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
    ) {
        ScreenTitle(
            text = "Search",
            subtitle = "Explore movies, series & genres"
        )

        // Frosted Cinema Search Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CineColors.SurfaceDark)
                .border(
                    width = 1.dp,
                    color = if (state.query.isNotEmpty() || state.selectedGenre != null) {
                        CineColors.AccentBright.copy(alpha = 0.65f)
                    } else {
                        CineColors.GlassBorder
                    },
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            TextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        "Search movies, shows, actors...",
                        color = CineColors.TextMuted,
                        fontSize = 14.sp
                    )
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = CineColors.TextPrimary,
                    unfocusedTextColor = CineColors.TextPrimary,
                    cursorColor = CineColors.AccentBright,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (state.query.isNotEmpty()) CineColors.AccentBright else CineColors.TextSecondary
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty() || state.selectedGenre != null) {
                        IconButton(onClick = viewModel::clearQuery) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear",
                                tint = CineColors.TextSecondary
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        viewModel.submitSearch()
                        keyboard?.hide()
                    }
                )
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Pills(
                options = SearchTypeFilter.entries.map { it.label },
                selected = state.typeFilter.ordinal,
                modifier = Modifier.weight(1f)
            ) {
                viewModel.setFilter(SearchTypeFilter.entries[it])
            }
            if (!showingBrowse && !state.isSearching && state.results.isNotEmpty()) {
                Text(
                    text = "${state.results.size} found",
                    color = CineColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(end = 16.dp)
                )
            }
        }

        state.selectedGenre?.let { genre ->
            Row(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(CircleShape)
                    .background(CineColors.Accent.copy(alpha = 0.16f))
                    .border(1.dp, CineColors.AccentBright.copy(alpha = 0.45f), CircleShape)
                    .clickable(onClick = viewModel::clearQuery)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Genre: $genre",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear genre",
                    tint = CineColors.AccentBright,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        if (state.isSearching) {
            LinearProgressIndicator(
                color = CineColors.AccentBright,
                trackColor = CineColors.SurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .height(3.dp)
                    .clip(CircleShape)
            )
        } else {
            Spacer(Modifier.height(6.dp))
        }

        if (showingBrowse) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (state.recentSearches.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(modifier = Modifier.padding(bottom = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    color = CineColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::clearRecentSearches) {
                                    Text("Clear", color = CineColors.TextMuted, fontSize = 12.sp)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(state.recentSearches.take(8)) { term ->
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(CineColors.SurfaceDark)
                                            .border(1.dp, CineColors.GlassBorder, CircleShape)
                                            .clickable { viewModel.selectRecentSearch(term) }
                                            .padding(horizontal = 12.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            tint = CineColors.TextMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = term,
                                            color = CineColors.TextSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Browse by Genre",
                        color = CineColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                    )
                }

                itemsIndexed(GENRE_CARDS) { _, spec ->
                    Box(
                        modifier = Modifier
                            .height(94.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(listOf(spec.startColor, spec.endColor))
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                            .clickable { viewModel.browseByGenre(spec.name) }
                            .padding(14.dp)
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.22f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(44.dp)
                        )
                        Text(
                            text = spec.name,
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        } else if (state.results.isEmpty() && !state.isSearching) {
            EmptyState(
                icon = Icons.Rounded.SearchOff,
                title = "No Matches Found",
                hint = state.error ?: "Try checking the spelling or searching another title."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(106.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(state.results, key = { "${it.type}:${it.id}" }) { item ->
                    PosterCard(
                        item = item,
                        onClick = { onOpenDetail(item.type, item.id) },
                        modifier = Modifier.fillMaxWidth(),
                        showTypeBadge = true,
                        isDownloaded = item.id in downloadedMetaIds
                    )
                }
            }
        }
    }
}
