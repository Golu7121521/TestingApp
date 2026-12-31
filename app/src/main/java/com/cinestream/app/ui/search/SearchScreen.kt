package com.cinestream.app.ui.search

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.model.*
import com.cinestream.app.ui.components.*
import com.cinestream.app.ui.theme.CineColors

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cinestream.app.AppContainer
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.ui.components.PosterCard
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

@Composable
fun SearchScreen(viewModel: SearchViewModel, onOpenDetail: (type: String, id: String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val genres = listOf("Action", "Comedy", "Drama", "Thriller", "Horror", "Romance", "Sci-Fi", "Animation", "Crime", "Documentary")
    val tints = listOf(0xFF8C3B2E, 0xFF7A5C12, 0xFF2F4A7D, 0xFF25605A, 0xFF4A2F63, 0xFF7D2F52, 0xFF1F5872, 0xFF4F6B22, 0xFF5B4636, 0xFF3A4252)

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TextField(
            value = state.query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            placeholder = { Text("Movies, shows and more") },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            trailingIcon = {
                if (state.query.isNotEmpty() || state.selectedGenre != null) {
                    IconButton(viewModel::clearQuery) { Icon(Icons.Rounded.Close, "Clear") }
                }
            },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { viewModel.submitSearch(); keyboard?.hide() })
        )
        Pills(SearchTypeFilter.entries.map { it.label }, state.typeFilter.ordinal) {
            viewModel.setFilter(SearchTypeFilter.entries[it])
        }
        if (state.isSearching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))

        if (state.query.trim().length < 2 && state.selectedGenre == null) {
            LazyVerticalGrid(
                GridCells.Fixed(2), contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (state.recentSearches.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Recent", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = CineColors.TextPrimary)
                            TextButton(viewModel::clearRecentSearches) { Text("Clear") }
                        }
                        state.recentSearches.take(5).forEach { term ->
                            Row(Modifier.fillMaxWidth().clickable { viewModel.selectRecentSearch(term) }.padding(vertical = 10.dp)) {
                                Icon(Icons.Rounded.History, null, Modifier.size(18.dp), CineColors.TextMuted)
                                Spacer(Modifier.width(10.dp))
                                Text(term, color = CineColors.TextSecondary)
                            }
                        }
                    }
                }
                itemsIndexed(genres) { i, genre ->
                    Box(
                        Modifier.height(86.dp).clip(RoundedCornerShape(16.dp)).background(Color(tints[i]))
                            .clickable { viewModel.browseByGenre(genre) }.padding(14.dp),
                        contentAlignment = Alignment.BottomStart
                    ) { Text(genre, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White) }
                }
            }
        } else if (state.results.isEmpty() && !state.isSearching) {
            EmptyState(Icons.Rounded.SearchOff, "Nothing found", state.error ?: "Check the spelling or try another title.")
        } else {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(state.results, key = { "${it.type}:${it.id}" }) { item ->
                    Row(Modifier.fillMaxWidth().clickable { onOpenDetail(item.type, item.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Art(item.poster, Modifier.width(74.dp).height(108.dp))
                        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                            Text(item.name, fontWeight = FontWeight.Bold, color = CineColors.TextPrimary, maxLines = 2)
                            Text(
                                listOf(if (item.type == "movie") "Movie" else "Series", item.displayYear).filter { it.isNotBlank() }.joinToString(", "),
                                fontSize = 12.sp, color = CineColors.TextSecondary
                            )
                            item.imdbRating?.takeIf { it.isNotBlank() }?.let {
                                Text("IMDb $it", fontSize = 12.sp, color = CineColors.GoldBadge)
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = CineColors.TextMuted)
                    }
                }
            }
        }
    }
}
