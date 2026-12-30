package com.cinestream.app.ui.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cinestream.app.CineStreamApp
import com.cinestream.app.data.model.ResizePreference
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.VideoEpisode
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.data.network.NetworkClient
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.CineStreamTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class TrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean
)

class PlayerActivity : ComponentActivity() {

    private var payloadId: Long = -1L
    private var isInPip by mutableStateOf(false)
    private var playerRef: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        payloadId = intent.getLongExtra(EXTRA_PAYLOAD_ID, -1L)
        val initialPayload = PlayerLaunchStore.get(payloadId)
        if (initialPayload == null) {
            finish()
            return
        }

        val app = application as CineStreamApp
        val settings = app.container.storage.settings.value

        if (settings.autoLandscapePlayer) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        configureSystemBars()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            CineStreamTheme {
                PlayerScreen(
                    app = app,
                    initialPayload = initialPayload,
                    isInPipMode = isInPip,
                    onPlayerReady = { playerRef = it },
                    onToggleOrientation = {
                        requestedOrientation =
                            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                    },
                    onEnterPip = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val params = PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build()
                            enterPictureInPictureMode(params)
                        }
                    },
                    onClose = { finish() }
                )
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
    }

    override fun onPause() {
        super.onPause()
        if (!isInPip) {
            playerRef?.pause()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            PlayerLaunchStore.remove(payloadId)
        }
    }

    private fun configureSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    companion object {
        private const val EXTRA_PAYLOAD_ID = "extra_payload_id"

        fun launch(context: Context, payloadId: Long) {
            val intent = Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_PAYLOAD_ID, payloadId)
            }
            context.startActivity(intent)
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerScreen(
    app: CineStreamApp,
    initialPayload: PlayerLaunchPayload,
    isInPipMode: Boolean,
    onPlayerReady: (ExoPlayer) -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? ComponentActivity
    val scope = rememberCoroutineScope()
    val settings = app.container.storage.settings.value

    var payload by remember { mutableStateOf(initialPayload) }
    var currentStreamIndex by remember { mutableIntStateOf(initialPayload.initialStreamIndex.coerceIn(0, (initialPayload.streams.size - 1).coerceAtLeast(0))) }
    val currentStream = payload.streams.getOrNull(currentStreamIndex)

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }

    var currentPositionMs by remember { mutableLongStateOf(initialPayload.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPositionMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPreviewMs by remember { mutableLongStateOf(0L) }

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeModeIndex by remember {
        mutableIntStateOf(
            when (settings.defaultResizeMode) {
                ResizePreference.FIT -> 0
                ResizePreference.FILL -> 1
                ResizePreference.ZOOM -> 2
            }
        )
    }

    // Dialog states
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }

    // Track lists updated from ExoPlayer
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }

    // Gesture feedback HUDs
    var seekBadgeText by remember { mutableStateOf<String?>(null) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudProgress by remember { mutableFloatStateOf(0f) }
    var hudIsBrightness by remember { mutableStateOf(true) }
    var dragSeekDeltaText by remember { mutableStateOf<String?>(null) }

    // Next episode countdown
    var isLoadingNextEpisode by remember { mutableStateOf(false) }
    var nextEpisodeCountdown by remember { mutableStateOf<Int?>(null) }

    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var currentBrightness by remember {
        mutableFloatStateOf(
            runCatching {
                val sys = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
                (sys / 255f).coerceIn(0.05f, 1f)
            }.getOrDefault(0.6f)
        )
    }

    val resizeModes = remember {
        listOf(
            AspectRatioFrameLayout.RESIZE_MODE_FIT to "Fit",
            AspectRatioFrameLayout.RESIZE_MODE_FILL to "Fill",
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH to "Width Fit"
        )
    }

    val exoPlayer = remember {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 60_000, 1_500, 3_000)
            .build()
        ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .build()
            .also { onPlayerReady(it) }
    }

    fun persistProgress(posMs: Long, durMs: Long) {
        val d = payload.detail
        val s = payload.season
        val e = payload.episode
        val key = if (s != null && e != null) "${d.id}:$s:$e" else d.id
        val completed = durMs > 60_000L && posMs >= (durMs * 0.92).toLong()
        scope.launch {
            app.container.storage.upsertWatchHistory(
                WatchHistoryItem(
                    key = key,
                    metaId = d.id,
                    type = d.type,
                    name = d.name,
                    poster = d.poster,
                    background = d.background,
                    year = d.displayYear,
                    imdbRating = d.imdbRating,
                    moviedbId = d.moviedbId,
                    season = s,
                    episode = e,
                    episodeTitle = payload.episodeTitle,
                    positionMs = posMs,
                    durationMs = durMs,
                    updatedAtMs = System.currentTimeMillis(),
                    isCompleted = completed
                )
            )
        }
    }

    fun loadStreamIntoPlayer(stream: StreamSource, seekToMs: Long) {
        playbackError = null
        isBuffering = true

        val headers = buildMap {
            put("User-Agent", NetworkClient.CHROME_USER_AGENT)
            putAll(stream.headers)
        }
        val httpFactory = OkHttpDataSource.Factory(NetworkClient.okHttpClient)
            .setDefaultRequestProperties(headers)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val subtitleConfigs = stream.subtitles.map { sub ->
            val mime = when {
                ".vtt" in sub.url.lowercase() -> MimeTypes.TEXT_VTT
                ".ass" in sub.url.lowercase() || ".ssa" in sub.url.lowercase() -> MimeTypes.TEXT_SSA
                else -> MimeTypes.APPLICATION_SUBRIP
            }
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(mime)
                .setLanguage(sub.lang.ifBlank { "en" })
                .setLabel(sub.displayLang)
                .setSelectionFlags(if (sub.lang.equals("en", true)) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }

        val mimeType = when {
            stream.isHls -> MimeTypes.APPLICATION_M3U8
            stream.isDash -> MimeTypes.APPLICATION_MPD
            else -> null
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(stream.url))
            .setSubtitleConfigurations(subtitleConfigs)
        if (mimeType != null) {
            mediaItemBuilder.setMimeType(mimeType)
        }

        val mediaSource = mediaSourceFactory.createMediaSource(mediaItemBuilder.build())
        exoPlayer.setMediaSource(mediaSource)
        if (seekToMs > 0L) {
            exoPlayer.seekTo(seekToMs)
        }
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    fun findNextEpisode(): VideoEpisode? {
        val curEp = payload.episode ?: return null
        return payload.episodesInSeason
            .sortedBy { it.episodeNumber }
            .firstOrNull { it.episodeNumber > curEp }
    }

    fun playNextEpisode() {
        val nextEp = findNextEpisode() ?: return
        nextEpisodeCountdown = null
        isLoadingNextEpisode = true
        scope.launch {
            val manifests = app.container.storage.providerManifests.value
            var foundStreams = emptyList<StreamSource>()
            app.container.streamManager.discoverStreams(
                detail = payload.detail,
                season = nextEp.season,
                episode = nextEp.episodeNumber,
                manifests = manifests,
                settings = app.container.storage.settings.value
            ).collect { update ->
                foundStreams = update.streams
            }
            isLoadingNextEpisode = false
            if (foundStreams.isNotEmpty()) {
                payload = payload.copy(
                    streams = foundStreams,
                    initialStreamIndex = 0,
                    season = nextEp.season,
                    episode = nextEp.episodeNumber,
                    episodeTitle = nextEp.displayTitle,
                    startPositionMs = 0L
                )
                currentStreamIndex = 0
                currentPositionMs = 0L
                loadStreamIntoPlayer(foundStreams[0], 0L)
            } else {
                playbackError = "No streams found for S${nextEp.season}E${nextEp.episodeNumber}."
            }
        }
    }

    LaunchedEffect(currentStreamIndex, payload.season, payload.episode) {
        currentStream?.let { stream ->
            val startAt = if (currentPositionMs > 5000L && payload.startPositionMs == 0L) {
                currentPositionMs
            } else {
                payload.startPositionMs
            }
            loadStreamIntoPlayer(stream, startAt)
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
                if (state == Player.STATE_ENDED) {
                    persistProgress(exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L))
                    if (settings.autoPlayNextEpisode && findNextEpisode() != null) {
                        nextEpisodeCountdown = 5
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) {
                    persistProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playbackError = error.localizedMessage ?: "Stream playback failed (${error.errorCodeName})"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            persistProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Periodic position + history save ticker
    LaunchedEffect(exoPlayer) {
        var tick = 0
        while (true) {
            if (!isScrubbing) {
                currentPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
                bufferedPositionMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            }
            tick++
            if (tick % 10 == 0 && exoPlayer.isPlaying) {
                persistProgress(exoPlayer.currentPosition, exoPlayer.duration.coerceAtLeast(0L))
            }
            delay(500)
        }
    }

    // Auto-hide controls after 4 seconds of playback
    LaunchedEffect(controlsVisible, isPlaying, isLocked) {
        if (controlsVisible && isPlaying && !isLocked) {
            delay(4000)
            controlsVisible = false
        }
    }

    // Auto-hide gesture HUDs
    LaunchedEffect(seekBadgeText) {
        if (seekBadgeText != null) {
            delay(750)
            seekBadgeText = null
        }
    }
    LaunchedEffect(hudLabel) {
        if (hudLabel != null) {
            delay(1100)
            hudLabel = null
        }
    }

    // Next episode countdown timer
    LaunchedEffect(nextEpisodeCountdown) {
        val cur = nextEpisodeCountdown ?: return@LaunchedEffect
        if (cur <= 0) {
            playNextEpisode()
        } else {
            delay(1000)
            nextEpisodeCountdown = cur - 1
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = exoPlayer
                    resizeMode = resizeModes[resizeModeIndex].first
                }
            },
            update = { view ->
                view.resizeMode = resizeModes[resizeModeIndex].first
            },
            modifier = Modifier.fillMaxSize()
        )

        // Touch Gesture Layer (Single Tap, Double Tap Left/Right, Vertical Brightness/Volume Drag, Horizontal Scrub)
        if (!isInPipMode) {
            var accumulatedDragX by remember { mutableFloatStateOf(0f) }
            var accumulatedDragY by remember { mutableFloatStateOf(0f) }
            var dragMode by remember { mutableIntStateOf(0) } // 0=none, 1=bright, 2=vol, 3=seek
            var dragStartPosMs by remember { mutableLongStateOf(0L) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, settings.seekIntervalSeconds, durationMs) {
                        detectTapGestures(
                            onTap = {
                                controlsVisible = !controlsVisible
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val stepMs = settings.seekIntervalSeconds * 1000L
                                if (offset.x < size.width / 2f) {
                                    val next = (exoPlayer.currentPosition - stepMs).coerceAtLeast(0L)
                                    exoPlayer.seekTo(next)
                                    currentPositionMs = next
                                    seekBadgeText = "-${settings.seekIntervalSeconds}s"
                                } else {
                                    val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                    val next = if (maxDur > 0L) (exoPlayer.currentPosition + stepMs).coerceAtMost(maxDur)
                                    else exoPlayer.currentPosition + stepMs
                                    exoPlayer.seekTo(next)
                                    currentPositionMs = next
                                    seekBadgeText = "+${settings.seekIntervalSeconds}s"
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, durationMs) {
                        detectDragGestures(
                            onDragStart = {
                                if (isLocked) return@detectDragGestures
                                accumulatedDragX = 0f
                                accumulatedDragY = 0f
                                dragMode = 0
                                dragStartPosMs = exoPlayer.currentPosition
                            },
                            onDragEnd = {
                                if (dragMode == 3 && durationMs > 0L) {
                                    exoPlayer.seekTo(scrubPreviewMs)
                                    currentPositionMs = scrubPreviewMs
                                }
                                isScrubbing = false
                                dragSeekDeltaText = null
                                dragMode = 0
                            },
                            onDragCancel = {
                                isScrubbing = false
                                dragSeekDeltaText = null
                                dragMode = 0
                            },
                            onDrag = { change, dragAmount ->
                                if (isLocked) return@detectDragGestures
                                change.consume()
                                accumulatedDragX += dragAmount.x
                                accumulatedDragY += dragAmount.y

                                if (dragMode == 0) {
                                    if (abs(accumulatedDragX) > 24f && abs(accumulatedDragX) > abs(accumulatedDragY)) {
                                        dragMode = 3
                                        isScrubbing = true
                                    } else if (abs(accumulatedDragY) > 24f) {
                                        dragMode = if (change.position.x < size.width / 2f) 1 else 2
                                    }
                                }

                                when (dragMode) {
                                    1 -> {
                                        // Brightness on left side
                                        val delta = -dragAmount.y / (size.height * 0.7f)
                                        currentBrightness = (currentBrightness + delta).coerceIn(0.02f, 1f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = currentBrightness
                                            win.attributes = lp
                                        }
                                        hudIsBrightness = true
                                        hudProgress = currentBrightness
                                        hudLabel = "Brightness ${(currentBrightness * 100).toInt()}%"
                                    }
                                    2 -> {
                                        // Volume on right side
                                        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val step = (-dragAmount.y / (size.height * 0.05f)).toInt()
                                        if (step != 0) {
                                            val nextVol = (curVol + step).coerceIn(0, maxVol)
                                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        }
                                        val updatedFrac = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()
                                        hudIsBrightness = false
                                        hudProgress = updatedFrac
                                        hudLabel = "Volume ${(updatedFrac * 100).toInt()}%"
                                    }
                                    3 -> {
                                        if (durationMs > 0L) {
                                            val deltaMs = ((accumulatedDragX / size.width) * 120_000f).toLong()
                                            val target = (dragStartPosMs + deltaMs).coerceIn(0L, durationMs)
                                            scrubPreviewMs = target
                                            val sign = if (deltaMs >= 0) "+" else "-"
                                            dragSeekDeltaText = "${formatTime(target)} ($sign${formatTime(abs(deltaMs))})"
                                        }
                                    }
                                }
                            }
                        )
                    }
            )
        }

        // Buffering Spinner
        if (isBuffering && playbackError == null && !isInPipMode) {
            CircularProgressIndicator(
                color = CineColors.CrimsonPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Double-tap seek feedback pill
        seekBadgeText?.let { txt ->
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = txt,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Horizontal scrub preview HUD
        dragSeekDeltaText?.let { txt ->
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = txt,
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }

        // Brightness / Volume HUD
        hudLabel?.let { label ->
            Surface(
                color = Color.Black.copy(alpha = 0.76f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = if (hudIsBrightness) Icons.Rounded.BrightnessHigh else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = CineColors.SkyAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.width(130.dp)) {
                        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { hudProgress },
                            color = CineColors.SkyAccent,
                            trackColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }
        }

        // Controls Overlay
        if (!isInPipMode) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.7f),
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .clickable { isLocked = false }
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = "Unlock Controls",
                                tint = CineColors.CrimsonPrimary,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.Black.copy(alpha = 0.78f),
                                        0.25f to Color.Black.copy(alpha = 0.22f),
                                        0.75f to Color.Black.copy(alpha = 0.22f),
                                        1.0f to Color.Black.copy(alpha = 0.85f)
                                    )
                                )
                            )
                    ) {
                        // TOP BAR
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onClose) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                val titleLine = buildString {
                                    append(payload.detail.name)
                                    if (payload.season != null && payload.episode != null) {
                                        append(" • S${payload.season.toString().padStart(2, '0')}E${payload.episode.toString().padStart(2, '0')}")
                                    }
                                }
                                Text(
                                    text = titleLine,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subLine = buildList {
                                    payload.episodeTitle?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    currentStream?.let {
                                        add("${it.providerName} • ${it.normalizedQuality} ${it.displayFormat}")
                                    }
                                }.joinToString(" | ")
                                if (subLine.isNotBlank()) {
                                    Text(
                                        text = subLine,
                                        color = CineColors.TextSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            IconButton(onClick = { showSourceDialog = true }) {
                                Icon(Icons.Rounded.Layers, contentDescription = "Switch Source", tint = Color.White)
                            }
                            IconButton(onClick = { isLocked = true }) {
                                Icon(Icons.Rounded.LockOpen, contentDescription = "Lock Controls", tint = Color.White)
                            }
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                IconButton(onClick = onEnterPip) {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                                }
                            }
                        }

                        // CENTER PLAYBACK CONTROLS
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(26.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val hasPrevEp = payload.episode?.let { cur ->
                                payload.episodesInSeason.any { it.episodeNumber < cur }
                            } == true
                            if (hasPrevEp) {
                                IconButton(onClick = {
                                    val cur = payload.episode ?: return@IconButton
                                    val prev = payload.episodesInSeason.sortedBy { it.episodeNumber }
                                        .lastOrNull { it.episodeNumber < cur } ?: return@IconButton
                                    isLoadingNextEpisode = true
                                    scope.launch {
                                        var streams = emptyList<StreamSource>()
                                        app.container.streamManager.discoverStreams(
                                            payload.detail, prev.season, prev.episodeNumber,
                                            app.container.storage.providerManifests.value,
                                            app.container.storage.settings.value
                                        ).collect { streams = it.streams }
                                        isLoadingNextEpisode = false
                                        if (streams.isNotEmpty()) {
                                            payload = payload.copy(
                                                streams = streams,
                                                season = prev.season,
                                                episode = prev.episodeNumber,
                                                episodeTitle = prev.displayTitle,
                                                startPositionMs = 0L
                                            )
                                            currentStreamIndex = 0
                                            currentPositionMs = 0L
                                            loadStreamIntoPlayer(streams[0], 0L)
                                        }
                                    }
                                }) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous Episode", tint = Color.White, modifier = Modifier.size(34.dp))
                                }
                            }

                            IconButton(
                                onClick = {
                                    val stepMs = settings.seekIntervalSeconds * 1000L
                                    val target = (exoPlayer.currentPosition - stepMs).coerceAtLeast(0L)
                                    exoPlayer.seekTo(target)
                                    currentPositionMs = target
                                },
                                modifier = Modifier.size(54.dp)
                            ) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(38.dp))
                            }

                            Surface(
                                color = CineColors.CrimsonPrimary,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(68.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause" else "Play",
                                        tint = Color.White,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    val stepMs = settings.seekIntervalSeconds * 1000L
                                    val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                    val target = if (maxDur > 0L) (exoPlayer.currentPosition + stepMs).coerceAtMost(maxDur)
                                    else exoPlayer.currentPosition + stepMs
                                    exoPlayer.seekTo(target)
                                    currentPositionMs = target
                                },
                                modifier = Modifier.size(54.dp)
                            ) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(38.dp))
                            }

                            if (findNextEpisode() != null) {
                                IconButton(onClick = ::playNextEpisode) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next Episode", tint = Color.White, modifier = Modifier.size(34.dp))
                                }
                            }
                        }

                        // BOTTOM SEEKBAR & PRO ACTION BAR
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            val displayPos = if (isScrubbing) scrubPreviewMs else currentPositionMs
                            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = formatTime(displayPos),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Slider(
                                    value = displayPos.toFloat().coerceIn(0f, sliderMax),
                                    onValueChange = { valFloat ->
                                        isScrubbing = true
                                        scrubPreviewMs = valFloat.toLong()
                                    },
                                    onValueChangeFinished = {
                                        exoPlayer.seekTo(scrubPreviewMs)
                                        currentPositionMs = scrubPreviewMs
                                        isScrubbing = false
                                    },
                                    valueRange = 0f..sliderMax,
                                    colors = SliderDefaults.colors(
                                        thumbColor = CineColors.CrimsonPrimary,
                                        activeTrackColor = CineColors.CrimsonPrimary,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp)
                                )
                                Text(
                                    text = formatTime(durationMs),
                                    color = CineColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlayerActionPill(
                                    icon = Icons.Rounded.Speed,
                                    label = "${playbackSpeed}x",
                                    onClick = { showSpeedDialog = true }
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.HighQuality,
                                    label = "Quality",
                                    onClick = { showQualityDialog = true }
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.Audiotrack,
                                    label = "Audio",
                                    onClick = { showAudioDialog = true }
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.ClosedCaption,
                                    label = "Subtitles",
                                    onClick = { showSubtitleDialog = true }
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.AspectRatio,
                                    label = resizeModes[resizeModeIndex].second,
                                    onClick = { resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size }
                                )
                                PlayerActionPill(
                                    icon = Icons.Rounded.ScreenRotation,
                                    label = "Rotate",
                                    onClick = onToggleOrientation
                                )
                            }
                        }
                    }
                }
            }
        }

        // Next Episode Auto-Play Overlay
        nextEpisodeCountdown?.let { sec ->
            val nextEp = findNextEpisode()
            if (nextEp != null) {
                Surface(
                    color = CineColors.SurfaceDark.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(24.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Up Next in ${sec}s", color = CineColors.SkyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "S${nextEp.season.toString().padStart(2, '0')}E${nextEp.episodeNumber.toString().padStart(2, '0')} • ${nextEp.displayTitle}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton(onClick = { nextEpisodeCountdown = null }) {
                                Text("Cancel", color = CineColors.TextSecondary)
                            }
                            Button(
                                onClick = ::playNextEpisode,
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.CrimsonPrimary)
                            ) {
                                Text("Play Now")
                            }
                        }
                    }
                }
            }
        }

        if (isLoadingNextEpisode) {
            Surface(
                color = Color.Black.copy(alpha = 0.8f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    CircularProgressIndicator(color = CineColors.CrimsonPrimary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Finding streams for next episode...", color = Color.White, fontSize = 14.sp)
                }
            }
        }

        // Error Recovery Banner
        playbackError?.let { err ->
            Surface(
                color = CineColors.SurfaceDark.copy(alpha = 0.96f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(20.dp)
                ) {
                    Text("Playback Error", color = CineColors.CoralAccent, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(err, color = CineColors.TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { showSourceDialog = true }) {
                            Text("Switch Source", color = CineColors.SkyAccent)
                        }
                        if (currentStreamIndex + 1 < payload.streams.size) {
                            Button(
                                onClick = {
                                    currentStreamIndex += 1
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.CrimsonPrimary)
                            ) {
                                Text("Try Next Stream")
                            }
                        } else {
                            Button(
                                onClick = { currentStream?.let { loadStreamIntoPlayer(it, currentPositionMs) } },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.CrimsonPrimary)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }

    // DIALOGS
    if (showSpeedDialog) {
        AlertDialog(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Playback Speed", color = Color.White) },
            text = {
                Column {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    playbackSpeed = spd
                                    exoPlayer.playbackParameters = PlaybackParameters(spd)
                                    showSpeedDialog = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${spd}x", color = Color.White, fontSize = 15.sp)
                            if (playbackSpeed == spd) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = CineColors.CrimsonPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Switch Stream Source", color = Color.White) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    itemsIndexed(payload.streams) { idx, st ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val keepPos = exoPlayer.currentPosition
                                    currentPositionMs = keepPos
                                    payload = payload.copy(startPositionMs = keepPos)
                                    currentStreamIndex = idx
                                    showSourceDialog = false
                                }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.name, color = Color.White, fontSize = 13.sp, maxLines = 2)
                                Text(
                                    "${st.normalizedQuality} • ${st.displayFormat}",
                                    color = CineColors.SkyAccent,
                                    fontSize = 11.sp
                                )
                            }
                            if (idx == currentStreamIndex) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = CineColors.CrimsonPrimary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSourceDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAudioDialog) {
        val audioOptions = remember(currentTracks) { extractTrackOptions(currentTracks, C.TRACK_TYPE_AUDIO) }
        TrackSelectionDialog(
            title = "Audio Track",
            includeOffOrAutoLabel = null,
            isOffOrAutoSelected = false,
            options = audioOptions,
            onSelectOffOrAuto = {},
            onSelectTrack = { opt ->
                val group = currentTracks.groups[opt.groupIndex].mediaTrackGroup
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setOverrideForType(TrackSelectionOverride(group, opt.trackIndex))
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    .build()
                showAudioDialog = false
            },
            onDismiss = { showAudioDialog = false }
        )
    }

    if (showSubtitleDialog) {
        val subOptions = remember(currentTracks) { extractTrackOptions(currentTracks, C.TRACK_TYPE_TEXT) }
        val isSubDisabled = exoPlayer.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT) ||
            subOptions.none { it.selected }
        TrackSelectionDialog(
            title = "Subtitles",
            includeOffOrAutoLabel = "Off",
            isOffOrAutoSelected = isSubDisabled,
            options = subOptions,
            onSelectOffOrAuto = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
                showSubtitleDialog = false
            },
            onSelectTrack = { opt ->
                val group = currentTracks.groups[opt.groupIndex].mediaTrackGroup
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(group, opt.trackIndex))
                    .build()
                showSubtitleDialog = false
            },
            onDismiss = { showSubtitleDialog = false }
        )
    }

    if (showQualityDialog) {
        val videoOptions = remember(currentTracks) { extractTrackOptions(currentTracks, C.TRACK_TYPE_VIDEO) }
        val isAuto = exoPlayer.trackSelectionParameters.overrides.values.none {
            it.type == C.TRACK_TYPE_VIDEO
        }
        TrackSelectionDialog(
            title = "Video Quality",
            includeOffOrAutoLabel = "Auto (Adaptive)",
            isOffOrAutoSelected = isAuto,
            options = videoOptions,
            onSelectOffOrAuto = {
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                    .build()
                showQualityDialog = false
            },
            onSelectTrack = { opt ->
                val group = currentTracks.groups[opt.groupIndex].mediaTrackGroup
                exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters.buildUpon()
                    .setOverrideForType(TrackSelectionOverride(group, opt.trackIndex))
                    .build()
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }
}

@Composable
private fun PlayerActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = CineColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun TrackSelectionDialog(
    title: String,
    includeOffOrAutoLabel: String?,
    isOffOrAutoSelected: Boolean,
    options: List<TrackOption>,
    onSelectOffOrAuto: () -> Unit,
    onSelectTrack: (TrackOption) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CineColors.SurfaceDark,
        title = { Text(title, color = Color.White) },
        text = {
            if (options.isEmpty() && includeOffOrAutoLabel == null) {
                Text("No alternate tracks available for this stream.", color = CineColors.TextSecondary, fontSize = 13.sp)
            } else {
                LazyColumn(modifier = Modifier.height(260.dp)) {
                    if (includeOffOrAutoLabel != null) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(onClick = onSelectOffOrAuto)
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(includeOffOrAutoLabel, color = Color.White, fontSize = 14.sp)
                                if (isOffOrAutoSelected) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = CineColors.CrimsonPrimary)
                                }
                            }
                        }
                    }
                    itemsIndexed(options) { _, opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTrack(opt) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(opt.label, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            if (opt.selected && !isOffOrAutoSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = CineColors.CrimsonPrimary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(UnstableApi::class)
private fun extractTrackOptions(tracks: Tracks, trackType: Int): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    for (gIdx in 0 until tracks.groups.size) {
        val group = tracks.groups[gIdx]
        if (group.type != trackType) continue
        for (tIdx in 0 until group.length) {
            if (!group.isTrackSupported(tIdx)) continue
            val fmt = group.getTrackFormat(tIdx)
            val label = when (trackType) {
                C.TRACK_TYPE_VIDEO -> {
                    val h = fmt.height
                    val w = fmt.width
                    val kbps = if (fmt.bitrate > 0) " (${fmt.bitrate / 1000} kbps)" else ""
                    if (h > 0) "${h}p (${w}x$h)$kbps" else "Track ${tIdx + 1}$kbps"
                }
                else -> {
                    listOfNotNull(
                        fmt.label?.takeIf { it.isNotBlank() },
                        fmt.language?.takeIf { it.isNotBlank() && it != "und" }?.uppercase()
                    ).distinct().joinToString(" • ").ifBlank { "Track ${result.size + 1}" }
                }
            }
            result.add(
                TrackOption(
                    label = label,
                    groupIndex = gIdx,
                    trackIndex = tIdx,
                    selected = group.isTrackSelected(tIdx)
                )
            )
        }
    }
    return result
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0) {
        "%d:%02d:%02d".format(hrs, mins, secs)
    } else {
        "%02d:%02d".format(mins, secs)
    }
}
