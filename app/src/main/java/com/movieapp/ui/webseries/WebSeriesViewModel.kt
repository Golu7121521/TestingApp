package com.movieapp.ui.webseries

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

enum class WebSeriesCategoryTab(val label: String) {
    TRENDING("Trending"),
    POPULAR("Popular"),
    TOP_RATED("Top Rated")
}

data class WebSeriesUiState(
    val selectedCategory: WebSeriesCategoryTab = WebSeriesCategoryTab.TRENDING,
    val selectedGenreId: Int? = null,
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

class WebSeriesViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(WebSeriesUiState())
    val uiState: StateFlow<WebSeriesUiState> = _uiState.asStateFlow()

    // Strictly Web Series genres (Talk, News, Reality, Soap permanently excluded)
    val webSeriesGenres: List<Genre> = listOf(
        Genre(-1, "All"),
        Genre(10759, "Action & Adventure"),
        Genre(16, "Animation"),
        Genre(35, "Comedy"),
        Genre(80, "Crime"),
        Genre(99, "Documentary"),
        Genre(18, "Drama"),
        Genre(9648, "Mystery"),
        Genre(10765, "Sci-Fi & Fantasy")
    )

    init {
        loadSeries(reset = true)
    }

    fun selectCategory(category: WebSeriesCategoryTab) {
        if (_uiState.value.selectedCategory == category && _uiState.value.selectedGenreId == null) return
        _uiState.update { it.copy(selectedCategory = category, selectedGenreId = null) }
        loadSeries(reset = true)
    }

    fun selectGenre(genreId: Int?) {
        val normalized = if (genreId == -1) null else genreId
        if (_uiState.value.selectedGenreId == normalized) return
        _uiState.update { it.copy(selectedGenreId = normalized) }
        loadSeries(reset = true)
    }

    fun refresh() {
        loadSeries(reset = true, isRefresh = true)
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || current.page >= current.totalPages) return
        loadSeries(reset = false)
    }

    private fun loadSeries(reset: Boolean, isRefresh: Boolean = false) {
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
                    val sortBy = if (state.selectedCategory == WebSeriesCategoryTab.TOP_RATED) {
                        "vote_average.desc"
                    } else {
                        "popularity.desc"
                    }
                    repository.discoverWebSeries(
                        sortBy = sortBy,
                        genreId = state.selectedGenreId,
                        page = nextPage
                    )
                } else {
                    when (state.selectedCategory) {
                        WebSeriesCategoryTab.TRENDING -> repository.getTrendingWebSeries(nextPage)
                        WebSeriesCategoryTab.POPULAR -> repository.getPopularWebSeries(nextPage)
                        WebSeriesCategoryTab.TOP_RATED -> repository.getTopRatedWebSeries(nextPage)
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
                        errorMessage = e.localizedMessage ?: "Failed to load web series."
                    )
                }
            }
        }
    }
}
