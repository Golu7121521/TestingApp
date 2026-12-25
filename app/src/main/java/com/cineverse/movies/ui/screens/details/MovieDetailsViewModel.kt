package com.cineverse.movies.ui.screens.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.model.MediaCardItem
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.data.repository.CineVerseRepository
import com.cineverse.movies.data.repository.MovieFullDetails
import com.cineverse.movies.data.repository.ResultState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MovieDetailsViewModel(
    private val movieId: Int,
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultState<MovieFullDetails>>(ResultState.Loading)
    val uiState: StateFlow<ResultState<MovieFullDetails>> = _uiState.asStateFlow()

    val isFavorite: StateFlow<Boolean> = repository
        .observeIsFavorite(MediaType.MOVIE, movieId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadDetails()
    }

    fun loadDetails() {
        viewModelScope.launch {
            _uiState.value = ResultState.Loading
            repository.getMovieFullDetails(movieId)
                .onSuccess { _uiState.value = ResultState.Success(it) }
                .onFailure { err ->
                    _uiState.value = ResultState.Error(err.message ?: "Unable to load movie details.")
                }
        }
    }

    fun toggleFavorite() {
        val current = (_uiState.value as? ResultState.Success)?.data?.details ?: return
        viewModelScope.launch {
            val card = MediaCardItem(
                id = current.id,
                title = current.title,
                posterPath = current.posterPath,
                backdropPath = current.backdropPath,
                releaseYear = current.releaseDate?.take(4).orEmpty().ifBlank { "TBA" },
                rating = current.voteAverage,
                mediaType = MediaType.MOVIE,
                overview = current.overview.orEmpty()
            )
            repository.toggleFavorite(card, isFavorite.value)
        }
    }

    companion object {
        fun factory(movieId: Int, repository: CineVerseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MovieDetailsViewModel(movieId, repository) as T
                }
            }
    }
}
