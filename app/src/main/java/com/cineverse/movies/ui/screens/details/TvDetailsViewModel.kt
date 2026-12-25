package com.cineverse.movies.ui.screens.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cineverse.movies.data.model.MediaCardItem
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.data.model.SeasonDetailDto
import com.cineverse.movies.data.repository.CineVerseRepository
import com.cineverse.movies.data.repository.ResultState
import com.cineverse.movies.data.repository.TvFullDetails
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TvDetailsViewModel(
    private val tvId: Int,
    private val repository: CineVerseRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ResultState<TvFullDetails>>(ResultState.Loading)
    val uiState: StateFlow<ResultState<TvFullDetails>> = _uiState.asStateFlow()

    private val _selectedSeasonNumber = MutableStateFlow<Int?>(null)
    val selectedSeasonNumber: StateFlow<Int?> = _selectedSeasonNumber.asStateFlow()

    private val _seasonState = MutableStateFlow<ResultState<SeasonDetailDto>>(ResultState.Loading)
    val seasonState: StateFlow<ResultState<SeasonDetailDto>> = _seasonState.asStateFlow()

    val isFavorite: StateFlow<Boolean> = repository
        .observeIsFavorite(MediaType.TV, tvId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadDetails()
    }

    fun loadDetails() {
        viewModelScope.launch {
            _uiState.value = ResultState.Loading
            repository.getTvFullDetails(tvId)
                .onSuccess { full ->
                    _uiState.value = ResultState.Success(full)
                    val firstSeason = full.details.seasons
                        .firstOrNull { it.seasonNumber > 0 }
                        ?: full.details.seasons.firstOrNull()
                    if (firstSeason != null) {
                        selectSeason(firstSeason.seasonNumber)
                    }
                }
                .onFailure { err ->
                    _uiState.value = ResultState.Error(err.message ?: "Unable to load TV series details.")
                }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        if (_selectedSeasonNumber.value == seasonNumber && _seasonState.value is ResultState.Success) return
        _selectedSeasonNumber.value = seasonNumber
        viewModelScope.launch {
            _seasonState.value = ResultState.Loading
            repository.getTvSeasonDetails(tvId, seasonNumber)
                .onSuccess { _seasonState.value = ResultState.Success(it) }
                .onFailure { err ->
                    _seasonState.value = ResultState.Error(err.message ?: "Unable to load episodes.")
                }
        }
    }

    fun toggleFavorite() {
        val current = (_uiState.value as? ResultState.Success)?.data?.details ?: return
        viewModelScope.launch {
            val card = MediaCardItem(
                id = current.id,
                title = current.name,
                posterPath = current.posterPath,
                backdropPath = current.backdropPath,
                releaseYear = current.firstAirDate?.take(4).orEmpty().ifBlank { "TBA" },
                rating = current.voteAverage,
                mediaType = MediaType.TV,
                overview = current.overview.orEmpty()
            )
            repository.toggleFavorite(card, isFavorite.value)
        }
    }

    companion object {
        fun factory(tvId: Int, repository: CineVerseRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return TvDetailsViewModel(tvId, repository) as T
                }
            }
    }
}
