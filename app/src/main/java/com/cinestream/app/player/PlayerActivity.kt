package com.cinestream.app.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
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
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.cinestream.app.CineStreamApp
import com.cinestream.app.data.network.HttpClientProvider
import com.cinestream.app.model.AspectRatioMode
import com.cinestream.app.model.DownloadRecord
import com.cinestream.app.model.MetaVideo
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.ui.components.BadgePill
import com.cinestream.app.ui.components.FormatBadge
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.QualityBadge
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.CineStreamTheme
import com.cinestream.app.ui.theme.PrimaryGradient
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.io.File
import java.util.Locale

@Serializable
data class PlayerLaunchPayload(
    val metaId: String,
    val type: String,
    val title: String,
    val poster: String? = null,
    val backdrop: String? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val startPositionMs: Long = 0L,
    val isOffline: Boolean = false,
    val selectedStream: ResolvedStream? = null,
    val allStreams: List<ResolvedStream> = emptyList(),
    val episodes: List<MetaVideo> = emptyList(),
    val offlineRecord: DownloadRecord? = null
)

enum class PlayerPanel {
    NONE, SPEED, SOURCES, EPISODES, AUDIO, SUBTITLES, QUALITY
}

@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    companion object {
        private const val EXTRA_PAYLOAD = "player_payload_json"

        fun launch(context: Context, payload: PlayerLaunchPayload) {
            val encoded = HttpClientProvider.json.encodeToString(PlayerLaunchPayload.serializer(), payload)
            val intent = Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_PAYLOAD, encoded)
            }
            context.startActivity(intent)
        }
    }

    private lateinit var torrentEngine: TorrentStreamEngine
    private var exoPlayer: ExoPlayer? = null
    private var isInPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        val app = application as CineStreamApp
        val settings = app.repository.settings.value
        if (settings.autoLandscapeFullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        val rawPayload = intent.getStringExtra(EXTRA_PAYLOAD).orEmpty()
        val payload = runCatching {
            HttpClientProvider.json.decodeFromString(PlayerLaunchPayload.serializer(), rawPayload)
        }.getOrNull() ?: run {
            finish()
            return
        }

        torrentEngine = TorrentStreamEngine(this)

        setContent {
            CineStreamTheme {
                CinemaPlayerScreen(
                    app = app,
                    initialPayload = payload,
                    torrentEngine = torrentEngine,
                    isInPip = isInPip,
                    onBindPlayer = { exoPlayer = it },
                    onToggleOrientation = {
                        requestedOrientation =
                            if (requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            }
                    },
                    onEnterPip = { enterPipMode() },
                    onAdjustBrightness = { value ->
                        val lp = window.attributes
                        lp.screenBrightness = value.coerceIn(0.05f, 1.0f)
                        window.attributes = lp
                    },
                    onCurrentBrightness = {
                        window.attributes.screenBrightness.takeIf { it > 0f } ?: 0.5f
                    },
                    onBack = { finish() }
                )
            }
        }
    }

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun enterPipMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode)
        isInPip = isInPictureInPictureMode
    }

    override fun onDestroy() {
        super.onDestroy()
        torrentEngine.stop()
        exoPlayer?.release()
        exoPlayer = null
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun CinemaPlayerScreen(
    app: CineStreamApp,
    initialPayload: PlayerLaunchPayload,
    torrentEngine: TorrentStreamEngine,
    isInPip: Boolean,
    onBindPlayer: (ExoPlayer) -> Unit,
    onToggleOrientation: () -> Unit,
    onEnterPip: () -> Unit,
    onAdjustBrightness: (Float) -> Unit,
    onCurrentBrightness: () -> Float,
    onBack: () -> Unit
) {
    val repo = app.repository
    val settings by repo.settings.collectAsState()
    val downloads by repo.downloads.collectAsState()
    val torrentHud by torrentEngine.hudState.collectAsState()

    var currentPayload by remember { mutableStateOf(initialPayload) }
    var activeStream by remember { mutableStateOf(initialPayload.selectedStream) }
    var activePanel by remember { mutableStateOf(PlayerPanel.NONE) }
    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(initialPayload.startPositionMs) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedPosMs by remember { mutableLongStateOf(0L) }
    var showRemainingTime by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var aspectMode by remember { mutableStateOf(settings.aspectRatioMode) }
    var tracks by remember { mutableStateOf(Tracks.EMPTY) }
    var upNextSeconds by remember { mutableIntStateOf(-1) }

    // Gesture HUD states
    var doubleTapHud by remember { mutableStateOf<Pair<Boolean, Int>?>(null) } // isForward to seconds
    var brightnessHud by remember { mutableStateOf<Float?>(null) }
    var volumeHud by remember { mutableStateOf<Float?>(null) }
    var scrubHud by remember { mutableStateOf<Pair<Long, Long>?>(null) } // targetMs to deltaMs
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val audioManager = remember { app.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    val player = remember {
        ExoPlayer.Builder(app).build().also {
            it.playWhenReady = true
            onBindPlayer(it)
        }
    }

    fun saveCurrentProgress(forceCompleted: Boolean = false) {
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.coerceAtLeast(0L)
        if (dur <= 0L) return
        val key = if (currentPayload.season != null && currentPayload.episode != null) {
            "${currentPayload.metaId}_s${currentPayload.season}e${currentPayload.episode}"
        } else currentPayload.metaId
        repo.recordWatchProgress(
            WatchHistoryItem(
                contentKey = key,
                metaId = currentPayload.metaId,
                type = currentPayload.type,
                title = currentPayload.title,
                episodeTitle = currentPayload.episodeTitle,
                season = currentPayload.season,
                episode = currentPayload.episode,
                poster = currentPayload.poster,
                backdrop = currentPayload.backdrop,
                positionMs = pos,
                durationMs = dur,
                completed = forceCompleted || (pos.toFloat() / dur.toFloat() >= 0.92f)
            )
        )
    }

    fun loadMediaIntoPlayer(url: String, headers: Map<String, String>, seekMs: Long, offline: Boolean) {
        val dataSourceFactory = if (offline) {
            app.downloadVaultManager.createOfflineDataSourceFactory()
        } else {
            val mergedHeaders = buildMap {
                put("User-Agent", HttpClientProvider.CHROME_USER_AGENT)
                putAll(headers)
            }
            OkHttpDataSource.Factory(HttpClientProvider.okHttpClient)
                .setDefaultRequestProperties(mergedHeaders)
        }

        val subtitleConfigs = if (offline) {
            currentPayload.offlineRecord?.localSubtitles.orEmpty().map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(File(sub.filePath)))
                    .setMimeType(guessSubtitleMime(sub.filePath))
                    .setLanguage(sub.lang)
                    .setLabel(sub.label)
                    .build()
            }
        } else {
            activeStream?.subtitles.orEmpty().map { sub ->
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                    .setMimeType(guessSubtitleMime(sub.url))
                    .setLanguage(sub.lang)
                    .setLabel(sub.displayLabel)
                    .build()
            }
        }

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(url))
            .setSubtitleConfigurations(subtitleConfigs)
            .build()

        val mediaSource = DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(mediaItem)
        player.setMediaSource(mediaSource)
        player.prepare()
        if (seekMs > 0L) player.seekTo(seekMs)
        player.playbackParameters = PlaybackParameters(playbackSpeed)
        player.playWhenReady = true
    }

    // Trigger stream or torrent loading
    LaunchedEffect(activeStream, currentPayload.isOffline, currentPayload.offlineRecord) {
        val offlineRec = currentPayload.offlineRecord
        if (currentPayload.isOffline && offlineRec != null) {
            torrentEngine.stop()
            loadMediaIntoPlayer(offlineRec.streamUrl, offlineRec.headers, currentPayload.startPositionMs, offline = true)
        } else {
            val stream = activeStream
            if (stream != null) {
                if (stream.isTorrent && !stream.magnetUri.isNullOrBlank()) {
                    torrentEngine.startMagnet(stream.magnetUri, stream.fileIdx)
                } else if (!stream.url.isNullOrBlank()) {
                    torrentEngine.stop()
                    loadMediaIntoPlayer(stream.url, stream.headers, currentPayload.startPositionMs, offline = false)
                }
            }
        }
    }

    // Bind torrent local HTTP URL when ready
    LaunchedEffect(torrentHud.localStreamUrl) {
        val localUrl = torrentHud.localStreamUrl
        if (!localUrl.isNullOrBlank()) {
            loadMediaIntoPlayer(localUrl, emptyMap(), currentPayload.startPositionMs, offline = false)
        }
    }

    // Player listener
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) saveCurrentProgress()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_ENDED) {
                    saveCurrentProgress(forceCompleted = true)
                    val nextEp = findAdjacentEpisode(currentPayload, +1)
                    if (settings.autoPlayNextEpisode && nextEp != null) {
                        upNextSeconds = 5
                    }
                }
            }

            override fun onTracksChanged(newTracks: Tracks) {
                tracks = newTracks
            }
        }
        player.addListener(listener)
        onDispose {
            saveCurrentProgress()
            player.removeListener(listener)
        }
    }

    // Progress updater & 5s auto-save
    LaunchedEffect(player) {
        var tick = 0
        while (true) {
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            durationMs = player.duration.coerceAtLeast(0L)
            bufferedPosMs = player.bufferedPosition.coerceAtLeast(0L)
            tick++
            if (tick % 10 == 0 && player.isPlaying) {
                saveCurrentProgress()
            }
            delay(500L)
        }
    }

    // Auto-hide controls (4s unlocked, 2.5s locked)
    LaunchedEffect(controlsVisible, isLocked, activePanel, isPlaying) {
        if (controlsVisible && activePanel == PlayerPanel.NONE && isPlaying) {
            delay(if (isLocked) 2500L else 4000L)
            controlsVisible = false
        }
    }

    // Up Next 5s countdown
    LaunchedEffect(upNextSeconds) {
        if (upNextSeconds > 0) {
            delay(1000L)
            upNextSeconds -= 1
        } else if (upNextSeconds == 0) {
            val nextEp = findAdjacentEpisode(currentPayload, +1)
            upNextSeconds = -1
            if (nextEp != null) {
                val offlineNext = downloads.firstOrNull {
                    it.metaId == currentPayload.metaId && it.season == nextEp.season && it.episode == nextEp.episodeNumber
                }
                currentPayload = currentPayload.copy(
                    season = nextEp.season,
                    episode = nextEp.episodeNumber,
                    episodeTitle = nextEp.displayTitle,
                    startPositionMs = 0L,
                    isOffline = offlineNext != null,
                    offlineRecord = offlineNext
                )
            }
        }
    }

    // Clear transient HUDs
    LaunchedEffect(doubleTapHud) {
        if (doubleTapHud != null) {
            delay(650L)
            doubleTapHud = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
            .pointerInput(isLocked, settings.seekIntervalSeconds) {
                detectTapGestures(
                    onTap = {
                        if (activePanel != PlayerPanel.NONE) {
                            activePanel = PlayerPanel.NONE
                        } else {
                            controlsVisible = !controlsVisible
                        }
                    },
                    onDoubleTap = { offset ->
                        if (isLocked) return@detectTapGestures
                        val isRight = offset.x >= containerSize.width / 2f
                        val deltaSec = settings.seekIntervalSeconds
                        val target = (player.currentPosition + (if (isRight) deltaSec else -deltaSec) * 1000L)
                            .coerceIn(0L, player.duration.coerceAtLeast(0L))
                        player.seekTo(target)
                        doubleTapHud = isRight to deltaSec
                    }
                )
            }
            .pointerInput(isLocked) {
                var mode = 0 // 1 = brightness, 2 = volume, 3 = horizontal scrub
                var startVal = 0f
                var scrubStartMs = 0L
                var scrubTargetMs = 0L
                detectDragGestures(
                    onDragStart = { startOffset ->
                        if (isLocked) return@detectDragGestures
                        mode = 0
                        scrubStartMs = player.currentPosition
                        scrubTargetMs = scrubStartMs
                        startVal = if (startOffset.x < containerSize.width / 2f) {
                            onCurrentBrightness()
                        } else {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                        }
                    },
                    onDragEnd = {
                        if (mode == 3) {
                            player.seekTo(scrubTargetMs)
                        }
                        brightnessHud = null
                        volumeHud = null
                        scrubHud = null
                        mode = 0
                    },
                    onDragCancel = {
                        brightnessHud = null
                        volumeHud = null
                        scrubHud = null
                        mode = 0
                    },
                    onDrag = { change, dragAmount ->
                        if (isLocked) return@detectDragGestures
                        change.consume()
                        if (mode == 0) {
                            mode = if (kotlin.math.abs(dragAmount.x) > kotlin.math.abs(dragAmount.y)) {
                                3
                            } else if (change.position.x < containerSize.width / 2f) {
                                1
                            } else {
                                2
                            }
                        }
                        when (mode) {
                            1 -> {
                                startVal = (startVal - dragAmount.y / (containerSize.height.coerceAtLeast(1) * 0.7f))
                                    .coerceIn(0.05f, 1.0f)
                                onAdjustBrightness(startVal)
                                brightnessHud = startVal
                            }
                            2 -> {
                                startVal = (startVal - dragAmount.y / (containerSize.height.coerceAtLeast(1) * 0.7f))
                                    .coerceIn(0f, 1.0f)
                                val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                audioManager.setStreamVolume(
                                    AudioManager.STREAM_MUSIC,
                                    (startVal * maxVol).toInt(),
                                    0
                                )
                                volumeHud = startVal
                            }
                            3 -> {
                                val deltaMs = (dragAmount.x * 160f).toLong()
                                scrubTargetMs = (scrubTargetMs + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
                                scrubHud = scrubTargetMs to (scrubTargetMs - scrubStartMs)
                            }
                        }
                    }
                )
            }
    ) {
        // Video Surface
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    this.player = player
                    resizeMode = aspectMode.toResizeMode()
                }
            },
            update = { view ->
                view.resizeMode = aspectMode.toResizeMode()
            }
        )

        // P2P Preparing HUD
        if (torrentHud.active && !torrentHud.ready) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(CineColors.GlassBg)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (torrentHud.error == null) {
                        CircularProgressIndicator(color = CineColors.GoldBadge, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Preparing P2P Stream", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${torrentHud.progressPercent}% • ${torrentHud.downloadRateKbps} KB/s • ${torrentHud.seeds} seeds",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.GoldBadge
                        )
                    } else {
                        Text("P2P Stream Error", style = MaterialTheme.typography.titleMedium, color = CineColors.CoralAccent)
                        Spacer(Modifier.height(4.dp))
                        Text(torrentHud.error!!, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Gesture HUDs
        doubleTapHud?.let { (isForward, secs) ->
            Box(
                modifier = Modifier
                    .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 36.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(CineColors.GlassBg)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(32.dp))
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isForward) "+${secs}s" else "-${secs}s",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        brightnessHud?.let { level ->
            VerticalMeterHud(
                icon = Icons.Rounded.BrightnessHigh,
                level = level,
                barColor = CineColors.GoldBadge,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 28.dp)
            )
        }

        volumeHud?.let { level ->
            VerticalMeterHud(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                level = level,
                barColor = CineColors.SkyAccent,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 28.dp)
            )
        }

        scrubHud?.let { (target, delta) ->
            val sign = if (delta >= 0) "+" else "-"
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CineColors.GlassBg)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = "${formatDuration(target)} ($sign${formatDuration(kotlin.math.abs(delta))})",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        // Player Controls Overlay
        if (!isInPip) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                if (isLocked) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .safeDrawingPadding()
                            .padding(24.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .clip(RoundedCornerShape(24.dp))
                                .background(CineColors.GlassBg)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(24.dp))
                                .clickable { isLocked = false }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = CineColors.AccentBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Screen Locked • Tap to Unlock", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                } else {
                    PlayerControlsOverlay(
                        payload = currentPayload,
                        activeStream = activeStream,
                        torrentHud = torrentHud,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        currentPosMs = currentPosMs,
                        durationMs = durationMs,
                        bufferedPosMs = bufferedPosMs,
                        showRemainingTime = showRemainingTime,
                        seekIntervalSeconds = settings.seekIntervalSeconds,
                        playbackSpeed = playbackSpeed,
                        aspectMode = aspectMode,
                        hasPrevEpisode = findAdjacentEpisode(currentPayload, -1) != null,
                        hasNextEpisode = findAdjacentEpisode(currentPayload, +1) != null,
                        onBack = onBack,
                        onPlayPause = {
                            if (player.isPlaying) player.pause() else player.play()
                        },
                        onSeekBy = { deltaMs ->
                            val target = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
                            player.seekTo(target)
                        },
                        onSeekTo = { posMs -> player.seekTo(posMs) },
                        onToggleRemaining = { showRemainingTime = !showRemainingTime },
                        onPrevEpisode = {
                            findAdjacentEpisode(currentPayload, -1)?.let { ep ->
                                currentPayload = currentPayload.copy(
                                    season = ep.season,
                                    episode = ep.episodeNumber,
                                    episodeTitle = ep.displayTitle,
                                    startPositionMs = 0L
                                )
                            }
                        },
                        onNextEpisode = {
                            findAdjacentEpisode(currentPayload, +1)?.let { ep ->
                                currentPayload = currentPayload.copy(
                                    season = ep.season,
                                    episode = ep.episodeNumber,
                                    episodeTitle = ep.displayTitle,
                                    startPositionMs = 0L
                                )
                            }
                        },
                        onCycleAspect = {
                            val values = AspectRatioMode.entries
                            aspectMode = values[(values.indexOf(aspectMode) + 1) % values.size]
                        },
                        onOpenPanel = { activePanel = it },
                        onPip = onEnterPip,
                        onRotate = onToggleOrientation,
                        onLock = { isLocked = true }
                    )
                }
            }

            // Up Next Countdown Card
            AnimatedVisibility(
                visible = upNextSeconds >= 0,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .safeDrawingPadding()
                    .padding(24.dp),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val nextEp = findAdjacentEpisode(currentPayload, +1)
                Column(
                    modifier = Modifier
                        .width(280.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CineColors.GlassBg)
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Text("Up Next in ${upNextSeconds}s", style = MaterialTheme.typography.titleMedium, color = CineColors.SkyAccent)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = nextEp?.let { "S%02d · E%02d — %s".format(it.season, it.episodeNumber, it.displayTitle) } ?: "Next Episode",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { upNextSeconds = -1 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel", color = Color.White)
                        }
                        Button(
                            onClick = { upNextSeconds = 0 },
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Play Now")
                        }
                    }
                }
            }

            // Right-Side Frosted Glass Drawers
            AnimatedVisibility(
                visible = activePanel != PlayerPanel.NONE,
                modifier = Modifier.align(Alignment.CenterEnd),
                enter = slideInHorizontally { it },
                exit = slideOutHorizontally { it }
            ) {
                PlayerSideDrawer(
                    panel = activePanel,
                    playbackSpeed = playbackSpeed,
                    allStreams = currentPayload.allStreams,
                    activeStream = activeStream,
                    episodes = currentPayload.episodes,
                    currentSeason = currentPayload.season,
                    currentEpisode = currentPayload.episode,
                    downloads = downloads,
                    metaId = currentPayload.metaId,
                    tracks = tracks,
                    onSelectSpeed = { spd ->
                        playbackSpeed = spd
                        player.playbackParameters = PlaybackParameters(spd)
                        activePanel = PlayerPanel.NONE
                    },
                    onSelectStream = { stream ->
                        currentPayload = currentPayload.copy(
                            startPositionMs = player.currentPosition,
                            isOffline = false
                        )
                        activeStream = stream
                        activePanel = PlayerPanel.NONE
                    },
                    onSelectEpisode = { ep ->
                        val offlineMatch = downloads.firstOrNull {
                            it.metaId == currentPayload.metaId && it.season == ep.season && it.episode == ep.episodeNumber
                        }
                        currentPayload = currentPayload.copy(
                            season = ep.season,
                            episode = ep.episodeNumber,
                            episodeTitle = ep.displayTitle,
                            startPositionMs = 0L,
                            isOffline = offlineMatch != null,
                            offlineRecord = offlineMatch
                        )
                        activePanel = PlayerPanel.NONE
                    },
                    onSelectTrack = { trackType, group, trackIndex ->
                        val paramsBuilder = player.trackSelectionParameters.buildUpon()
                        if (group == null) {
                            if (trackType == C.TRACK_TYPE_TEXT) {
                                paramsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                            } else {
                                paramsBuilder.clearOverridesOfType(trackType)
                            }
                        } else {
                            paramsBuilder.setTrackTypeDisabled(trackType, false)
                            paramsBuilder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, trackIndex))
                        }
                        player.trackSelectionParameters = paramsBuilder.build()
                        activePanel = PlayerPanel.NONE
                    },
                    onClose = { activePanel = PlayerPanel.NONE }
                )
            }
        }
    }
}

