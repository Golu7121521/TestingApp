package com.cinestream.app.ui.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.cinestream.app.AppContainer
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.ui.components.PosterCard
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
        val settings = values[5] as com.cinestream.app.data.model.AppSettings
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
            val addons = container.storage.catalogAddons.value.filter { it.enabled }
            val catalogTargets = addons.flatMap { addon ->
                addon.catalogs.filter { cat ->
                    cat.supportsGenre() && !cat.isGenreRequired() && genre in cat.genreOptions()
                }.distinctBy { it.type }.map { addon to it }
            }
            val merged = coroutineScope {
                catalogTargets.map { (addon, cat) ->
                    async {
                        runCatching {
                            container.catalogClient.fetchCatalog(
                                addon = addon,
                                type = cat.type,
                                catalogId = cat.id,
                                genre = genre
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

private val QUICK_GENRES = listOf(
    "Action", "Adventure", "Animation", "Comedy",
    "Crime", "Drama", "Fantasy", "Horror",
    "Mystery", "Romance", "Sci-Fi", "Thriller"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenDetail: (type: String, id: String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium,
            color = CineColors.TextPrimary,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 10.dp)
        )

        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = {
                Text(
                    text = "Search movies, TV shows, anime...",
                    color = CineColors.TextMuted
                )
            },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = CineColors.TextSecondary)
            },
            trailingIcon = {
                if (state.query.isNotEmpty() || state.selectedGenre != null) {
                    IconButton(onClick = viewModel::clearQuery) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = CineColors.TextSecondary)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    viewModel.submitSearch()
                }
            ),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CineColors.SurfaceDark,
                unfocusedContainerColor = CineColors.SurfaceDark,
                focusedBorderColor = CineColors.CrimsonPrimary,
                unfocusedBorderColor = CineColors.DividerSubtle,
                focusedTextColor = CineColors.TextPrimary,
                unfocusedTextColor = CineColors.TextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SearchTypeFilter.entries.forEach { filter ->
                val selected = state.typeFilter == filter
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.setFilter(filter) },
                    label = { Text(filter.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CineColors.CrimsonPrimary,
                        selectedLabelColor = Color.White,
                        containerColor = CineColors.SurfaceDark,
                        labelColor = CineColors.TextSecondary
                    )
                )
            }
        }

        if (state.isSearching) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CineColors.CrimsonPrimary)
            }
        } else if (state.query.trim().length < 2 && state.selectedGenre == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                if (state.recentSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Searches",
                            style = MaterialTheme.typography.titleMedium,
                            color = CineColors.TextPrimary
                        )
                        TextButton(onClick = viewModel::clearRecentSearches) {
                            Text("Clear", color = CineColors.TextSecondary)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.recentSearches.forEach { term ->
                            Surface(
                                color = CineColors.SurfaceElevated,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable { viewModel.selectRecentSearch(term) }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = CineColors.TextMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(term, color = CineColors.TextPrimary, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }

                Text(
                    text = "Browse by Genre",
                    style = MaterialTheme.typography.titleMedium,
                    color = CineColors.TextPrimary
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_GENRES.forEach { genre ->
                        Surface(
                            color = CineColors.SurfaceDark,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.browseByGenre(genre) }
                        ) {
                            Text(
                                text = genre,
                                color = CineColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        } else if (state.results.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.error ?: "No titles matched \"${state.selectedGenre ?: state.query}\".",
                    color = CineColors.TextSecondary,
                    fontSize = 14.sp
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                val heading = if (state.selectedGenre != null) {
                    "${state.selectedGenre} • ${state.results.size} titles"
                } else {
                    "${state.results.size} results"
                }
                Text(
                    text = heading,
                    color = CineColors.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.results, key = { "${it.type}:${it.id}" }) { item ->
                        PosterCard(
                            item = item,
                            showTypeBadge = true,
                            onClick = { onOpenDetail(item.type, item.id) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
