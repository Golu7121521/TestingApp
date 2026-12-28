package com.premiumott.app.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.premiumott.app.R
import com.premiumott.app.core.Formatters
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSecondaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary
import kotlinx.coroutines.delay

private enum class ActiveSheet { NONE, SPEED, QUALITY, AUDIO, SUBTITLES }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    mediaId: String,
    mediaType: String,
    title: String,
    posterUrl: String?,
    backdropUrl: String?,
    streamUrl: String,
    episodeId: String?,
    episodeTitle: String?,
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var interactionTick by remember { mutableStateOf(0) }

    // Lock landscape & immersive fullscreen while playing
    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            if (originalOrientation != null) {
                activity.requestedOrientation = originalOrientation
            } else {
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    val exoPlayer = remember(streamUrl) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
    }

    LaunchedEffect(exoPlayer, streamUrl) {
        val startPos = viewModel.getSavedStartPosition(mediaId)
        val defaultSpeed = viewModel.getDefaultSpeed()
        viewModel.updateSpeed(defaultSpeed)
        exoPlayer.playbackParameters = PlaybackParameters(defaultSpeed)
        exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
        if (startPos > 0L) {
            exoPlayer.seekTo(startPos)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                viewModel.updatePlaybackState(
                    isPlaying = exoPlayer.isPlaying,
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    positionMs = exoPlayer.currentPosition,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                viewModel.updatePlaybackState(
                    isPlaying = isPlaying,
                    isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING,
                    positionMs = exoPlayer.currentPosition,
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                )
            }

            override fun onTracksChanged(tracks: Tracks) {
                val (video, audio, subs) = extractTrackOptions(tracks)
                viewModel.updateTracks(video, audio, subs)
            }

            override fun onPlayerError(error: PlaybackException) {
                viewModel.setError(error.localizedMessage ?: "Playback failed")
            }
        }
        exoPlayer.addListener(listener)

        onDispose {
            viewModel.persistProgress(
                mediaId = mediaId,
                mediaType = mediaType,
                title = title,
                posterUrl = posterUrl,
                backdropUrl = backdropUrl,
                streamUrl = streamUrl,
                episodeId = episodeId,
                episodeTitle = episodeTitle,
                positionMs = exoPlayer.currentPosition,
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            )
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic position update and watch progress persistence
    LaunchedEffect(exoPlayer) {
        var ticks = 0
        while (true) {
            val pos = exoPlayer.currentPosition
            val dur = exoPlayer.duration.coerceAtLeast(0L)
            viewModel.updatePlaybackState(
                isPlaying = exoPlayer.isPlaying,
                isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING,
                positionMs = pos,
                durationMs = dur
            )
            ticks++
            if (ticks % 5 == 0 && pos > 3_000L) {
                viewModel.persistProgress(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    title = title,
                    posterUrl = posterUrl,
                    backdropUrl = backdropUrl,
                    streamUrl = streamUrl,
                    episodeId = episodeId,
                    episodeTitle = episodeTitle,
                    positionMs = pos,
                    durationMs = dur
                )
            }
            delay(1000L)
        }
    }

    // Auto-hide controls after 4 seconds of inactivity while playing
    LaunchedEffect(uiState.controlsVisible, uiState.isPlaying, interactionTick, activeSheet) {
        if (uiState.controlsVisible && uiState.isPlaying && activeSheet == ActiveSheet.NONE) {
            delay(4000L)
            viewModel.setControlsVisible(false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                viewModel.setControlsVisible(!uiState.controlsVisible)
                interactionTick++
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (uiState.isBuffering && uiState.errorMessage == null) {
            CircularProgressIndicator(
                color = OttPrimaryAccent,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        if (uiState.errorMessage != null) {
            Surface(
                color = Color(0xE612141B),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = OttPrimaryAccent,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.player_error_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = OttTextPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = uiState.errorMessage ?: stringResource(R.string.player_error_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttTextSecondary
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = OttSurfaceSecondary)
                        ) {
                            Text(stringResource(R.string.player_back))
                        }
                        Button(
                            onClick = {
                                viewModel.setError(null)
                                exoPlayer.prepare()
                                exoPlayer.playWhenReady = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = OttPrimaryAccent)
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.controlsVisible && uiState.errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xB3000000), Color(0x22000000), Color(0xCC000000))
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.player_back),
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!episodeTitle.isNullOrBlank()) {
                            Text(
                                text = episodeTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OttTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            interactionTick++
                        },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0x66000000))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.player_rewind_10),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            interactionTick++
                        },
                        modifier = Modifier
                            .size(70.dp)
                            .clip(CircleShape)
                            .background(OttPrimaryAccent)
                    ) {
                        Icon(
                            imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            val target = exoPlayer.currentPosition + 10_000L
                            exoPlayer.seekTo(
                                if (exoPlayer.duration > 0L) target.coerceAtMost(exoPlayer.duration) else target
                            )
                            interactionTick++
                        },
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color(0x66000000))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.player_forward_10),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                // Bottom Seekbar + Track Buttons
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                ) {
                    val sliderMax = uiState.durationMs.coerceAtLeast(1L).toFloat()
                    Slider(
                        value = uiState.positionMs.toFloat().coerceIn(0f, sliderMax),
                        onValueChange = { value ->
                            exoPlayer.seekTo(value.toLong())
                            interactionTick++
                        },
                        valueRange = 0f..sliderMax,
                        colors = SliderDefaults.colors(
                            thumbColor = OttPrimaryAccent,
                            activeTrackColor = OttPrimaryAccent,
                            inactiveTrackColor = Color(0x55FFFFFF)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${Formatters.formatDurationMs(uiState.positionMs)} / ${Formatters.formatDurationMs(uiState.durationMs)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PlayerControlChip(
                                icon = Icons.Rounded.Speed,
                                label = "${uiState.playbackSpeed}x",
                                onClick = { activeSheet = ActiveSheet.SPEED }
                            )
                            PlayerControlChip(
                                icon = Icons.Rounded.HighQuality,
                                label = stringResource(R.string.player_quality),
                                onClick = { activeSheet = ActiveSheet.QUALITY }
                            )
                            PlayerControlChip(
                                icon = Icons.Rounded.Audiotrack,
                                label = stringResource(R.string.player_audio),
                                onClick = { activeSheet = ActiveSheet.AUDIO }
                            )
                            PlayerControlChip(
                                icon = Icons.Rounded.Subtitles,
                                label = stringResource(R.string.player_subtitles),
                                onClick = { activeSheet = ActiveSheet.SUBTITLES }
                            )
                        }
                    }
                }
            }
        }
    }

    if (activeSheet != ActiveSheet.NONE) {
        TrackAndSpeedSheet(
            activeSheet = activeSheet,
            uiState = uiState,
            onDismiss = { activeSheet = ActiveSheet.NONE },
            onSelectSpeed = { speed ->
                exoPlayer.playbackParameters = PlaybackParameters(speed)
                viewModel.updateSpeed(speed)
                activeSheet = ActiveSheet.NONE
            },
            onSelectTrack = { trackType, option ->
                val builder = exoPlayer.trackSelectionParameters.buildUpon()
                when {
                    option.isOff -> {
                        builder.setTrackTypeDisabled(trackType, true)
                    }
                    option.isAuto -> {
                        builder.setTrackTypeDisabled(trackType, false)
                        builder.clearOverridesOfType(trackType)
                    }
                    option.group != null -> {
                        builder.setTrackTypeDisabled(trackType, false)
                        builder.setOverrideForType(
                            TrackSelectionOverride(option.group, listOf(option.trackIndex))
                        )
                    }
                }
                exoPlayer.trackSelectionParameters = builder.build()
                activeSheet = ActiveSheet.NONE
            }
        )
    }
}

