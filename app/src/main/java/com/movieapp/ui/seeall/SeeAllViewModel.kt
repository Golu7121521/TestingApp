package com.movieapp.ui.seeall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.repository.MediaRepository
import com.movieapp.navigation.SeeAllCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SeeAllUiState(
    val title: String = "",
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null
)

class SeeAllViewModel(
    private val repository: MediaRepository,
    private val category: SeeAllCategory?,
    private val genreId: Int?,
    private val genreName: String?
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SeeAllUiState(
            title = category?.title ?: genreName.orEmpty().ifBlank { "Explore" }
        )
    )
    val uiState: StateFlow<SeeAllUiState> = _uiState.asStateFlow()

    init {
        load(reset = true)
    }

    fun retry() = load(reset = true)

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || current.page >= current.totalPages) return
        load(reset = false)
    }

    private fun load(reset: Boolean) {
        viewModelScope.launch {
            val nextPage = if (reset) 1 else _uiState.value.page + 1
            _uiState.update {
                if (reset) it.copy(isLoading = true, errorMessage = null, items = emptyList())
                else it.copy(isLoadingMore = true)
            }
            try {
                val result = when {
                    genreId != null -> repository.discoverMoviesByGenre(genreId, nextPage)
                    category == SeeAllCategory.TRENDING_MOVIES -> repository.getTrendingMovies(nextPage)
                    category == SeeAllCategory.TRENDING_WEB_SERIES -> repository.getTrendingWebSeries(nextPage)
                    category == SeeAllCategory.POPULAR_MOVIES -> repository.getPopularMovies(nextPage)
                    category == SeeAllCategory.TOP_RATED_WEB_SERIES -> repository.getTopRatedWebSeries(nextPage)
                    category == SeeAllCategory.NOW_PLAYING_MOVIES -> repository.getNowPlayingMovies(nextPage)
                    category == SeeAllCategory.UPCOMING_MOVIES -> repository.getUpcomingMovies(nextPage)
                    else -> repository.getPopularMovies(nextPage)
                }

                _uiState.update { current ->
                    val merged = if (reset) {
                        result.items
                    } else {
                        (current.items + result.items).distinctBy { "${it.mediaType}_${it.id}" }
                    }
                    current.copy(
                        items = merged,
                        page = result.page,
                        totalPages = result.totalPages,
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = e.localizedMessage ?: "Failed to load titles."
                    )
                }
            }
        }
    }
}