@Composable
private fun VerticalMeterHud(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    level: Float,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(CineColors.GlassBg)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(20.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(110.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(CineColors.SurfaceHighlight),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(level.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(3.dp))
                    .background(barColor)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text("${(level * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun PlayerControlsOverlay(
    payload: PlayerLaunchPayload,
    activeStream: ResolvedStream?,
    torrentHud: TorrentHudState,
    isPlaying: Boolean,
    isBuffering: Boolean,
    currentPosMs: Long,
    durationMs: Long,
    bufferedPosMs: Long,
    showRemainingTime: Boolean,
    seekIntervalSeconds: Int,
    playbackSpeed: Float,
    aspectMode: AspectRatioMode,
    hasPrevEpisode: Boolean,
    hasNextEpisode: Boolean,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleRemaining: () -> Unit,
    onPrevEpisode: () -> Unit,
    onNextEpisode: () -> Unit,
    onCycleAspect: () -> Unit,
    onOpenPanel: (PlayerPanel) -> Unit,
    onPip: () -> Unit,
    onRotate: () -> Unit,
    onLock: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xB307090F), Color(0x2207090F), Color(0xCC07090F))
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = payload.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (payload.season != null && payload.episode != null) {
                            BadgePill(
                                text = "S%02d · E%02d".format(payload.season, payload.episode),
                                bgColor = CineColors.SkyAccent.copy(alpha = 0.2f),
                                textColor = CineColors.SkyAccent
                            )
                        }
                        if (payload.isOffline) {
                            BadgePill("OFFLINE", CineColors.EmeraldBadge.copy(alpha = 0.22f), CineColors.EmeraldBadge)
                        } else if (activeStream != null) {
                            BadgePill(
                                "${activeStream.quality.shortLabel} · ${activeStream.format.label}",
                                CineColors.SurfaceElevated,
                                CineColors.TextPrimary
                            )
                        }
                    }
                    val subtitleText = when {
                        payload.isOffline -> "Private Offline Vault"
                        torrentHud.active -> torrentHud.statusText
                        activeStream != null -> activeStream.providerName
                        else -> ""
                    }
                    if (subtitleText.isNotBlank()) {
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelMedium,
                            color = CineColors.TextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (payload.episodes.isNotEmpty()) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.List,
                        contentDescription = "Episodes",
                        onClick = { onOpenPanel(PlayerPanel.EPISODES) }
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    GlassIconButton(
                        icon = Icons.Rounded.PictureInPictureAlt,
                        contentDescription = "Picture-in-Picture",
                        onClick = onPip
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.ScreenRotation,
                    contentDescription = "Rotate Screen",
                    onClick = onRotate
                )
                GlassIconButton(
                    icon = Icons.Rounded.LockOpen,
                    contentDescription = "Lock Controls",
                    onClick = onLock
                )
            }
        }

        // Center 5-slot Transport Controls
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            GlassIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous Episode",
                onClick = { if (hasPrevEpisode) onPrevEpisode() },
                tint = if (hasPrevEpisode) Color.White else CineColors.TextMuted.copy(alpha = 0.4f)
            )
            GlassIconButton(
                icon = Icons.Rounded.Replay10,
                contentDescription = "Rewind ${seekIntervalSeconds}s",
                onClick = { onSeekBy(-seekIntervalSeconds * 1000L) },
                size = 46.dp
            )

            // Play/Pause Crimson Radial Orb with buffering spinner ring
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(CineColors.AccentBright, CineColors.AccentDeep))
                    )
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(64.dp)
                    )
                }
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            GlassIconButton(
                icon = Icons.Rounded.Forward10,
                contentDescription = "Forward ${seekIntervalSeconds}s",
                onClick = { onSeekBy(seekIntervalSeconds * 1000L) },
                size = 46.dp
            )
            GlassIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Next Episode",
                onClick = { if (hasNextEpisode) onNextEpisode() },
                tint = if (hasNextEpisode) Color.White else CineColors.TextMuted.copy(alpha = 0.4f)
            )
        }

        // Bottom Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(currentPosMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Spacer(Modifier.width(10.dp))
                CinemaSeekBar(
                    currentMs = currentPosMs,
                    bufferedMs = bufferedPosMs,
                    durationMs = durationMs,
                    onSeek = onSeekTo,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                val rightTime = if (showRemainingTime && durationMs > 0L) {
                    "-${formatDuration((durationMs - currentPosMs).coerceAtLeast(0L))}"
                } else {
                    formatDuration(durationMs)
                }
                Text(
                    text = rightTime,
                    style = MaterialTheme.typography.labelMedium,
                    color = CineColors.TextSecondary,
                    modifier = Modifier.clickable(onClick = onToggleRemaining)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DockPill("Subtitles", Icons.Rounded.Subtitles) { onOpenPanel(PlayerPanel.SUBTITLES) }
                DockPill("Audio", Icons.Rounded.Audiotrack) { onOpenPanel(PlayerPanel.AUDIO) }
                DockPill("Quality", Icons.Rounded.HighQuality) { onOpenPanel(PlayerPanel.QUALITY) }
                DockPill(
                    "Speed · ${String.format(Locale.US, "%.2gx", playbackSpeed)}",
                    Icons.Rounded.Speed
                ) { onOpenPanel(PlayerPanel.SPEED) }
                DockPill("Screen · ${aspectMode.label}", Icons.Rounded.AspectRatio) { onCycleAspect() }
                if (payload.allStreams.isNotEmpty()) {
                    DockPill("Sources", Icons.Rounded.Tune) { onOpenPanel(PlayerPanel.SOURCES) }
                }
                DockPill("Skip +85s", Icons.Rounded.FastForward) { onSeekBy(85_000L) }
                if (payload.episodes.isNotEmpty()) {
                    DockPill("Episodes", Icons.AutoMirrored.Rounded.List) { onOpenPanel(PlayerPanel.EPISODES) }
                }
            }
        }
    }
}