@Composable
private fun PlayerControlChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = Color(0x881B1E29),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = OttSecondaryAccent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrackAndSpeedSheet(
    activeSheet: ActiveSheet,
    uiState: PlayerUiState,
    onDismiss: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onSelectTrack: (Int, TrackOption) -> Unit
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = OttSurface
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            val header = when (activeSheet) {
                ActiveSheet.SPEED -> stringResource(R.string.player_speed)
                ActiveSheet.QUALITY -> stringResource(R.string.player_quality)
                ActiveSheet.AUDIO -> stringResource(R.string.player_audio)
                ActiveSheet.SUBTITLES -> stringResource(R.string.player_subtitles)
                ActiveSheet.NONE -> ""
            }
            Text(
                text = header,
                style = MaterialTheme.typography.titleLarge,
                color = OttTextPrimary
            )
            Spacer(Modifier.height(12.dp))

            when (activeSheet) {
                ActiveSheet.SPEED -> {
                    LazyColumn {
                        items(speeds) { speed ->
                            val selected = speed == uiState.playbackSpeed
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectSpeed(speed) }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${speed}x",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (selected) OttPrimaryAccent else OttTextPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                )
                                if (selected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = OttPrimaryAccent)
                                }
                            }
                        }
                    }
                }

                ActiveSheet.QUALITY -> TrackList(uiState.videoTracks) { onSelectTrack(C.TRACK_TYPE_VIDEO, it) }
                ActiveSheet.AUDIO -> TrackList(uiState.audioTracks) { onSelectTrack(C.TRACK_TYPE_AUDIO, it) }
                ActiveSheet.SUBTITLES -> TrackList(uiState.subtitleTracks) { onSelectTrack(C.TRACK_TYPE_TEXT, it) }
                ActiveSheet.NONE -> Unit
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TrackList(
    options: List<TrackOption>,
    onSelect: (TrackOption) -> Unit
) {
    LazyColumn {
        items(options, key = { it.id }) { option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(option) }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (option.isSelected) OttPrimaryAccent else OttTextPrimary
                )
                if (option.isSelected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = OttPrimaryAccent)
                }
            }
        }
    }
}

