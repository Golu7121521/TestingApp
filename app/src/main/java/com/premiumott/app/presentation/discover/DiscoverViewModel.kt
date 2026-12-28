package com.premiumott.app.presentation.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.core.AppResult
import com.premiumott.app.core.Constants
import com.premiumott.app.domain.model.CatalogDescriptor
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.repository.CatalogRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val catalogs: List<CatalogDescriptor> = emptyList(),
    val selectedType: String = "movie",
    val selectedCatalog: CatalogDescriptor? = null,
    val selectedGenre: String? = null,
    val items: List<MediaItem> = emptyList(),
    val canLoadMore: Boolean = false,
    val errorMessage: String? = null
)

class DiscoverViewModel(
    private val catalogRepository: CatalogRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    init {
        loadCatalogs()
    }

    fun loadCatalogs(initialGenre: String? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val catalogs = catalogRepository.getAvailableCatalogs()
            val chosenType = _uiState.value.selectedType
            val matching = catalogs.filter { it.type.equals(chosenType, ignoreCase = true) }
                .ifEmpty { catalogs }
            val chosenCatalog = matching.firstOrNull()
            _uiState.update {
                it.copy(
                    catalogs = catalogs,
                    selectedCatalog = chosenCatalog,
                    selectedGenre = initialGenre ?: it.selectedGenre
                )
            }
            if (chosenCatalog != null) {
                fetchPage(chosenCatalog, genre = initialGenre ?: _uiState.value.selectedGenre, append = false)
            } else {
                _uiState.update { it.copy(isLoading = false, items = emptyList()) }
            }
        }
    }

    fun selectType(type: String) {
        val catalogs = _uiState.value.catalogs
        val matching = catalogs.filter { it.type.equals(type, ignoreCase = true) }
        val first = matching.firstOrNull()
        _uiState.update {
            it.copy(
                selectedType = type,
                selectedCatalog = first,
                selectedGenre = null
            )
        }
        if (first != null) {
            fetchPage(first, genre = null, append = false)
        } else {
            _uiState.update { it.copy(items = emptyList(), isLoading = false) }
        }
    }

    fun selectCatalog(descriptor: CatalogDescriptor) {
        _uiState.update { it.copy(selectedCatalog = descriptor, selectedGenre = null) }
        fetchPage(descriptor, genre = null, append = false)
    }

    fun selectGenre(genre: String?) {
        val cat = _uiState.value.selectedCatalog ?: return
        _uiState.update { it.copy(selectedGenre = genre) }
        fetchPage(cat, genre = genre, append = false)
    }

    fun loadMore() {
        val state = _uiState.value
        val cat = state.selectedCatalog ?: return
        if (state.isLoadingMore || !state.canLoadMore) return
        fetchPage(cat, genre = state.selectedGenre, append = true)
    }

    private fun fetchPage(descriptor: CatalogDescriptor, genre: String?, append: Boolean) {
        viewModelScope.launch {
            val skip = if (append) _uiState.value.items.size else 0
            _uiState.update {
                if (append) it.copy(isLoadingMore = true) else it.copy(isLoading = true, errorMessage = null)
            }
            when (val result = catalogRepository.loadCatalogPage(descriptor, genre = genre, skip = skip)) {
                is AppResult.Success -> {
                    val newItems = result.data
                    _uiState.update { state ->
                        val merged = if (append) (state.items + newItems).distinctBy { it.id } else newItems
                        state.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            items = merged,
                            canLoadMore = descriptor.supportsSkip && newItems.size >= 15,
                            errorMessage = null
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun availableGenres(): List<String> {
        val fromCat = _uiState.value.selectedCatalog?.genres.orEmpty()
        return fromCat.ifEmpty { Constants.POPULAR_GENRES }
    }
}
