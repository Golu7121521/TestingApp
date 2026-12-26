package com.neonreel.app.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonreel.app.data.local.UserPreferencesRepository
import com.neonreel.app.data.repository.MediaRepository
import com.neonreel.app.domain.model.AppResult
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.SearchFilter
import com.neonreel.app.domain.model.SearchSort
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.ALL,
    val sort: SearchSort = SearchSort.RELEVANCE,
    val results: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
    val isOffline: Boolean = false
)

class SearchViewModel(
    private val repository: MediaRepository,
    private val prefs: UserPreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<String>> = prefs.recentSearches.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val suggestedTerms: List<String> = listOf(
        "Sci-Fi", "Cyberpunk", "Thriller", "Action",
        "Mystery", "Fantasy", "Crime", "Animation"
    )

    private var rawResults: List<MediaItem> = emptyList()
    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, errorMessage = null) }
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            rawResults = emptyList()
            _uiState.update {
                it.copy(
                    results = emptyList(),
                    isLoading = false,
                    hasSearched = false,
                    errorMessage = null
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            delay(400)
            executeSearch(trimmed, _uiState.value.filter, saveRecent = false)
        }
    }

    fun submitSearch(queryOverride: String? = null) {
        val target = (queryOverride ?: _uiState.value.query).trim()
        if (queryOverride != null) {
            _uiState.update { it.copy(query = queryOverride) }
        }
        if (target.length < 2) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(target, _uiState.value.filter, saveRecent = true)
        }
    }

    fun onFilterSelected(filter: SearchFilter) {
        if (filter == _uiState.value.filter) return
        _uiState.update { it.copy(filter = filter) }
        val trimmed = _uiState.value.query.trim()
        if (trimmed.length >= 2) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                executeSearch(trimmed, filter, saveRecent = false)
            }
        }
    }

    fun onSortSelected(sort: SearchSort) {
        _uiState.update { it.copy(sort = sort, results = applySort(rawResults, sort)) }
    }

    fun clearQuery() {
        searchJob?.cancel()
        rawResults = emptyList()
        _uiState.update {
            it.copy(
                query = "",
                results = emptyList(),
                isLoading = false,
                hasSearched = false,
                errorMessage = null
            )
        }
    }

    fun removeRecentSearch(term: String) {
        viewModelScope.launch { prefs.removeRecentSearch(term) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { prefs.clearRecentSearches() }
    }

    private suspend fun executeSearch(query: String, filter: SearchFilter, saveRecent: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        if (saveRecent) {
            prefs.addRecentSearch(query)
        }
        when (val result = repository.searchMedia(query = query, filter = filter, page = 1)) {
            is AppResult.Success -> {
                rawResults = result.data.items
                if (result.data.items.isNotEmpty() && !saveRecent) {
                    prefs.addRecentSearch(query)
                }
                _uiState.update { state ->
                    state.copy(
                        results = applySort(rawResults, state.sort),
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = null,
                        isOffline = false
                    )
                }
            }
            is AppResult.Error -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = result.message,
                        isOffline = result.isOffline
                    )
                }
            }
        }
    }

    private fun applySort(items: List<MediaItem>, sort: SearchSort): List<MediaItem> = when (sort) {
        SearchSort.RELEVANCE -> items
        SearchSort.RATING -> items.sortedByDescending { it.voteAverage }
        SearchSort.NEWEST -> items.sortedByDescending { it.releaseDate.orEmpty() }
    }

    companion object {
        fun factory(
            repository: MediaRepository,
            prefs: UserPreferencesRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SearchViewModel(repository, prefs) as T
        }
    }
}
