package com.streambox.app.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.streambox.app.R
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.Progress
import com.streambox.app.data.Subtitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun Subtitle.toConfiguration(): MediaItem.SubtitleConfiguration {
    val path = url.substringBefore('?').lowercase()
    val mime = when {
        path.endsWith(".vtt") -> MimeTypes.TEXT_VTT
        path.endsWith(".ass") || path.endsWith(".ssa") -> MimeTypes.TEXT_SSA
        path.endsWith(".ttml") || path.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
        else -> MimeTypes.APPLICATION_SUBRIP
    }
    return MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
        .setMimeType(mime)
        .setLanguage(lang.ifBlank { null })
        .setLabel(lang.ifBlank { "Subtitles" })
        .setSelectionFlags(0)
        .build()
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(app: StreamBoxApp, request: Progress, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var error by remember { mutableStateOf<String?>(null) }

    val player = remember(request) {
        ExoPlayer.Builder(context)
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(10_000)
            .build()
            .apply {
                setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, true)
                setHandleAudioBecomingNoisy(true)
                val item = MediaItem.Builder()
                    .setUri(request.url)
                    .setSubtitleConfigurations(request.subtitles.map { it.toConfiguration() })
                    .build()
                setMediaItem(item, if (request.positionMs > 0) request.positionMs else C.TIME_UNSET)
                prepare()
                playWhenReady = true
            }
    }

    fun save() {
        // Do not overwrite a saved position when playback never started.
        if (player.playbackState == Player.STATE_IDLE) return
        val duration = player.duration.takeIf { it != C.TIME_UNSET && !player.isCurrentMediaItemLive } ?: return
        val snapshot = request.copy(positionMs = player.currentPosition, durationMs = duration)
        app.scope.launch { app.store.saveProgress(snapshot) }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(playbackError: PlaybackException) {
                error = "This video could not be played. The link may be unavailable or the format unsupported.\n" +
                    playbackError.errorCodeName
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                save()
                player.pause()
            }
        }
        player.addListener(listener)
        lifecycle.addObserver(observer)
        onDispose {
            save()
            lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            delay(5_000)
            if (player.isPlaying) save()
        }
    }

    // Landscape, immersive and screen-on only while the player is visible.
    DisposableEffect(Unit) {
        val activity = context as? Activity
        val window = activity?.window
        val insets = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        insets?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets?.hide(WindowInsetsCompat.Type.systemBars())
        window?.decorView?.keepScreenOn = true
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            insets?.show(WindowInsetsCompat.Type.systemBars())
            window?.decorView?.keepScreenOn = false
        }
    }

    BackHandler(onBack = onBack)

    var controlsVisible by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { viewContext ->
                (LayoutInflater.from(viewContext).inflate(R.layout.player_view, null) as PlayerView).apply {
                    setShowSubtitleButton(true)
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { controlsVisible = it == android.view.View.VISIBLE }
                    )
                }
            },
            update = { it.player = player },
            onRelease = { it.player = null }
        )
        if (controlsVisible || error != null) {
            IconButton(onClick = onBack, modifier = Modifier.safeDrawingPadding().align(Alignment.TopStart)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
        }
        error?.let { message ->
            Column(
                Modifier.align(Alignment.Center).background(Color(0xDD000000)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(message, color = Color.White, textAlign = TextAlign.Center)
                Button(onClick = { error = null; player.prepare(); player.play() }) { Text("Retry") }
                Button(onClick = onBack) { Text("Choose another source") }
            }
        }
    }
}
