package com.stremio.client.ui.screens

import android.app.Activity
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.stremio.client.data.download.VideoDownloader
import com.stremio.client.data.network.NetworkModule
import com.stremio.client.data.torrent.TorrentStreamEngine
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.MediaBadge
import com.stremio.client.ui.theme.OttColors
import com.stremio.client.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

private data class AudioTrackOption(
    val group: Tracks.Group,
    val trackIndex: Int,
    val label: String,
    val isSupported: Boolean,
    val isSelected: Boolean
)

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    streamUrl: String,
    title: String,
    fileIdx: Int? = null,
    headers: Map<String, String> = emptyMap(),
    onBack: () -> Unit,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current
    val isMagnet = streamUrl.startsWith("magnet:", ignoreCase = true)

    val torrentState by TorrentStreamEngine.playbackState.collectAsState()
    val effectivePlayUrl = if (isMagnet) torrentState.localStreamUrl else streamUrl

    val detail by viewModel.detailState.collectAsState()
    val serverUrl by viewModel.streamingServerUrl.collectAsState()
    var panel by remember { mutableStateOf<String?>(null) }
    var controls by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(true) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var seekTo by remember { mutableStateOf<Float?>(null) }
    var resumeAt by remember { mutableLongStateOf(0L) }
    var speed by remember { mutableFloatStateOf(1f) }
    var resize by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isLandscapeFullscreen by remember { mutableStateOf(true) }
    var audioTracks by remember { mutableStateOf<List<AudioTrackOption>>(emptyList()) }
    var audioUnsupportedWarning by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var playerErrorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(streamUrl, fileIdx) {
        if (isMagnet) {
            TorrentStreamEngine.startStreaming(context, streamUrl, fileIdx)
        }
    }

    var softwareDecode by remember(streamUrl) { mutableStateOf(false) }

    val trackSelector = remember(streamUrl, headers, softwareDecode) {
        DefaultTrackSelector(context).apply {
            setParameters(
                buildUponParameters()
                    .setExceedAudioConstraintsIfNecessary(true)
                    .setPreferredAudioLanguage(
                        mapOf("Hindi" to "hi", "English" to "en", "Tamil" to "ta", "Telugu" to "te")[
                            context.getSharedPreferences("prefs", 0).getString("lang", "Hindi")
                        ]
                    )
                    .setExceedRendererCapabilitiesIfNecessary(true)
                    .setAllowAudioMixedMimeTypeAdaptiveness(true)
                    .setAllowAudioMixedSampleRateAdaptiveness(true)
                    .setAllowAudioMixedChannelCountAdaptiveness(true)
            )
        }
    }

    val exoPlayer = remember(streamUrl, headers, softwareDecode) {
        val renderersFactory = DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            setEnableDecoderFallback(true)
            if (softwareDecode) {
                setMediaCodecSelector { mime, secure, tunneling ->
                    androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT
                        .getDecoderInfos(mime, secure, tunneling)
                        .sortedBy { it.hardwareAccelerated }
                }
            }
            setEnableAudioFloatOutput(false)
        }

        val customUa = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
            ?: NetworkModule.DEFAULT_USER_AGENT

        val dataSourceFactory = OkHttpDataSource.Factory(
            // No API headers or logging on video traffic, and patient timeouts
            NetworkModule.okHttpClient.newBuilder().apply { interceptors().clear() }
                .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS).build()
        )
            .setUserAgent(customUa)
            .apply {
                if (headers.isNotEmpty()) {
                    setDefaultRequestProperties(headers)
                }
            }

        val mediaSourceFactory = DefaultMediaSourceFactory(
            androidx.media3.datasource.DefaultDataSource.Factory(context, dataSourceFactory)
        )

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(50_000, 180_000, 2_000, 5_000)
                    .setTargetBufferBytes(96 * 1024 * 1024)
                    .setBackBuffer(20_000, true)
                    .build()
            )
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                volume = 1.0f
            }
    }

    var subsOn by remember { mutableStateOf(true) }
    var externalSub by remember(detail.selectedEpisodeId, detail.meta?.id) { mutableStateOf<String?>(null) }
    var onlineSubs by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(detail.selectedEpisodeId, detail.meta?.id) {
        val meta = detail.meta ?: return@LaunchedEffect
        onlineSubs = onlineSubtitles(meta.type, detail.selectedEpisodeId ?: meta.id)
    }

    val tried = remember { mutableSetOf<String>() }
    fun tryNext(): Boolean {
        tried.add(streamUrl)
        val next = viewModel.detailState.value.streams.mapNotNull { resolveStream(it, serverUrl, title) }
            .firstOrNull { it.streamUrl !in tried } ?: return false
        viewModel.setPlaybackRequest(next.streamUrl, next.title, next.fileIdx, next.headers)
        return true
    }

    var formatTry by remember(streamUrl) { mutableIntStateOf(0) }

    LaunchedEffect(exoPlayer, effectivePlayUrl, formatTry, externalSub) {
        if (!effectivePlayUrl.isNullOrBlank()) {
            playerErrorMessage = null
            isBuffering = true
            val mime = when (formatTry) {
                1 -> androidx.media3.common.MimeTypes.VIDEO_MP4 // plain file, format sniffed
                2 -> androidx.media3.common.MimeTypes.APPLICATION_M3U8
                3 -> androidx.media3.common.MimeTypes.APPLICATION_MPD
                else -> null
            }
            exoPlayer.setMediaItem(
                MediaItem.Builder().setUri(effectivePlayUrl).setMimeType(mime)
                    .setSubtitleConfigurations(
                        listOfNotNull(
                            externalSub?.let {
                                MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(it))
                                    .setMimeType(androidx.media3.common.MimeTypes.APPLICATION_SUBRIP)
                                    .setSelectionFlags(androidx.media3.common.C.SELECTION_FLAG_DEFAULT)
                                    .build()
                            }
                        )
                    ).build(),
                resumeAt
            )
            exoPlayer.setPlaybackSpeed(speed)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    playerErrorMessage = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                // 3001..3004 are the "cannot read this format" errors
                if (error.errorCode == 2004 && tryNext()) return
                if ((error.errorCode == 4001 || error.errorCode == 4003) && softwareDecode && tryNext()) return
                // 4001/4003: the hardware video decoder failed
                if ((error.errorCode == 4001 || error.errorCode == 4003) && !softwareDecode) {
                    resumeAt = exoPlayer.currentPosition
                    softwareDecode = true
                    return
                }
                if (error.errorCode == 4001 || error.errorCode == 4003) {
                    playerErrorMessage = "This phone can't decode this video. Choose a 1080p or H.264 link."
                    panel = "Server"
                    return
                }
                if (error.errorCode in 3001..3004) {
                    if (formatTry < 3) {
                        formatTry++
                    } else {
                        playerErrorMessage = "This link isn't a playable video. Choose another server."
                        panel = "Server"
                    }
                    return
                }
                val causeMsg = error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                playerErrorMessage = buildString {
                    append("Playback error (${error.errorCodeName})")
                    if (causeMsg != null) {
                        append(": ")
                        append(causeMsg)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val options = mutableListOf<AudioTrackOption>()
                var hasSelectedSupportedAudio = false

                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            val format = group.getTrackFormat(i)
                            val supported = group.isTrackSupported(i)
                            val selected = group.isTrackSelected(i)
                            if (selected && supported) {
                                hasSelectedSupportedAudio = true
                            }
                            val lang = format.language?.uppercase() ?: "UND"
                            val mime = format.sampleMimeType?.substringAfter("/")?.uppercase() ?: "AUDIO"
                            val ch = if (format.channelCount > 0) "${format.channelCount}ch" else ""
                            val customLabel = format.label?.takeIf { it.isNotBlank() }
                            val display = listOfNotNull(
                                customLabel ?: lang,
                                mime,
                                ch.takeIf { it.isNotBlank() },
                                if (!supported) "(Unsupported)" else null
                            ).joinToString(" • ")

                            options.add(
                                AudioTrackOption(
                                    group = group,
                                    trackIndex = i,
                                    label = display,
                                    isSupported = supported,
                                    isSelected = selected
                                )
                            )
                        }
                    }
                }

                audioTracks = options

                if (options.isNotEmpty() && !hasSelectedSupportedAudio) {
                    val firstSupported = options.firstOrNull { it.isSupported }
                    if (firstSupported != null) {
                        audioUnsupportedWarning = false
                        trackSelector.setParameters(
                            trackSelector.buildUponParameters()
                                .setOverrideForType(
                                    TrackSelectionOverride(
                                        firstSupported.group.mediaTrackGroup,
                                        firstSupported.trackIndex
                                    )
                                )
                        )
                    } else {
                        audioUnsupportedWarning = true
                    }
                } else {
                    audioUnsupportedWarning = false
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
        }
    }

    DisposableEffect(isLandscapeFullscreen) {
        activity?.let { act ->
            val window = act.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isLandscapeFullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose { }
    }

    DisposableEffect(Unit) {
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_STOP -> exoPlayer.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            activity?.let { act ->
                val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer.release()
        }
    }

    DisposableEffect(streamUrl) {
        onDispose { if (isMagnet) TorrentStreamEngine.stopStreaming() }
    }

    LaunchedEffect(exoPlayer) {
        while (true) {
            position = exoPlayer.currentPosition
            duration = exoPlayer.duration.coerceAtLeast(0L)
            playing = exoPlayer.playWhenReady
            delay(500)
        }
    }

    LaunchedEffect(controls, playing, panel, seekTo) {
        if (controls && playing && panel == null && seekTo == null) {
            delay(4000)
            controls = false
        }
    }

    val view = androidx.compose.ui.platform.LocalView.current
    DisposableEffect(view) {
        val focus = android.view.ViewTreeObserver.OnWindowFocusChangeListener { focused ->
            if (focused) activity?.let {
                WindowCompat.getInsetsController(it.window, it.window.decorView).hide(WindowInsetsCompat.Type.systemBars())
            }
        }
        view.viewTreeObserver.addOnWindowFocusChangeListener(focus)
        onDispose { view.viewTreeObserver.removeOnWindowFocusChangeListener(focus) }
    }

    val openInExternalPlayer = {
        val targetUrl = effectivePlayUrl ?: streamUrl
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(targetUrl), "video/*")
            if (headers.isNotEmpty()) {
                val headerArray = headers.flatMap { listOf(it.key, it.value) }.toTypedArray()
                putExtra("headers", headerArray)
            }
        }
        runCatching {
            exoPlayer.pause()
            context.startActivity(Intent.createChooser(intent, "Open in External Player"))
        }
        Unit
    }

    val startDownload = {
        if (isMagnet) {
            VideoDownloader.downloadTorrentVideo(context, streamUrl, fileIdx)
        } else {
            VideoDownloader.downloadDirectVideo(context, streamUrl, title)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (!effectivePlayUrl.isNullOrBlank()) {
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
                update = {
                    it.player = exoPlayer
                    it.resizeMode = resize
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        Box(
            Modifier
                .fillMaxSize()
                .clickable(remember { MutableInteractionSource() }, null) { controls = !controls }
        )

        if (!isMagnet && isBuffering && playerErrorMessage == null) {
            Loader(Modifier.align(Alignment.Center))
        }

        if (playerErrorMessage != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OttColors.BackgroundSecondary.copy(alpha = 0.94f))
                    .border(1.dp, OttColors.Divider, RoundedCornerShape(18.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = playerErrorMessage.orEmpty(),
                    color = OttColors.Error,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            playerErrorMessage = null
                            isBuffering = true
                            exoPlayer.prepare()
                            exoPlayer.playWhenReady = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OttColors.AccentPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Retry", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = openInExternalPlayer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OttColors.BorderSubtle),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) {
                        Text("Open External")
                    }
                }
            }
        }

        if (isMagnet && (torrentState.isPreparing || torrentState.errorMessage != null)) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OttColors.BackgroundSecondary.copy(alpha = 0.92f))
                    .border(1.dp, OttColors.Divider, RoundedCornerShape(18.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (torrentState.errorMessage != null) {
                    Text(
                        text = torrentState.errorMessage.orEmpty(),
                        color = OttColors.Error,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onBack,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OttColors.AccentPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Go Back")
                    }
                } else {
                    Loader()
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = torrentState.statusText.ifBlank { "Starting built-in torrent engine..." },
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Smooth animated overlay controls
        AnimatedVisibility(
            visible = controls && !locked,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(240)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(Modifier.fillMaxSize()) {
                // Top gradient bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xE6090A0F), Color(0x66090A0F), Color.Transparent)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0x8812141C))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isMagnet && !torrentState.isPreparing && torrentState.statusText.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            MediaBadge(
                                text = torrentState.statusText,
                                containerColor = OttColors.AccentContainer,
                                contentColor = OttColors.AccentSecondary
                            )
                        }
                    }
                }

                // Center transport controls (hidden while buffering or error is shown)
                if (!isBuffering && playerErrorMessage == null && !(isMagnet && torrentState.isPreparing)) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0x88090A0F))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "Rewind 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                exoPlayer.playWhenReady = !playing
                                playing = !playing
                            },
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(OttColors.AccentPrimary.copy(alpha = 0.92f))
                        ) {
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Play or pause",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                val target = (exoPlayer.currentPosition + 10_000L)
                                    .let { if (duration > 0) it.coerceAtMost(duration) else it }
                                exoPlayer.seekTo(target)
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(0x88090A0F))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "Forward 10 seconds",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // Bottom seekbar and action bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xB3090A0F), Color(0xF2090A0F))
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    val accent = OttColors.AccentPrimary
                    val glow = OttColors.AccentSecondary
                    val frac = seekTo ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    fun commit() {
                        seekTo?.let { exoPlayer.seekTo((it * duration).toLong()) }
                        seekTo = null
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .pointerInput(exoPlayer, duration) {
                                detectTapGestures {
                                    seekTo = (it.x / size.width).coerceIn(0f, 1f)
                                    commit()
                                }
                            }
                            .pointerInput(exoPlayer, duration) {
                                detectHorizontalDragGestures(
                                    onDragEnd = { commit() },
                                    onDragCancel = { seekTo = null }
                                ) { c, _ ->
                                    seekTo = (c.position.x / size.width).coerceIn(0f, 1f)
                                }
                            }
                    ) {
                        val y = size.height / 2
                        val trackWidth = size.width * frac
                        drawLine(
                            color = Color.White.copy(alpha = 0.26f),
                            start = Offset(0f, y),
                            end = Offset(size.width, y),
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = accent,
                            start = Offset(0f, y),
                            end = Offset(trackWidth, y),
                            strokeWidth = 3.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(glow.copy(alpha = 0.32f), 11.dp.toPx(), Offset(trackWidth, y))
                        drawCircle(Color.White, 6.5.dp.toPx(), Offset(trackWidth, y))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerIcon(
                            icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            label = "Play or pause"
                        ) {
                            exoPlayer.playWhenReady = !playing
                            playing = !playing
                        }
                        Text(
                            text = "${clock(position)} / ${clock(duration)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        PlayerIcon(Icons.Rounded.Dns, "Server") { panel = "Server" }
                        PlayerIcon(Icons.Rounded.Audiotrack, "Audio") { panel = "Audio" }
                        PlayerIcon(Icons.Rounded.ClosedCaption, "Subtitles") { panel = "Subtitles" }
                        PlayerIcon(Icons.Rounded.HighQuality, "Quality") { panel = "Quality" }
                        PlayerIcon(Icons.Rounded.Speed, "Speed") { panel = "Speed" }
                        PlayerIcon(Icons.Rounded.AspectRatio, "Zoom") {
                            resize = if (resize == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        }
                        PlayerIcon(Icons.Rounded.Lock, "Lock") {
                            locked = true
                            controls = false
                        }
                    }
                }
            }
        }

        if (locked) {
            IconButton(
                onClick = {
                    locked = false
                    controls = true
                },
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(18.dp)
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(OttColors.BackgroundSecondary.copy(alpha = 0.85f))
                    .border(1.dp, OttColors.AccentPrimary.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(Icons.Rounded.LockOpen, "Unlock", tint = Color.White)
            }
        }

        if (audioUnsupportedWarning) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 82.dp, start = 16.dp, end = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OttColors.BackgroundSecondary.copy(alpha = 0.94f))
                    .border(1.dp, OttColors.Divider, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Audio codec not supported by this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Button(
                    onClick = openInExternalPlayer,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OttColors.AccentPrimary,
                        contentColor = Color.White
                    )
                ) {
                    Text("Open External")
                }
            }
        }

        panel?.let { open ->
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(remember { MutableInteractionSource() }, null) { panel = null }
            )
            LazyColumn(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 78.dp)
                    .width(310.dp)
                    .heightIn(max = 290.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(OttColors.BackgroundSecondary.copy(alpha = 0.95f))
                    .border(1.dp, OttColors.Divider, RoundedCornerShape(18.dp))
                    .padding(16.dp)
            ) {
                item {
                    Text(
                        text = open,
                        color = OttColors.TextPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(color = OttColors.Divider, thickness = 0.75.dp)
                    Spacer(Modifier.height(4.dp))
                }
                when (open) {
                    "Server" -> {
                        items(detail.streams.mapNotNull { src -> resolveStream(src, serverUrl, title)?.let { src to it } }) { (src, req) ->
                            PanelRow("${src.addonName} • ${src.stream.displayName}", req.streamUrl == streamUrl) {
                                resumeAt = exoPlayer.currentPosition
                                viewModel.setPlaybackRequest(req.streamUrl, req.title, req.fileIdx, req.headers)
                                panel = null
                            }
                        }
                        item {
                            TextButton(
                                onClick = { viewModel.reloadStreams(detail.meta?.type ?: "movie") },
                                enabled = !detail.isLoadingStreams
                            ) {
                                Text(
                                    text = if (detail.isLoadingStreams) "Loading links…" else "Reload links",
                                    color = OttColors.AccentSecondary
                                )
                            }
                        }
                    }

                    "Subtitles" -> {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (subsOn) "Subtitles On" else "Subtitles Off",
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = subsOn,
                                    onCheckedChange = {
                                        subsOn = it
                                        trackSelector.setParameters(
                                            trackSelector.buildUponParameters().setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !it)
                                        )
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = OttColors.AccentPrimary
                                    )
                                )
                            }
                        }
                        items(exoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }) { g ->
                            val f = g.getTrackFormat(0)
                            PanelRow(f.label ?: f.language ?: "Built-in subtitle", g.isSelected) {
                                subsOn = true
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .setOverrideForType(TrackSelectionOverride(g.mediaTrackGroup, 0))
                                )
                                panel = null
                            }
                        }
                        items(onlineSubs) { (name, url) ->
                            PanelRow(name, url == externalSub) {
                                subsOn = true
                                resumeAt = exoPlayer.currentPosition
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters()
                                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                        .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                                )
                                externalSub = url
                                panel = null
                            }
                        }
                    }

                    "Quality" -> {
                        val video = exoPlayer.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
                        item {
                            PanelRow("Auto", false) {
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                                )
                                panel = null
                            }
                        }
                        items(video.flatMap { g -> (0 until g.length).filter { g.isTrackSupported(it) }.map { g to it } }) { (g, i) ->
                            PanelRow("${g.getTrackFormat(i).height}p (this link)", g.isTrackSelected(i)) {
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters().setOverrideForType(
                                        TrackSelectionOverride(g.mediaTrackGroup, i)
                                    )
                                )
                                panel = null
                            }
                        }
                        items(
                            detail.streams
                                .mapNotNull { src -> resolveStream(src, serverUrl, title)?.let { src to it } }
                                .sortedBy { qualityOf(it.first) }
                        ) { (src, req) ->
                            PanelRow("${qualityOf(src)} • ${src.addonName}", req.streamUrl == streamUrl) {
                                resumeAt = exoPlayer.currentPosition
                                viewModel.setPlaybackRequest(req.streamUrl, req.title, req.fileIdx, req.headers)
                                panel = null
                            }
                        }
                    }

                    "Speed" -> items(listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)) { v ->
                        PanelRow("${v}x", v == speed) {
                            speed = v
                            exoPlayer.setPlaybackSpeed(v)
                            panel = null
                        }
                    }

                    else -> items(audioTracks) { option ->
                        PanelRow(option.label, option.isSelected) {
                            if (option.isSupported) {
                                trackSelector.setParameters(
                                    trackSelector.buildUponParameters().setOverrideForType(
                                        TrackSelectionOverride(option.group.mediaTrackGroup, option.trackIndex)
                                    )
                                )
                                panel = null
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun PanelRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) OttColors.AccentContainer.copy(alpha = 0.7f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) OttColors.AccentSecondary else Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = OttColors.AccentSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun clock(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

/** OpenSubtitles (Stremio addon): label to .srt url, Hindi and English first. */
private suspend fun onlineSubtitles(type: String, id: String): List<Pair<String, String>> =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val request = okhttp3.Request.Builder().url("https://opensubtitles-v3.strem.io/subtitles/$type/$id.json").build()
            val array = NetworkModule.okHttpClient.newCall(request).execute().use { org.json.JSONObject(it.body!!.string()).getJSONArray("subtitles") }
            val names = mapOf("hin" to "Hindi", "eng" to "English")
            (0 until array.length()).map { array.getJSONObject(it) }
                .filter { it.optString("lang") in names }
                .sortedByDescending { it.optString("lang") == "hin" }
                .groupBy { it.optString("lang") }
                .flatMap { (lang, list) -> list.take(4).mapIndexed { i, o -> "${names[lang]} ${i + 1} (online)" to o.getString("url") } }
        }.getOrDefault(emptyList())
    }
