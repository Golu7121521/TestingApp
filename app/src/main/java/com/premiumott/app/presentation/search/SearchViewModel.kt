package com.premiumott.app.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.core.AppResult
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.repository.CatalogRepository
import com.premiumott.app.domain.repository.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val typeFilter: String? = null,
    val isLoading: Boolean = false,
    val results: List<MediaItem> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val suggestions: List<String> = listOf("Inception", "Interstellar", "Breaking Bad", "Stranger Things", "Dune", "Oppenheimer"),
    val hasSearched: Boolean = false,
    val errorMessage: String? = null
)

class SearchViewModel(
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val localState = MutableStateFlow(SearchUiState())
    private var searchJob: Job? = null

    val uiState: StateFlow<SearchUiState> = combine(
        localState,
        libraryRepository.observeSearchHistory()
    ) { state, history ->
        state.copy(recentSearches = history)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchUiState()
    )

    fun onQueryChange(newQuery: String) {
        localState.update { it.copy(query = newQuery) }
        searchJob?.cancel()
        if (newQuery.isBlank()) {
            localState.update { it.copy(results = emptyList(), hasSearched = false, isLoading = false) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(450L)
            executeSearch(newQuery, saveHistory = false)
        }
    }

    fun submitSearch(query: String = localState.value.query) {
        val clean = query.trim()
        if (clean.isBlank()) return
        localState.update { it.copy(query = clean) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            executeSearch(clean, saveHistory = true)
        }
    }

    fun setTypeFilter(type: String?) {
        localState.update { it.copy(typeFilter = type) }
        if (localState.value.query.isNotBlank()) {
            submitSearch(localState.value.query)
        }
    }

    fun deleteHistoryItem(query: String) {
        viewModelScope.launch { libraryRepository.deleteSearchQuery(query) }
    }

    fun clearHistory() {
        viewModelScope.launch { libraryRepository.clearSearchHistory() }
    }

    private suspend fun executeSearch(query: String, saveHistory: Boolean) {
        localState.update { it.copy(isLoading = true, errorMessage = null) }
        if (saveHistory) {
            libraryRepository.saveSearchQuery(query)
        }
        when (val result = catalogRepository.searchCatalogs(query, localState.value.typeFilter)) {
            is AppResult.Success -> {
                localState.update {
                    it.copy(
                        isLoading = false,
                        results = result.data,
                        hasSearched = true,
                        errorMessage = null
                    )
                }
            }
            is AppResult.Error -> {
                localState.update {
                    it.copy(
                        isLoading = false,
                        hasSearched = true,
                        errorMessage = result.message
                    )
                }
            }
        }
    }
}
