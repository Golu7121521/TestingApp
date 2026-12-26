package com.movieapp.ui.movies

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movieapp.domain.model.Genre
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MovieCategoryTab(val label: String) {
    POPULAR("Popular"),
    NOW_PLAYING("Now Playing"),
    TOP_RATED("Top Rated"),
    UPCOMING("Upcoming")
}

data class MoviesUiState(
    val selectedCategory: MovieCategoryTab = MovieCategoryTab.POPULAR,
    val selectedGenreId: Int? = null,
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

class MoviesViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MoviesUiState())
    val uiState: StateFlow<MoviesUiState> = _uiState.asStateFlow()

    val movieGenres: List<Genre> = listOf(
        Genre(-1, "All"),
        Genre(28, "Action"),
        Genre(12, "Adventure"),
        Genre(16, "Animation"),
        Genre(35, "Comedy"),
        Genre(80, "Crime"),
        Genre(18, "Drama"),
        Genre(27, "Horror"),
        Genre(9648, "Mystery"),
        Genre(10749, "Romance"),
        Genre(878, "Sci-Fi"),
        Genre(53, "Thriller")
    )

    init {
        loadMovies(reset = true)
    }

    fun selectCategory(category: MovieCategoryTab) {
        if (_uiState.value.selectedCategory == category && _uiState.value.selectedGenreId == null) return
        _uiState.update { it.copy(selectedCategory = category, selectedGenreId = null) }
        loadMovies(reset = true)
    }

    fun selectGenre(genreId: Int?) {
        val normalized = if (genreId == -1) null else genreId
        if (_uiState.value.selectedGenreId == normalized) return
        _uiState.update { it.copy(selectedGenreId = normalized) }
        loadMovies(reset = true)
    }

    fun refresh() {
        loadMovies(reset = true, isRefresh = true)
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || current.page >= current.totalPages) return
        loadMovies(reset = false)
    }

    private fun loadMovies(reset: Boolean, isRefresh: Boolean = false) {
        viewModelScope.launch {
            val nextPage = if (reset) 1 else _uiState.value.page + 1
            _uiState.update {
                when {
                    isRefresh -> it.copy(isRefreshing = true, errorMessage = null)
                    reset -> it.copy(isLoading = true, errorMessage = null, items = emptyList())
                    else -> it.copy(isLoadingMore = true)
                }
            }

            try {
                val state = _uiState.value
                val result = if (state.selectedGenreId != null) {
                    repository.discoverMoviesByGenre(state.selectedGenreId, nextPage)
                } else {
                    when (state.selectedCategory) {
                        MovieCategoryTab.POPULAR -> repository.getPopularMovies(nextPage)
                        MovieCategoryTab.NOW_PLAYING -> repository.getNowPlayingMovies(nextPage)
                        MovieCategoryTab.TOP_RATED -> repository.getTopRatedMovies(nextPage)
                        MovieCategoryTab.UPCOMING -> repository.getUpcomingMovies(nextPage)
                    }
                }

                _uiState.update { current ->
                    val merged = if (reset) {
                        result.items
                    } else {
                        (current.items + result.items).distinctBy { it.id }
                    }
                    current.copy(
                        items = merged,
                        page = result.page,
                        totalPages = result.totalPages,
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        isLoadingMore = false,
                        errorMessage = e.localizedMessage ?: "Failed to load movies."
                    )
                }
            }
        }
    }
}