@Composable
private fun CinemaSeekBar(
    currentMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var draggingFraction by remember { mutableStateOf<Float?>(null) }
    var barWidth by remember { mutableFloatStateOf(1f) }
    val playedFraction = draggingFraction ?: if (durationMs > 0L) {
        (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val bufferedFraction = if (durationMs > 0L) {
        (bufferedMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(modifier = modifier) {
        draggingFraction?.let { frac ->
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(CineColors.GlassBg)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = formatDuration((frac * durationMs).toLong()),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .onSizeChanged { barWidth = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L) {
                            val frac = (offset.x / barWidth).coerceIn(0f, 1f)
                            onSeek((frac * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            draggingFraction = (offset.x / barWidth).coerceIn(0f, 1f)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            draggingFraction = (change.position.x / barWidth).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            draggingFraction?.let { frac ->
                                if (durationMs > 0L) onSeek((frac * durationMs).toLong())
                            }
                            draggingFraction = null
                        },
                        onDragCancel = { draggingFraction = null }
                    )
                }
        ) {
            val trackH = 4.dp.toPx()
            val y = (size.height - trackH) / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)

            drawRoundRect(
                color = CineColors.SurfaceHighlight,
                topLeft = Offset(0f, y),
                size = Size(size.width, trackH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = Color.White.copy(alpha = 0.35f),
                topLeft = Offset(0f, y),
                size = Size(size.width * bufferedFraction, trackH),
                cornerRadius = corner
            )
            drawRoundRect(
                brush = PrimaryGradient,
                topLeft = Offset(0f, y),
                size = Size(size.width * playedFraction, trackH),
                cornerRadius = corner
            )
            val thumbX = (size.width * playedFraction).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
            drawCircle(
                color = CineColors.AccentBright.copy(alpha = 0.35f),
                radius = 11.dp.toPx(),
                center = Offset(thumbX, size.height / 2f)
            )
            drawCircle(
                color = Color.White,
                radius = 6.dp.toPx(),
                center = Offset(thumbX, size.height / 2f)
            )
        }
    }
}

@Composable
private fun DockPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(CineColors.GlassBg)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun PlayerSideDrawer(
    panel: PlayerPanel,
    playbackSpeed: Float,
    allStreams: List<ResolvedStream>,
    activeStream: ResolvedStream?,
    episodes: List<MetaVideo>,
    currentSeason: Int?,
    currentEpisode: Int?,
    downloads: List<DownloadRecord>,
    metaId: String,
    tracks: Tracks,
    onSelectSpeed: (Float) -> Unit,
    onSelectStream: (ResolvedStream) -> Unit,
    onSelectEpisode: (MetaVideo) -> Unit,
    onSelectTrack: (Int, Tracks.Group?, Int) -> Unit,
    onClose: () -> Unit
) {
    val title = when (panel) {
        PlayerPanel.SPEED -> "Playback Speed"
        PlayerPanel.SOURCES -> "Stream Sources"
        PlayerPanel.EPISODES -> "Episodes"
        PlayerPanel.AUDIO -> "Audio Tracks"
        PlayerPanel.SUBTITLES -> "Subtitles"
        PlayerPanel.QUALITY -> "Video Quality"
        PlayerPanel.NONE -> ""
    }

    Column(
        modifier = Modifier
            .width(310.dp)
            .fillMaxHeight()
            .background(CineColors.GlassBg)
            .border(1.dp, CineColors.GlassBorder)
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            GlassIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close",
                onClick = onClose,
                size = 34.dp
            )
        }
        Spacer(Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            when (panel) {
                PlayerPanel.SPEED -> {
                    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
                    items(speeds) { spd ->
                        DrawerOptionRow(
                            title = "${spd}x",
                            subtitle = if (spd == 1.0f) "Normal" else null,
                            selected = playbackSpeed == spd,
                            onClick = { onSelectSpeed(spd) }
                        )
                    }
                }
                PlayerPanel.SOURCES -> {
                    items(allStreams) { stream ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (stream.id == activeStream?.id) CineColors.Accent.copy(alpha = 0.2f)
                                    else CineColors.SurfaceElevated
                                )
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                .clickable { onSelectStream(stream) }
                                .padding(10.dp)
                        ) {
                            Text(stream.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QualityBadge(stream.quality)
                                FormatBadge(stream.format)
                                stream.sizeLabel?.let { BadgePill(it, CineColors.SurfaceHighlight) }
                            }
                        }
                    }
                }
                PlayerPanel.EPISODES -> {
                    items(episodes) { ep ->
                        val isCurrent = ep.season == currentSeason && ep.episodeNumber == currentEpisode
                        val isOffline = downloads.any {
                            it.metaId == metaId && it.season == ep.season && it.episode == ep.episodeNumber
                        }
                        DrawerOptionRow(
                            title = "S%02d · E%02d — %s".format(ep.season, ep.episodeNumber, ep.displayTitle),
                            subtitle = if (isOffline) "Offline Ready" else ep.displayOverview.take(60),
                            selected = isCurrent,
                            onClick = { onSelectEpisode(ep) }
                        )
                    }
                }
                PlayerPanel.AUDIO -> {
                    val audioGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }
                    if (audioGroups.isEmpty()) {
                        item { Text("Default audio track active", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        audioGroups.forEach { group ->
                            for (i in 0 until group.length) {
                                val fmt = group.getTrackFormat(i)
                                val label = fmt.label ?: fmt.language?.uppercase(Locale.US) ?: "Track ${i + 1}"
                                item(key = "a_${group.hashCode()}_$i") {
                                    DrawerOptionRow(
                                        title = label,
                                        subtitle = fmt.sampleMimeType,
                                        selected = group.isTrackSelected(i),
                                        onClick = { onSelectTrack(C.TRACK_TYPE_AUDIO, group, i) }
                                    )
                                }
                            }
                        }
                    }
                }
                PlayerPanel.SUBTITLES -> {
                    item {
                        DrawerOptionRow(
                            title = "Off",
                            subtitle = "Disable subtitles",
                            selected = tracks.groups.none { it.type == C.TRACK_TYPE_TEXT && it.isSelected },
                            onClick = { onSelectTrack(C.TRACK_TYPE_TEXT, null, 0) }
                        )
                    }
                    val textGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }
                    textGroups.forEach { group ->
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = fmt.label ?: fmt.language?.uppercase(Locale.US) ?: "Subtitle ${i + 1}"
                            item(key = "t_${group.hashCode()}_$i") {
                                DrawerOptionRow(
                                    title = label,
                                    subtitle = fmt.language,
                                    selected = group.isTrackSelected(i),
                                    onClick = { onSelectTrack(C.TRACK_TYPE_TEXT, group, i) }
                                )
                            }
                        }
                    }
                }
                PlayerPanel.QUALITY -> {
                    item {
                        DrawerOptionRow(
                            title = "Auto",
                            subtitle = "Adaptive bitrate",
                            selected = false,
                            onClick = { onSelectTrack(C.TRACK_TYPE_VIDEO, null, 0) }
                        )
                    }
                    val videoGroups = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                    videoGroups.forEach { group ->
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            val label = if (fmt.height > 0) "${fmt.height}p" else "Video ${i + 1}"
                            val bitrate = if (fmt.bitrate > 0) "${fmt.bitrate / 1000} kbps" else null
                            item(key = "v_${group.hashCode()}_$i") {
                                DrawerOptionRow(
                                    title = label,
                                    subtitle = bitrate,
                                    selected = group.isTrackSelected(i),
                                    onClick = { onSelectTrack(C.TRACK_TYPE_VIDEO, group, i) }
                                )
                            }
                        }
                    }
                }
                PlayerPanel.NONE -> Unit
            }
        }
    }
}

