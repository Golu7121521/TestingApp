package com.premiumott.app.player

import androidx.media3.common.TrackGroup

data class TrackOption(
    val id: String,
    val label: String,
    val group: TrackGroup?,
    val trackIndex: Int,
    val isSelected: Boolean,
    val isOff: Boolean = false,
    val isAuto: Boolean = false
)

data class PlayerUiState(
    val isPlaying: Boolean = true,
    val isBuffering: Boolean = true,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val controlsVisible: Boolean = true,
    val errorMessage: String? = null,
    val videoTracks: List<TrackOption> = emptyList(),
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList()
)
