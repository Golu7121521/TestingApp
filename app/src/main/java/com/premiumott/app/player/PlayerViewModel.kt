package com.premiumott.app.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.premiumott.app.domain.model.WatchProgressItem
import com.premiumott.app.domain.repository.LibraryRepository
import com.premiumott.app.settings.SettingsDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlayerViewModel(
    private val libraryRepository: LibraryRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    suspend fun getSavedStartPosition(mediaId: String): Long {
        val saved = libraryRepository.getWatchProgress(mediaId) ?: return 0L
        return if (saved.durationMs > 0L && (saved.positionMs * 100 / saved.durationMs) >= 95) {
            0L
        } else {
            saved.positionMs
        }
    }

    suspend fun getDefaultSpeed(): Float {
        return settingsDataStore.settingsFlow.first().defaultPlaybackSpeed
    }

    fun updatePlaybackState(
        isPlaying: Boolean,
        isBuffering: Boolean,
        positionMs: Long,
        durationMs: Long
    ) {
        _uiState.update {
            it.copy(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L)
            )
        }
    }

    fun updateSpeed(speed: Float) {
        _uiState.update { it.copy(playbackSpeed = speed) }
    }

    fun setControlsVisible(visible: Boolean) {
        _uiState.update { it.copy(controlsVisible = visible) }
    }

    fun setError(message: String?) {
        _uiState.update { it.copy(errorMessage = message, isBuffering = false) }
    }

    fun updateTracks(
        video: List<TrackOption>,
        audio: List<TrackOption>,
        subtitles: List<TrackOption>
    ) {
        _uiState.update {
            it.copy(
                videoTracks = video,
                audioTracks = audio,
                subtitleTracks = subtitles
            )
        }
    }

    fun persistProgress(
        mediaId: String,
        mediaType: String,
        title: String,
        posterUrl: String?,
        backdropUrl: String?,
        streamUrl: String,
        episodeId: String?,
        episodeTitle: String?,
        positionMs: Long,
        durationMs: Long
    ) {
        if (positionMs < 3_000L) return
        viewModelScope.launch {
            libraryRepository.saveWatchProgress(
                WatchProgressItem(
                    id = mediaId,
                    type = mediaType,
                    title = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    streamUrl = streamUrl,
                    episodeId = episodeId,
                    episodeTitle = episodeTitle,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    lastWatchedAt = System.currentTimeMillis()
                )
            )
        }
    }
}
