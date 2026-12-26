package com.neonreel.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonreel.app.data.local.LibraryEntity
import com.neonreel.app.data.local.UserPreferencesDataStore
import com.neonreel.app.data.repository.MediaRepository
import com.neonreel.app.domain.model.FeedCategory
import com.neonreel.app.domain.model.MediaDetails
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---- Home ----
data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val heroItem: MediaItem? = null,
    val rows: Map<FeedCategory, List<MediaItem>> = emptyMap()
)

class HomeViewModel(private val repository: MediaRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        loadHome(isRefresh = false)
    }

    fun loadHome(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.rows.isEmpty(),
                    isRefreshing = isRefresh,
                    error = null
                )
            }
            try {
                val loadedRows = linkedMapOf<FeedCategory, List<MediaItem>>()
                coroutineScope {
                    val deferredMap = FeedCategory.entries.associateWith { category ->
                        async { repository.getCategoryPage(category, page = 1).first }
                    }
                    deferredMap.forEach { (category, deferred) ->
                        loadedRows[category] = deferred.await()
                    }
                }
                val trendingMovies = loadedRows[FeedCategory.TRENDING_MOVIES].orEmpty()
                val hero = trendingMovies.firstOrNull { !it.backdropPath.isNullOrBlank() }
                    ?: trendingMovies.firstOrNull()
                if (hero != null) {
                    loadedRows[FeedCategory.TRENDING_MOVIES] =
                        trendingMovies.filterNot { it.id == hero.id }
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        heroItem = hero,
                        rows = loadedRows
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = "Unable to load discovery feed. Check your internet connection and try again."
                    )
                }
            }
        }
    }

    fun fetchHeroTrailer(item: MediaItem, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val key = runCatching { repository.getTrailerKey(item.mediaType, item.id) }.getOrNull()
            onResult(key)
        }
    }
}

// ---- See All ----
data class SeeAllUiState(
    val category: FeedCategory,
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String? = null
)

class SeeAllViewModel(
    private val repository: MediaRepository,
    private val category: FeedCategory
) : ViewModel() {
    private val _uiState = MutableStateFlow(SeeAllUiState(category = category))
    val uiState: StateFlow<SeeAllUiState> = _uiState.asStateFlow()

    init {
        loadPage(1, reset = true)
    }

    fun retry() = loadPage(1, reset = true)

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || current.page >= current.totalPages) return
        loadPage(current.page + 1, reset = false)
    }

    private fun loadPage(targetPage: Int, reset: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = reset,
                    isLoadingMore = !reset,
                    error = null
                )
            }
            try {
                val (newItems, totalPages) = repository.getCategoryPage(category, targetPage)
                _uiState.update { state ->
                    val merged = if (reset) newItems else (state.items + newItems).distinctBy { it.id }
                    state.copy(
                        items = merged,
                        page = targetPage,
                        totalPages = totalPages,
                        isLoading = false,
                        isLoadingMore = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        error = "Failed to load ${category.title}. Please try again."
                    )
                }
            }
        }
    }
}

// ---- Search ----
enum class SearchFilter(val label: String, val mediaType: MediaType?) {
    ALL("All", null),
    MOVIES("Movies", MediaType.MOVIE),
    WEB_SERIES("Web Series", MediaType.WEB_SERIES)
}

enum class SearchSort(val label: String) {
    RELEVANCE("Popularity"),
    RATING("Rating"),
    YEAR("Newest")
}

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val sort: SearchSort = SearchSort.RELEVANCE,
    val results: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: MediaRepository,
    private val preferences: UserPreferencesDataStore
) : ViewModel() {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<String>> = preferences.recentSearches
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val queryFlow = MutableStateFlow("")

    init {
        viewModelScope.launch {
            queryFlow
                .debounce(400)
                .distinctUntilChanged()
                .collectLatest { q ->
                    if (q.trim().length >= 2) {
                        performSearch(q.trim())
                    } else {
                        _uiState.update { it.copy(results = emptyList(), isLoading = false, error = null) }
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        queryFlow.value = newQuery
    }

    fun submitSearch(query: String) {
        val cleaned = query.trim()
        _uiState.update { it.copy(query = cleaned) }
        queryFlow.value = cleaned
        if (cleaned.length >= 2) {
            viewModelScope.launch {
                preferences.addRecentSearch(cleaned)
                performSearch(cleaned)
            }
        }
    }

    fun onFilterSelected(filter: SearchFilter) {
        _uiState.update { it.copy(filter = filter) }
        val q = _uiState.value.query.trim()
        if (q.length >= 2) {
            viewModelScope.launch { performSearch(q) }
        }
    }

    fun onSortSelected(sort: SearchSort) {
        _uiState.update { state ->
            state.copy(sort = sort, results = sortResults(state.results, sort))
        }
    }

    fun removeRecentSearch(query: String) {
        viewModelScope.launch { preferences.removeRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { preferences.clearRecentSearches() }
    }

    private suspend fun performSearch(query: String) {
        _uiState.update { it.copy(isLoading = true, error = null) }
        try {
            val raw = repository.search(query, _uiState.value.filter.mediaType)
            val sorted = sortResults(raw, _uiState.value.sort)
            preferences.addRecentSearch(query)
            _uiState.update { it.copy(results = sorted, isLoading = false) }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    error = "Search failed. Please check your connection and retry."
                )
            }
        }
    }

    private fun sortResults(items: List<MediaItem>, sort: SearchSort): List<MediaItem> = when (sort) {
        SearchSort.RELEVANCE -> items.sortedByDescending { it.popularity }
        SearchSort.RATING -> items.sortedByDescending { it.rating }
        SearchSort.YEAR -> items.sortedByDescending { it.releaseYear.toIntOrNull() ?: 0 }
    }
}

// ---- Library ----
class LibraryViewModel(repository: MediaRepository) : ViewModel() {
    val watchlist: StateFlow<List<LibraryEntity>> = repository.observeWatchlist()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<LibraryEntity>> = repository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

// ---- Details ----
data class DetailsUiState(
    val isLoading: Boolean = true,
    val details: MediaDetails? = null,
    val error: String? = null
)

class DetailsViewModel(
    private val repository: MediaRepository,
    private val mediaType: MediaType,
    private val mediaId: Int
) : ViewModel() {
    private val _uiState = MutableStateFlow(DetailsUiState())
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    val libraryState: StateFlow<LibraryEntity?> = repository.observeLibraryItem(mediaId, mediaType)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        loadDetails()
    }

    fun loadDetails() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                val details = repository.getDetails(mediaType, mediaId)
                _uiState.update { it.copy(isLoading = false, details = details) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Unable to load details right now. Please try again."
                    )
                }
            }
        }
    }

    fun toggleWatchlist() {
        val details = _uiState.value.details ?: return
        viewModelScope.launch { repository.toggleWatchlist(details.toMediaItem()) }
    }

    fun toggleFavorite() {
        val details = _uiState.value.details ?: return
        viewModelScope.launch { repository.toggleFavorite(details.toMediaItem()) }
    }
}

// ---- Factory ----
class NeonViewModelFactory(
    private val repository: MediaRepository,
    private val preferences: UserPreferencesDataStore
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(repository) as T
        modelClass.isAssignableFrom(SearchViewModel::class.java) -> SearchViewModel(repository, preferences) as T
        modelClass.isAssignableFrom(LibraryViewModel::class.java) -> LibraryViewModel(repository) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
