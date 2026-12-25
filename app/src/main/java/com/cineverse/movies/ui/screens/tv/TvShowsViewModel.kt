package com.cineverse.movies.ui.screens.tv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.model.GenreDto
import com.cineverse.movies.data.model.TvShowDto
import com.cineverse.movies.data.repository.CineVerseRepository
import com.cineverse.movies.data.repository.TvCategory
import com.cineverse.movies.data.repository.TvSortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TvShowsUiState(
    val selectedCategory: TvCategory = TvCategory.POPULAR,
    val selectedGenreId: Int? = null,
    val selectedSort: TvSortOption = TvSortOption.DEFAULT,
    val genres: List<GenreDto> = emptyList(),
    val shows: List<TvShowDto> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

class TvShowsViewModel(
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TvShowsUiState())
    val uiState: StateFlow<TvShowsUiState> = _uiState.asStateFlow()

    init {
        loadGenres()
        loadShows(reset = true)
    }

    private fun loadGenres() {
        viewModelScope.launch {
            repository.getTvGenres().onSuccess { genres ->
                _uiState.update { it.copy(genres = genres) }
            }
        }
    }

    fun selectCategory(category: TvCategory) {
        if (_uiState.value.selectedCategory == category &&
            _uiState.value.selectedGenreId == null &&
            _uiState.value.selectedSort == TvSortOption.DEFAULT
        ) return
        _uiState.update {
            it.copy(
                selectedCategory = category,
                selectedGenreId = null,
                selectedSort = TvSortOption.DEFAULT
            )
        }
        loadShows(reset = true)
    }

    fun selectGenre(genreId: Int?) {
        if (_uiState.value.selectedGenreId == genreId) return
        _uiState.update { it.copy(selectedGenreId = genreId) }
        loadShows(reset = true)
    }

    fun selectSort(sortOption: TvSortOption) {
        if (_uiState.value.selectedSort == sortOption) return
        _uiState.update { it.copy(selectedSort = sortOption) }
        loadShows(reset = true)
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || state.currentPage >= state.totalPages) return
        loadShows(reset = false)
    }

    fun retry() {
        loadShows(reset = _uiState.value.shows.isEmpty())
    }

    private fun loadShows(reset: Boolean) {
        val state = _uiState.value
        val nextPage = if (reset) 1 else state.currentPage + 1

        viewModelScope.launch {
            _uiState.update {
                if (reset) {
                    it.copy(isLoading = true, errorMessage = null, shows = emptyList(), currentPage = 1)
                } else {
                    it.copy(isLoadingMore = true, errorMessage = null)
                }
            }

            repository.getTvShows(
                category = _uiState.value.selectedCategory,
                genreId = _uiState.value.selectedGenreId,
                sortOption = _uiState.value.selectedSort,
                page = nextPage
            ).onSuccess { response ->
                _uiState.update { current ->
                    val merged = if (reset) {
                        response.results
                    } else {
                        (current.shows + response.results).distinctBy { it.id }
                    }
                    current.copy(
                        shows = merged,
                        currentPage = response.page,
                        totalPages = response.totalPages.coerceAtLeast(1),
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Unable to load TV series."
                    )
                }
            }
        }
    }

    companion object {
        fun factory(repository: CineVerseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TvShowsViewModel(repository) as T
                }
            }
    }
}
