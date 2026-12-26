package com.movieapp.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.model.RecentSearch
import com.movieapp.domain.repository.MediaRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchFilterTab(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    WEB_SERIES("Web Series")
}

data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilterTab = SearchFilterTab.ALL,
    val movieResults: List<MediaItem> = emptyList(),
    val webSeriesResults: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false
) {
    val displayedResults: List<MediaItem>
        get() = when (selectedFilter) {
            SearchFilterTab.ALL -> {
                // Interleave movies and web series by relevance order
                buildList {
                    val maxLen = maxOf(movieResults.size, webSeriesResults.size)
                    for (i in 0 until maxLen) {
                        if (i < movieResults.size) add(movieResults[i])
                        if (i < webSeriesResults.size) add(webSeriesResults[i])
                    }
                }
            }
            SearchFilterTab.MOVIES -> movieResults
            SearchFilterTab.WEB_SERIES -> webSeriesResults
        }
}

class SearchViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<RecentSearch>> = repository.observeRecentSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, errorMessage = null) }
        searchJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    movieResults = emptyList(),
                    webSeriesResults = emptyList(),
                    isLoading = false,
                    hasSearched = false,
                    errorMessage = null
                )
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(400L)
            executeSearch(trimmed, saveToHistory = false)
        }
    }

    fun onSubmitSearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isEmpty()) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(trimmed, saveToHistory = true)
        }
    }

    fun onRecentSearchClick(query: String) {
        _uiState.update { it.copy(query = query, errorMessage = null) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(query, saveToHistory = true)
        }
    }

    fun onClearQuery() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                movieResults = emptyList(),
                webSeriesResults = emptyList(),
                isLoading = false,
                hasSearched = false,
                errorMessage = null
            )
        }
    }

    fun onFilterSelect(filter: SearchFilterTab) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun onDeleteRecentSearch(query: String) {
        viewModelScope.launch {
            repository.deleteRecentSearch(query)
        }
    }

    fun onClearAllRecentSearches() {
        viewModelScope.launch {
            repository.clearRecentSearches()
        }
    }

    fun saveCurrentQueryOnResultClick() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch {
                repository.saveRecentSearch(trimmed)
            }
        }
    }

    fun retry() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch {
                executeSearch(trimmed, saveToHistory = false)
            }
        }
    }

    private suspend fun executeSearch(query: String, saveToHistory: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        try {
            val moviesDef = viewModelScope.async { repository.searchMovies(query, 1) }
            val seriesDef = viewModelScope.async { repository.searchWebSeries(query, 1) }

            val movies = moviesDef.await().items
            val series = seriesDef.await().items

            if (saveToHistory) {
                repository.saveRecentSearch(query)
            }

            _uiState.update {
                it.copy(
                    movieResults = movies,
                    webSeriesResults = series,
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = null
                )
            }
        } catch (e: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = e.localizedMessage ?: "Search failed. Please try again."
                )
            }
        }
    }
}