@Composable
private fun DrawerOptionRow(
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CineColors.Accent.copy(alpha = 0.22f) else CineColors.SurfaceElevated)
            .border(1.dp, if (selected) CineColors.AccentBright else CineColors.GlassBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = CineColors.TextMuted, maxLines = 1)
            }
        }
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = CineColors.AccentBright, modifier = Modifier.size(18.dp))
        }
    }
}

private fun findAdjacentEpisode(payload: PlayerLaunchPayload, delta: Int): MetaVideo? {
    if (payload.episodes.isEmpty() || payload.season == null || payload.episode == null) return null
    val idx = payload.episodes.indexOfFirst { it.season == payload.season && it.episodeNumber == payload.episode }
    if (idx == -1) return null
    return payload.episodes.getOrNull(idx + delta)
}

@OptIn(UnstableApi::class)
private fun AspectRatioMode.toResizeMode(): Int = when (this) {
    AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
}

private fun guessSubtitleMime(pathOrUrl: String): String {
    val lower = pathOrUrl.lowercase(Locale.US)
    return when {
        lower.contains(".srt") -> MimeTypes.APPLICATION_SUBRIP
        lower.contains(".ass") || lower.contains(".ssa") -> MimeTypes.TEXT_SSA
        else -> MimeTypes.TEXT_VTT
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}
