package com.neonreel.app.ui.screens.category

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.neonreel.app.data.repository.MediaRepository
import com.neonreel.app.domain.model.AppResult
import com.neonreel.app.domain.model.HomeCategory
import com.neonreel.app.domain.model.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryListUiState(
    val category: HomeCategory,
    val items: List<MediaItem> = emptyList(),
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    val errorMessage: String? = null,
    val isOffline: Boolean = false
) {
    val canLoadMore: Boolean get() = currentPage < totalPages && !isLoadingMore && !isLoading
}

class CategoryListViewModel(
    private val category: HomeCategory,
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoryListUiState(category = category))
    val uiState: StateFlow<CategoryListUiState> = _uiState.asStateFlow()

    init {
        loadNextPage(reset = true)
    }

    fun loadNextPage(reset: Boolean = false) {
        val state = _uiState.value
        if (!reset && (!state.canLoadMore)) return

        val nextPage = if (reset) 1 else state.currentPage + 1
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = reset,
                    isLoadingMore = !reset,
                    errorMessage = null
                )
            }
            when (val result = repository.loadCategoryPage(category, nextPage)) {
                is AppResult.Success -> {
                    _uiState.update { current ->
                        val merged = if (reset) {
                            result.data.items
                        } else {
                            (current.items + result.data.items).distinctBy { "${it.mediaType.routeValue}_${it.id}" }
                        }
                        current.copy(
                            items = merged,
                            isLoading = false,
                            isLoadingMore = false,
                            currentPage = result.data.page,
                            totalPages = result.data.totalPages,
                            errorMessage = null,
                            isOffline = false
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = result.message,
                            isOffline = result.isOffline
                        )
                    }
                }
            }
        }
    }

    companion object {
        fun factory(category: HomeCategory, repository: MediaRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CategoryListViewModel(category, repository) as T
            }
    }
}
