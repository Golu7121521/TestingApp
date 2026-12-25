package com.cineverse.movies.ui.screens.movies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.model.GenreDto
import com.cineverse.movies.data.model.MovieDto
import com.cineverse.movies.data.repository.CineVerseRepository
import com.cineverse.movies.data.repository.MovieCategory
import com.cineverse.movies.data.repository.MovieSortOption
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MoviesUiState(
    val selectedCategory: MovieCategory = MovieCategory.POPULAR,
    val selectedGenreId: Int? = null,
    val selectedSort: MovieSortOption = MovieSortOption.DEFAULT,
    val genres: List<GenreDto> = emptyList(),
    val movies: List<MovieDto> = emptyList(),
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

class MoviesViewModel(
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MoviesUiState())
    val uiState: StateFlow<MoviesUiState> = _uiState.asStateFlow()

    init {
        loadGenres()
        loadMovies(reset = true)
    }

    private fun loadGenres() {
        viewModelScope.launch {
            repository.getMovieGenres().onSuccess { genres ->
                _uiState.update { it.copy(genres = genres) }
            }
        }
    }

    fun selectCategory(category: MovieCategory) {
        if (_uiState.value.selectedCategory == category &&
            _uiState.value.selectedGenreId == null &&
            _uiState.value.selectedSort == MovieSortOption.DEFAULT
        ) return
        _uiState.update {
            it.copy(
                selectedCategory = category,
                selectedGenreId = null,
                selectedSort = MovieSortOption.DEFAULT
            )
        }
        loadMovies(reset = true)
    }

    fun selectGenre(genreId: Int?) {
        if (_uiState.value.selectedGenreId == genreId) return
        _uiState.update { it.copy(selectedGenreId = genreId) }
        loadMovies(reset = true)
    }

    fun selectSort(sortOption: MovieSortOption) {
        if (_uiState.value.selectedSort == sortOption) return
        _uiState.update { it.copy(selectedSort = sortOption) }
        loadMovies(reset = true)
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || state.currentPage >= state.totalPages) return
        loadMovies(reset = false)
    }

    fun retry() {
        loadMovies(reset = _uiState.value.movies.isEmpty())
    }

    private fun loadMovies(reset: Boolean) {
        val state = _uiState.value
        val nextPage = if (reset) 1 else state.currentPage + 1

        viewModelScope.launch {
            _uiState.update {
                if (reset) {
                    it.copy(isLoading = true, errorMessage = null, movies = emptyList(), currentPage = 1)
                } else {
                    it.copy(isLoadingMore = true, errorMessage = null)
                }
            }

            repository.getMovies(
                category = _uiState.value.selectedCategory,
                genreId = _uiState.value.selectedGenreId,
                sortOption = _uiState.value.selectedSort,
                page = nextPage
            ).onSuccess { response ->
                _uiState.update { current ->
                    val merged = if (reset) {
                        response.results
                    } else {
                        (current.movies + response.results).distinctBy { it.id }
                    }
                    current.copy(
                        movies = merged,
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
                        errorMessage = err.message ?: "Unable to load movies."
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
                    return MoviesViewModel(repository) as T
                }
            }
    }
}
