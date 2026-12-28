package com.premiumott.app.presentation.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.core.AppResult
import com.premiumott.app.domain.model.MediaDetail
import com.premiumott.app.domain.model.MediaEpisode
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.StreamSource
import com.premiumott.app.domain.repository.CatalogRepository
import com.premiumott.app.domain.repository.LibraryRepository
import com.premiumott.app.domain.repository.StreamingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailsUiState(
    val isLoading: Boolean = true,
    val detail: MediaDetail? = null,
    val selectedSeason: Int = 1,
    val selectedEpisode: MediaEpisode? = null,
    val isLoadingStreams: Boolean = false,
    val streams: List<StreamSource> = emptyList(),
    val similarItems: List<MediaItem> = emptyList(),
    val inWatchlist: Boolean = false,
    val isFavorite: Boolean = false,
    val errorMessage: String? = null
)

class DetailsViewModel(
    private val mediaType: String,
    private val mediaId: String,
    private val fallbackTitle: String,
    private val fallbackPoster: String?,
    private val catalogRepository: CatalogRepository,
    private val streamingRepository: StreamingRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val localState = MutableStateFlow(DetailsUiState())

    val uiState: StateFlow<DetailsUiState> = combine(
        localState,
        libraryRepository.observeIsInWatchlist(mediaId),
        libraryRepository.observeIsFavorite(mediaId)
    ) { state, inWatchlist, isFavorite ->
        state.copy(inWatchlist = inWatchlist, isFavorite = isFavorite)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DetailsUiState()
    )

    init {
        loadDetails()
    }

    fun loadDetails() {
        viewModelScope.launch {
            localState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = catalogRepository.getMediaDetail(mediaType, mediaId)
            val detail = when (result) {
                is AppResult.Success -> result.data
                is AppResult.Error -> MediaDetail(
                    id = mediaId,
                    type = mediaType,
                    title = fallbackTitle.ifBlank { mediaId },
                    posterUrl = fallbackPoster,
                    backdropUrl = fallbackPoster
                )
            }
            val firstSeason = detail.episodes.firstOrNull()?.season ?: 1
            val firstEpisode = detail.episodes.firstOrNull { it.season == firstSeason }
            localState.update {
                it.copy(
                    isLoading = false,
                    detail = detail,
                    selectedSeason = firstSeason,
                    selectedEpisode = firstEpisode
                )
            }

            // Load streams for movie or first episode
            val targetStreamId = if (mediaType.equals("series", ignoreCase = true) && firstEpisode != null) {
                firstEpisode.id
            } else {
                mediaId
            }
            loadStreams(targetStreamId)

            // Load similar content
            val similar = catalogRepository.getSimilarContent(mediaType, detail.genres, excludeId = mediaId)
            localState.update { it.copy(similarItems = similar) }
        }
    }

    fun selectSeason(season: Int) {
        val episodes = localState.value.detail?.episodes.orEmpty().filter { it.season == season }
        val first = episodes.firstOrNull()
        localState.update { it.copy(selectedSeason = season, selectedEpisode = first) }
        if (first != null) {
            loadStreams(first.id)
        }
    }

    fun selectEpisode(episode: MediaEpisode) {
        localState.update { it.copy(selectedEpisode = episode) }
        loadStreams(episode.id)
    }

    fun loadStreams(streamTargetId: String = localState.value.selectedEpisode?.id ?: mediaId) {
        viewModelScope.launch {
            localState.update { it.copy(isLoadingStreams = true) }
            when (val res = streamingRepository.getStreams(mediaType, streamTargetId)) {
                is AppResult.Success -> {
                    localState.update { it.copy(isLoadingStreams = false, streams = res.data) }
                }
                is AppResult.Error -> {
                    localState.update { it.copy(isLoadingStreams = false, streams = emptyList()) }
                }
            }
        }
    }

    fun toggleWatchlist() {
        val detail = localState.value.detail ?: return
        viewModelScope.launch {
            libraryRepository.toggleWatchlist(
                MediaItem(
                    id = detail.id,
                    type = detail.type,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    releaseYear = detail.releaseYear,
                    imdbRating = detail.imdbRating
                )
            )
        }
    }

    fun toggleFavorite() {
        val detail = localState.value.detail ?: return
        viewModelScope.launch {
            libraryRepository.toggleFavorite(
                MediaItem(
                    id = detail.id,
                    type = detail.type,
                    title = detail.title,
                    posterUrl = detail.posterUrl,
                    backdropUrl = detail.backdropUrl,
                    releaseYear = detail.releaseYear,
                    imdbRating = detail.imdbRating
                )
            )
        }
    }
}
