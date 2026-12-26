package com.movieapp.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.movieapp.domain.model.EpisodeItem
import com.movieapp.domain.model.MediaDetail
import com.movieapp.domain.model.MediaType
import com.movieapp.domain.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val detail: MediaDetail? = null,
    val selectedSeasonNumber: Int? = null,
    val episodes: List<EpisodeItem> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val episodesError: String? = null
)

class DetailViewModel(
    private val repository: MediaRepository,
    private val mediaId: Int,
    private val mediaType: MediaType
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    val isInWatchlist: StateFlow<Boolean> = repository.observeIsInWatchlist(mediaId, mediaType)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val detail = when (mediaType) {
                    MediaType.MOVIE -> repository.getMovieDetails(mediaId)
                    MediaType.WEB_SERIES -> repository.getWebSeriesDetails(mediaId)
                }

                // Prefer regular seasons (seasonNumber > 0); fallback to all seasons if only specials exist
                val regularSeasons = detail.seasons.filter { it.seasonNumber > 0 }
                val effectiveSeasons = regularSeasons.ifEmpty { detail.seasons }
                val firstSeasonNumber = effectiveSeasons.firstOrNull()?.seasonNumber

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = null,
                        detail = detail.copy(seasons = effectiveSeasons),
                        selectedSeasonNumber = firstSeasonNumber
                    )
                }

                if (mediaType == MediaType.WEB_SERIES && firstSeasonNumber != null) {
                    loadSeasonEpisodes(firstSeasonNumber)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "Failed to load details."
                    )
                }
            }
        }
    }

    fun selectSeason(seasonNumber: Int) {
        if (_uiState.value.selectedSeasonNumber == seasonNumber && _uiState.value.episodes.isNotEmpty()) return
        _uiState.update { it.copy(selectedSeasonNumber = seasonNumber) }
        loadSeasonEpisodes(seasonNumber)
    }

    private fun loadSeasonEpisodes(seasonNumber: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEpisodes = true, episodesError = null) }
            try {
                val episodes = repository.getWebSeriesSeasonEpisodes(mediaId, seasonNumber)
                _uiState.update {
                    it.copy(
                        episodes = episodes,
                        isLoadingEpisodes = false,
                        episodesError = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingEpisodes = false,
                        episodesError = e.localizedMessage ?: "Failed to load episodes."
                    )
                }
            }
        }
    }

    fun toggleWatchlist() {
        val currentDetail = _uiState.value.detail ?: return
        viewModelScope.launch {
            repository.toggleWatchlist(currentDetail.toMediaItem())
        }
    }
}
