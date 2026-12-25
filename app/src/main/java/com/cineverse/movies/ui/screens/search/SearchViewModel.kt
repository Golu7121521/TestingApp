package com.cineverse.movies.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.local.SearchHistoryEntity
import com.cineverse.movies.data.model.MediaCardItem
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.data.repository.CineVerseRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    TV("TV Shows")
}

data class SearchUiState(
    val query: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val results: List<MediaCardItem> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null
) {
    val filteredResults: List<MediaCardItem>
        get() = when (selectedFilter) {
            SearchFilter.ALL -> results
            SearchFilter.MOVIES -> results.filter { it.mediaType == MediaType.MOVIE }
            SearchFilter.TV -> results.filter { it.mediaType == MediaType.TV }
        }
}

class SearchViewModel(
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<SearchHistoryEntity>> = repository
        .observeRecentSearches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var searchJob: Job? = null

    init {
        loadSuggestions()
    }

    private fun loadSuggestions() {
        viewModelScope.launch {
            repository.getSearchSuggestions().onSuccess { list ->
                _uiState.update { it.copy(suggestions = list) }
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, errorMessage = null) }
        searchJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(results = emptyList(), isLoading = false, hasSearched = false, errorMessage = null)
            }
            return
        }

        searchJob = viewModelScope.launch {
            delay(400L)
            executeSearch(trimmed, saveToHistory = false)
        }
    }

    fun submitSearch(query: String = _uiState.value.query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        searchJob?.cancel()
        _uiState.update { it.copy(query = trimmed) }
        searchJob = viewModelScope.launch {
            executeSearch(trimmed, saveToHistory = true)
        }
    }

    fun selectFilter(filter: SearchFilter) {
        _uiState.update { it.copy(selectedFilter = filter) }
    }

    fun onResultClicked() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { repository.saveSearchQuery(trimmed) }
        }
    }

    fun deleteHistoryItem(query: String) {
        viewModelScope.launch { repository.deleteSearchQuery(query) }
    }

    fun clearHistory() {
        viewModelScope.launch { repository.clearSearchHistory() }
    }

    private suspend fun executeSearch(query: String, saveToHistory: Boolean) {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        if (saveToHistory) {
            repository.saveSearchQuery(query)
        }
        repository.searchMoviesAndTv(query)
            .onSuccess { items ->
                _uiState.update {
                    it.copy(
                        results = items,
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = null
                    )
                }
            }
            .onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = err.message ?: "Search failed. Please try again."
                    )
                }
            }
    }

    companion object {
        fun factory(repository: CineVerseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SearchViewModel(repository) as T
                }
            }
    }
}
