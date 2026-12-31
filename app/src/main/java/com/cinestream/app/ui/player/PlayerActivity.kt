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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.ResizePreference
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.VideoEpisode
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.data.network.NetworkClient
import com.cinestream.app.data.torrent.TorrentStreamEngine
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.CineStreamTheme
import kotlinx.coroutines.delay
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
            TorrentStreamEngine.stopStreaming()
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
    var currentStreamIndex by remember {
        mutableIntStateOf(initialPayload.initialStreamIndex.coerceIn(0, (initialPayload.streams.size - 1).coerceAtLeast(0)))
    }
    val currentStream = payload.streams.getOrNull(currentStreamIndex)
    val torrentState by TorrentStreamEngine.playbackState.collectAsStateWithLifecycle()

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

    // Side drawer panel states
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showEpisodesDialog by remember { mutableStateOf(false) }

    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }

    // Gesture feedback HUDs
    var seekBadgeState by remember { mutableStateOf<Pair<String, Boolean>?>(null) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudProgress by remember { mutableFloatStateOf(0f) }
    var hudIsBrightness by remember { mutableStateOf(true) }
    var dragSeekDeltaText by remember { mutableStateOf<String?>(null) }

    // Episode switching / auto-play
    var isLoadingEpisode by remember { mutableStateOf(false) }
    var nextEpisodeCountdown by remember { mutableStateOf<Int?>(null) }
    var loadedTorrentUrl by remember { mutableStateOf<String?>(null) }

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
            AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH to "Width"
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

        val hasUa = stream.headers.keys.any { it.equals("User-Agent", ignoreCase = true) }
        val headers = if (hasUa) stream.headers else mapOf("User-Agent" to NetworkClient.CHROME_USER_AGENT) + stream.headers
        val httpFactory = OkHttpDataSource.Factory(NetworkClient.okHttpClient)
            .setDefaultRequestProperties(headers)
        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val offline = payload.offline
        val mediaSourceFactory = DefaultMediaSourceFactory(
            if (offline != null) Downloads.playbackFactory(stream.headers)
            else dataSourceFactory
        )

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

        val mediaItemBuilder = (offline?.toMediaItem()?.buildUpon()
            ?: MediaItem.Builder().setUri(Uri.parse(stream.url)))
            .setSubtitleConfigurations(subtitleConfigs)
        if (mimeType != null && offline == null) {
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

    fun switchToEpisode(ep: VideoEpisode) {
        nextEpisodeCountdown = null
        showEpisodesDialog = false
        val offlineEntry = Downloads.findCompleted(payload.detail.id, ep.season, ep.episodeNumber)
        if (offlineEntry != null) {
            val savedPos = app.container.storage.watchHistory.value
                .firstOrNull { it.key == offlineEntry.meta.key && !it.isCompleted }
                ?.positionMs ?: 0L
            payload = payload.copy(
                streams = listOf(offlineEntry.meta.stream),
                initialStreamIndex = 0,
                season = ep.season,
                episode = ep.episodeNumber,
                episodeTitle = ep.displayTitle,
                startPositionMs = savedPos,
                offline = offlineEntry.request
            )
            currentStreamIndex = 0
            currentPositionMs = savedPos
            return
        }

        isLoadingEpisode = true
        scope.launch {
            val manifests = app.container.storage.providerManifests.value
            var foundStreams = emptyList<StreamSource>()
            app.container.streamManager.discoverStreams(
                detail = payload.detail,
                season = ep.season,
                episode = ep.episodeNumber,
                manifests = manifests,
                settings = app.container.storage.settings.value,
                streamAddons = app.container.storage.streamAddons.value
            ).collect { update ->
                foundStreams = update.streams
            }
            isLoadingEpisode = false
            if (foundStreams.isNotEmpty()) {
                val histKey = "${payload.detail.id}:${ep.season}:${ep.episodeNumber}"
                val savedPos = app.container.storage.watchHistory.value
                    .firstOrNull { it.key == histKey && !it.isCompleted }
                    ?.positionMs ?: 0L
                payload = payload.copy(
                    streams = foundStreams,
                    initialStreamIndex = 0,
                    season = ep.season,
                    episode = ep.episodeNumber,
                    episodeTitle = ep.displayTitle,
                    startPositionMs = savedPos,
                    offline = null
                )
                currentStreamIndex = 0
                currentPositionMs = savedPos
            } else {
                playbackError = "No streams found for S${ep.season}E${ep.episodeNumber}."
            }
        }
    }

    LaunchedEffect(currentStreamIndex, payload.season, payload.episode, payload.offline) {
        loadedTorrentUrl = null
        val stream = currentStream ?: return@LaunchedEffect
        val startAt = if (currentPositionMs > 5000L && payload.startPositionMs == 0L) {
            currentPositionMs
        } else {
            payload.startPositionMs
        }
        if (stream.isTorrent && payload.offline == null) {
            playbackError = null
            isBuffering = true
            exoPlayer.stop()
            val magnet = stream.magnetUri
            if (magnet.isNullOrBlank()) {
                playbackError = "Invalid torrent stream magnet metadata."
            } else {
                TorrentStreamEngine.startStreaming(context, magnet, stream.fileIdx)
            }
        } else {
            TorrentStreamEngine.stopStreaming()
            loadStreamIntoPlayer(stream, startAt)
        }
    }

    LaunchedEffect(torrentState.localStreamUrl, torrentState.errorMessage, currentStream) {
        val stream = currentStream ?: return@LaunchedEffect
        if (!stream.isTorrent || payload.offline != null) return@LaunchedEffect
        torrentState.errorMessage?.let { err ->
            isBuffering = false
            playbackError = err
            return@LaunchedEffect
        }
        val localUrl = torrentState.localStreamUrl
        if (!localUrl.isNullOrBlank() && localUrl != loadedTorrentUrl) {
            loadedTorrentUrl = localUrl
            val startAt = if (currentPositionMs > 5000L && payload.startPositionMs == 0L) {
                currentPositionMs
            } else {
                payload.startPositionMs
            }
            loadStreamIntoPlayer(stream.copy(url = localUrl, type = "mp4"), startAt)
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
            TorrentStreamEngine.stopStreaming()
        }
    }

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

    // Auto-hide controls after 4s (or 2.5s when locked)
    LaunchedEffect(controlsVisible, isPlaying, isLocked) {
        if (controlsVisible && (isPlaying || isLocked)) {
            delay(if (isLocked) 2500 else 4000)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekBadgeState) {
        if (seekBadgeState != null) {
            delay(650)
            seekBadgeState = null
        }
    }
    LaunchedEffect(hudLabel) {
        if (hudLabel != null) {
            delay(1000)
            hudLabel = null
        }
    }

    LaunchedEffect(nextEpisodeCountdown) {
        val cur = nextEpisodeCountdown ?: return@LaunchedEffect
        if (cur <= 0) {
            findNextEpisode()?.let(::switchToEpisode)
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

        // Touch Gesture Layer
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
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val stepMs = settings.seekIntervalSeconds * 1000L
                                if (offset.x < size.width / 2f) {
                                    val next = (exoPlayer.currentPosition - stepMs).coerceAtLeast(0L)
                                    exoPlayer.seekTo(next)
                                    currentPositionMs = next
                                    seekBadgeState = "-${settings.seekIntervalSeconds}s" to false
                                } else {
                                    val maxDur = exoPlayer.duration.coerceAtLeast(0L)
                                    val next = if (maxDur > 0L) (exoPlayer.currentPosition + stepMs).coerceAtMost(maxDur)
                                    else exoPlayer.currentPosition + stepMs
                                    exoPlayer.seekTo(next)
                                    currentPositionMs = next
                                    seekBadgeState = "+${settings.seekIntervalSeconds}s" to true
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
                                        val delta = -dragAmount.y / (size.height * 0.7f)
                                        currentBrightness = (currentBrightness + delta).coerceIn(0.02f, 1f)
                                        activity?.window?.let { win ->
                                            val lp = win.attributes
                                            lp.screenBrightness = currentBrightness
                                            win.attributes = lp
                                        }
                                        hudIsBrightness = true
                                        hudProgress = currentBrightness
                                        hudLabel = "${(currentBrightness * 100).toInt()}%"
                                    }
                                    2 -> {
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
                                        hudLabel = "${(updatedFrac * 100).toInt()}%"
                                    }
                                    3 -> {
                                        if (durationMs > 0L) {
                                            val deltaMs = ((accumulatedDragX / size.width) * 120_000f).toLong()
                                            val target = (dragStartPosMs + deltaMs).coerceIn(0L, durationMs)
                                            scrubPreviewMs = target
                                            val sign = if (deltaMs >= 0) "+" else "-"
                                            dragSeekDeltaText = "${formatTime(target)}  ($sign${formatTime(abs(deltaMs))})"
                                        }
                                    }
                                }
                            }
                        )
                    }
            )
        }

        if (currentStream?.isTorrent == true && torrentState.isPreparing && playbackError == null && !isInPipMode) {
            Surface(
                color = CineColors.SurfaceDark.copy(alpha = 0.92f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    CircularProgressIndicator(color = CineColors.AccentBright, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Preparing P2P Stream",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = torrentState.statusText.ifBlank { "Connecting to torrent peers..." },
                            color = CineColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        } else if (isBuffering && playbackError == null && !isInPipMode && (!controlsVisible || isLocked)) {
            CircularProgressIndicator(
                color = CineColors.AccentBright,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        seekBadgeState?.let { (txt, forward) ->
            DoubleTapRippleHud(secondsText = txt, isForward = forward)
        }

        dragSeekDeltaText?.let { txt ->
            HorizontalSeekHud(text = txt)
        }

        hudLabel?.let { label ->
            VerticalGestureMeterHud(
                isBrightness = hudIsBrightness,
                progress = hudProgress,
                label = label
            )
        }

        if (!isInPipMode) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                val prevEpisode = payload.episode?.let { cur ->
                    payload.episodesInSeason.filter { it.episodeNumber < cur }.maxByOrNull { it.episodeNumber }
                }
                val seekBy: (Long) -> Unit = { delta ->
                    val max = exoPlayer.duration.coerceAtLeast(0L)
                    val target = (exoPlayer.currentPosition + delta).coerceAtLeast(0L)
                        .let { if (max > 0L) it.coerceAtMost(max) else it }
                    exoPlayer.seekTo(target)
                    currentPositionMs = target
                }
                if (isLocked) {
                    LockedOverlay(onUnlock = { isLocked = false })
                } else {
                    val episodeBadge = if (payload.season != null && payload.episode != null) {
                        "S${payload.season.toString().padStart(2, '0')} · E${payload.episode.toString().padStart(2, '0')}"
                    } else null
                    val qualityBadge = currentStream?.let { "${it.normalizedQuality} · ${it.displayFormat}" }
                    val subtitleLine = listOfNotNull(
                        payload.episodeTitle?.takeIf { it.isNotBlank() },
                        currentStream?.providerName?.takeIf { it.isNotBlank() },
                        torrentState.statusText.takeIf { currentStream?.isTorrent == true && it.isNotBlank() }
                    ).joinToString(" • ")

                    PlayerControls(
                        title = payload.detail.name,
                        episodeBadge = episodeBadge,
                        subtitle = subtitleLine,
                        qualityBadge = qualityBadge,
                        isOffline = payload.offline != null,
                        isPlaying = isPlaying,
                        showSpinner = isBuffering,
                        positionMs = if (isScrubbing) scrubPreviewMs else currentPositionMs,
                        durationMs = durationMs,
                        bufferedMs = bufferedPositionMs,
                        seekSeconds = settings.seekIntervalSeconds,
                        speedLabel = "${playbackSpeed}x",
                        resizeLabel = resizeModes[resizeModeIndex].second,
                        hasPrevious = prevEpisode != null,
                        hasNext = findNextEpisode() != null,
                        hasEpisodes = payload.episodesInSeason.isNotEmpty(),
                        canPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O,
                        onClose = onClose,
                        onPlayPause = { if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play() },
                        onSeekBy = seekBy,
                        onScrub = { isScrubbing = true; scrubPreviewMs = it },
                        onScrubEnd = {
                            exoPlayer.seekTo(scrubPreviewMs)
                            currentPositionMs = scrubPreviewMs
                            isScrubbing = false
                        },
                        onPrevious = { prevEpisode?.let(::switchToEpisode) },
                        onNext = { findNextEpisode()?.let(::switchToEpisode) },
                        onEpisodes = { showEpisodesDialog = true },
                        onSpeed = { showSpeedDialog = true },
                        onQuality = { showQualityDialog = true },
                        onAudio = { showAudioDialog = true },
                        onSubtitles = { showSubtitleDialog = true },
                        onResize = { resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size },
                        onRotate = onToggleOrientation,
                        onSources = { showSourceDialog = true },
                        onLock = { isLocked = true; controlsVisible = true },
                        onPip = onEnterPip
                    )
                }
            }
        }

        // Next Episode Auto-Play Overlay
        nextEpisodeCountdown?.let { sec ->
            val nextEp = findNextEpisode()
            if (nextEp != null) {
                Surface(
                    color = CineColors.SurfaceDark.copy(alpha = 0.95f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .safeDrawingPadding()
                        .padding(20.dp)
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(18.dp))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Up Next in ${sec}s",
                            color = CineColors.SkyAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "S${nextEp.season.toString().padStart(2, '0')}E${nextEp.episodeNumber.toString().padStart(2, '0')} • ${nextEp.displayTitle}",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton(onClick = { nextEpisodeCountdown = null }) {
                                Text("Cancel", color = CineColors.TextSecondary)
                            }
                            Button(
                                onClick = { switchToEpisode(nextEp) },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Play Now", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (isLoadingEpisode) {
            Surface(
                color = CineColors.GlassBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    CircularProgressIndicator(color = CineColors.AccentBright, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("Loading episode...", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        playbackError?.let { err ->
            Surface(
                color = CineColors.SurfaceDark.copy(alpha = 0.96f),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .border(1.dp, CineColors.CoralAccent.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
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
                        if (payload.offline == null && payload.streams.size > 1) {
                            TextButton(onClick = { showSourceDialog = true }) {
                                Text("Switch Source", color = CineColors.SkyAccent)
                            }
                        }
                        if (currentStreamIndex + 1 < payload.streams.size && payload.offline == null) {
                            Button(
                                onClick = { currentStreamIndex += 1 },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                            ) {
                                Text("Try Next Stream")
                            }
                        } else {
                            Button(
                                onClick = {
                                    currentStream?.let { st ->
                                        if (st.isTorrent && !st.magnetUri.isNullOrBlank()) {
                                            playbackError = null
                                            isBuffering = true
                                            TorrentStreamEngine.startStreaming(context, st.magnetUri!!, st.fileIdx)
                                        } else {
                                            loadStreamIntoPlayer(st, currentPositionMs)
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        }
    }

    // SIDE PANELS
    if (showSpeedDialog) {
        PlayerPanel(
            onDismissRequest = { showSpeedDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Playback Speed", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { spd ->
                        val active = playbackSpeed == spd
                        PanelOptionRow(
                            title = if (spd == 1.0f) "1.0x (Normal)" else "${spd}x",
                            selected = active,
                            onClick = {
                                playbackSpeed = spd
                                exoPlayer.playbackParameters = PlaybackParameters(spd)
                                showSpeedDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSpeedDialog = false }) { Text("Close") }
            }
        )
    }

    if (showSourceDialog) {
        PlayerPanel(
            onDismissRequest = { showSourceDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Stream Sources", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    payload.streams.forEachIndexed { idx, st ->
                        val active = idx == currentStreamIndex && payload.offline == null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) CineColors.Accent.copy(alpha = 0.16f) else CineColors.SurfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (active) CineColors.AccentBright.copy(alpha = 0.6f) else CineColors.GlassBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    val keepPos = exoPlayer.currentPosition
                                    currentPositionMs = keepPos
                                    payload = payload.copy(startPositionMs = keepPos, offline = null)
                                    currentStreamIndex = idx
                                    showSourceDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(
                                    "${st.normalizedQuality} • ${st.displayFormat}",
                                    color = CineColors.SkyAccent,
                                    fontSize = 11.sp
                                )
                            }
                            if (active) {
                                Icon(Icons.Rounded.Check, null, tint = CineColors.AccentBright)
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

    if (showEpisodesDialog) {
        PlayerPanel(
            onDismissRequest = { showEpisodesDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = {
                Text(
                    text = payload.season?.let { "Season $it Episodes" } ?: "Episodes",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    payload.episodesInSeason.forEach { ep ->
                        val isCurrent = ep.season == payload.season && ep.episodeNumber == payload.episode
                        val isOffline = Downloads.findCompleted(payload.detail.id, ep.season, ep.episodeNumber) != null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isCurrent) CineColors.Accent.copy(alpha = 0.16f) else CineColors.SurfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isCurrent) CineColors.AccentBright.copy(alpha = 0.6f) else CineColors.GlassBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    if (!isCurrent) switchToEpisode(ep) else showEpisodesDialog = false
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "E${ep.episodeNumber.toString().padStart(2, '0')}",
                                color = if (isCurrent) CineColors.AccentBright else CineColors.SkyAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = ep.displayTitle,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isOffline) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.DownloadDone, "Offline", tint = CineColors.EmeraldBadge, modifier = Modifier.size(16.dp))
                            }
                            if (isCurrent) {
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Rounded.PlayArrow, "Playing", tint = CineColors.AccentBright, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEpisodesDialog = false }) { Text("Close") }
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
private fun PanelOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CineColors.Accent.copy(alpha = 0.16f) else CineColors.SurfaceElevated)
            .border(
                width = 1.dp,
                color = if (selected) CineColors.AccentBright.copy(alpha = 0.6f) else CineColors.GlassBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Rounded.Check, null, tint = CineColors.AccentBright, modifier = Modifier.size(18.dp))
        }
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
    PlayerPanel(
        onDismissRequest = onDismiss,
        containerColor = CineColors.SurfaceDark,
        title = { Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold) },
        text = {
            if (options.isEmpty() && includeOffOrAutoLabel == null) {
                Text(
                    text = "No alternate tracks available for this stream.",
                    color = CineColors.TextSecondary,
                    fontSize = 13.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (includeOffOrAutoLabel != null) {
                        PanelOptionRow(
                            title = includeOffOrAutoLabel,
                            selected = isOffOrAutoSelected,
                            onClick = onSelectOffOrAuto
                        )
                    }
                    options.forEach { opt ->
                        PanelOptionRow(
                            title = opt.label,
                            selected = opt.selected && !isOffOrAutoSelected,
                            onClick = { onSelectTrack(opt) }
                        )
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