private fun extractTrackOptions(tracks: Tracks): Triple<List<TrackOption>, List<TrackOption>, List<TrackOption>> {
    val video = mutableListOf(
        TrackOption("video_auto", "Auto", null, -1, isSelected = true, isAuto = true)
    )
    val audio = mutableListOf(
        TrackOption("audio_auto", "Auto", null, -1, isSelected = true, isAuto = true)
    )
    val subs = mutableListOf(
        TrackOption("sub_off", "Off", null, -1, isSelected = true, isOff = true)
    )

    tracks.groups.forEachIndexed { gIdx, group ->
        val mediaGroup = group.mediaTrackGroup
        for (tIdx in 0 until mediaGroup.length) {
            if (!group.isTrackSupported(tIdx)) continue
            val format = mediaGroup.getFormat(tIdx)
            val selected = group.isTrackSelected(tIdx)
            when (group.type) {
                C.TRACK_TYPE_VIDEO -> {
                    val label = if (format.height > 0) "${format.height}p" else "Video ${tIdx + 1}"
                    if (selected) video[0] = video[0].copy(isSelected = false)
                    video += TrackOption("v_${gIdx}_$tIdx", label, mediaGroup, tIdx, selected)
                }
                C.TRACK_TYPE_AUDIO -> {
                    val lang = format.language?.uppercase() ?: "Track ${tIdx + 1}"
                    val label = format.label?.takeIf { it.isNotBlank() } ?: lang
                    if (selected) audio[0] = audio[0].copy(isSelected = false)
                    audio += TrackOption("a_${gIdx}_$tIdx", label, mediaGroup, tIdx, selected)
                }
                C.TRACK_TYPE_TEXT -> {
                    val lang = format.language?.uppercase() ?: "Subtitle ${tIdx + 1}"
                    val label = format.label?.takeIf { it.isNotBlank() } ?: lang
                    if (selected) subs[0] = subs[0].copy(isSelected = false)
                    subs += TrackOption("s_${gIdx}_$tIdx", label, mediaGroup, tIdx, selected)
                }
            }
        }
    }
    return Triple(video, audio, subs)
}
