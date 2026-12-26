package com.movieapp.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movieapp.domain.model.Genre
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.repository.MediaRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val heroItems: List<MediaItem> = emptyList(),
    val trendingMovies: List<MediaItem> = emptyList(),
    val trendingWebSeries: List<MediaItem> = emptyList(),
    val popularMovies: List<MediaItem> = emptyList(),
    val topRatedWebSeries: List<MediaItem> = emptyList(),
    val nowPlayingMovies: List<MediaItem> = emptyList(),
    val upcomingMovies: List<MediaItem> = emptyList(),
    val genreNameMap: Map<Int, String> = emptyMap(),
    val isFetchingTrailer: Boolean = false
)

sealed interface HomeEvent {
    data class OpenTrailer(val videoKey: String, val title: String) : HomeEvent
    data class ShowMessage(val message: String) : HomeEvent
}

class HomeViewModel(
    private val repository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HomeEvent>()
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    val quickGenres: List<Genre> = listOf(
        Genre(28, "Action"),
        Genre(878, "Sci-Fi"),
        Genre(53, "Thriller"),
        Genre(18, "Drama"),
        Genre(35, "Comedy"),
        Genre(80, "Crime"),
        Genre(27, "Horror"),
        Genre(16, "Animation")
    )

    init {
        loadHome(isRefresh = false)
    }

    fun loadHome(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (isRefresh) it.copy(isRefreshing = true, errorMessage = null)
                else it.copy(isLoading = true, errorMessage = null)
            }

            try {
                val trendingMoviesDef = async { repository.getTrendingMovies(1) }
                val trendingSeriesDef = async { repository.getTrendingWebSeries(1) }
                val popularMoviesDef = async { repository.getPopularMovies(1) }
                val topRatedSeriesDef = async { repository.getTopRatedWebSeries(1) }
                val nowPlayingDef = async { repository.getNowPlayingMovies(1) }
                val upcomingDef = async { repository.getUpcomingMovies(1) }
                val movieGenresDef = async { runCatching { repository.getMovieGenres() }.getOrDefault(emptyList()) }
                val seriesGenresDef = async { runCatching { repository.getWebSeriesGenres() }.getOrDefault(emptyList()) }

                val trendingMovies = trendingMoviesDef.await().items
                val trendingSeries = trendingSeriesDef.await().items
                val popularMovies = popularMoviesDef.await().items
                val topRatedSeries = topRatedSeriesDef.await().items
                val nowPlaying = nowPlayingDef.await().items
                val upcoming = upcomingDef.await().items

                val genreMap = buildMap {
                    movieGenresDef.await().forEach { put(it.id, it.name) }
                    seriesGenresDef.await().forEach { put(it.id, it.name) }
                }

                // Interleave top trending movies and web series for top 5 hero items
                val combinedHero = buildList {
                    val maxLen = maxOf(trendingMovies.size, trendingSeries.size)
                    for (i in 0 until maxLen) {
                        if (i < trendingMovies.size) add(trendingMovies[i])
                        if (i < trendingSeries.size) add(trendingSeries[i])
                        if (size >= 5) break
                    }
                }.take(5)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = null,
                        heroItems = combinedHero,
                        trendingMovies = trendingMovies,
                        trendingWebSeries = trendingSeries,
                        popularMovies = popularMovies,
                        topRatedWebSeries = topRatedSeries,
                        nowPlayingMovies = nowPlaying,
                        upcomingMovies = upcoming,
                        genreNameMap = genreMap
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = e.localizedMessage ?: "Unable to connect. Please check your internet connection."
                    )
                }
            }
        }
    }

    fun onWatchHeroTrailer(item: MediaItem) {
        if (_uiState.value.isFetchingTrailer) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFetchingTrailer = true) }
            try {
                val trailer = repository.getPrimaryTrailer(item.id, item.mediaType)
                if (trailer != null && trailer.key.isNotBlank()) {
                    _events.emit(HomeEvent.OpenTrailer(trailer.key, "${item.title} - ${trailer.name}"))
                } else {
                    _events.emit(HomeEvent.ShowMessage("No trailer available for ${item.title}"))
                }
            } catch (_: Exception) {
                _events.emit(HomeEvent.ShowMessage("Failed to load trailer. Please try again."))
            } finally {
                _uiState.update { it.copy(isFetchingTrailer = false) }
            }
        }
    }
}
