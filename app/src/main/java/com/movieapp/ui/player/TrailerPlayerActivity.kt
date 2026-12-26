package com.movieapp.ui.player

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.movieapp.ui.theme.CinemaRed
import com.movieapp.ui.theme.CineStreamTheme
import com.movieapp.ui.theme.TextGray
import com.movieapp.ui.theme.TextWhite
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

class TrailerPlayerActivity : ComponentActivity() {

    private var isFullscreen by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val videoKey = intent.getStringExtra(EXTRA_VIDEO_KEY).orEmpty()
        val videoTitle = intent.getStringExtra(EXTRA_VIDEO_TITLE).orEmpty().ifBlank { "Trailer" }

        setContent {
            CineStreamTheme {
                TrailerPlayerContent(
                    videoKey = videoKey,
                    videoTitle = videoTitle,
                    isFullscreen = isFullscreen,
                    onToggleFullscreen = { toggleFullscreen() },
                    onBack = { finish() }
                )
            }
        }
    }

    private fun toggleFullscreen() {
        isFullscreen = !isFullscreen
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (isFullscreen) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    companion object {
        private const val EXTRA_VIDEO_KEY = "extra_video_key"
        private const val EXTRA_VIDEO_TITLE = "extra_video_title"

        fun launch(context: Context, videoKey: String, videoTitle: String) {
            val intent = Intent(context, TrailerPlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_KEY, videoKey)
                putExtra(EXTRA_VIDEO_TITLE, videoTitle)
            }
            context.startActivity(intent)
        }
    }
}

@Composable
private fun TrailerPlayerContent(
    videoKey: String,
    videoTitle: String,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onBack: () -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLoading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var reloadCounter by remember { mutableIntStateOf(0) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .then(if (!isFullscreen) Modifier.safeDrawingPadding() else Modifier)
    ) {
        if (videoKey.isBlank()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No trailer available for this title.",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextWhite
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onBack,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(text = "Go Back", color = TextWhite)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                if (!isFullscreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = TextWhite
                                )
                            }
                            Text(
                                text = videoTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onToggleFullscreen) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = "Fullscreen",
                                tint = TextWhite
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (errorMessage != null) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Text(
                                text = "Unable to play this trailer",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextWhite
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = errorMessage ?: "Playback error",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextGray
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = {
                                    errorMessage = null
                                    isLoading = true
                                    reloadCounter++
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(text = "Retry", color = TextWhite)
                            }
                        }
                    } else {
                        key(reloadCounter) {
                            var playerViewRef by remember { mutableStateOf<YouTubePlayerView?>(null) }

                            DisposableEffect(lifecycleOwner) {
                                onDispose {
                                    playerViewRef?.let { view ->
                                        lifecycleOwner.lifecycle.removeObserver(view)
                                        view.release()
                                    }
                                }
                            }

                            AndroidView(
                                modifier = if (isFullscreen) {
                                    Modifier.fillMaxSize()
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                },
                                factory = { ctx ->
                                    YouTubePlayerView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        enableAutomaticInitialization = false
                                        lifecycleOwner.lifecycle.addObserver(this)

                                        val options = IFramePlayerOptions.Builder()
                                            .controls(1)
                                            .rel(0)
                                            .ivLoadPolicy(3)
                                            .ccLoadPolicy(0)
                                            .build()

                                        initialize(
                                            object : AbstractYouTubePlayerListener() {
                                                override fun onReady(youTubePlayer: YouTubePlayer) {
                                                    isLoading = false
                                                    youTubePlayer.loadVideo(videoKey, 0f)
                                                }

                                                override fun onError(
                                                    youTubePlayer: YouTubePlayer,
                                                    error: PlayerConstants.PlayerError
                                                ) {
                                                    isLoading = false
                                                    errorMessage = when (error) {
                                                        PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                                            "This video owner has restricted embedded playback."
                                                        PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
                                                            "This trailer is no longer available."
                                                        else -> "Please check your internet connection and try again."
                                                    }
                                                }
                                            },
                                            options
                                        )
                                        playerViewRef = this
                                    }
                                }
                            )
                        }

                        if (isLoading) {
                            CircularProgressIndicator(
                                color = CinemaRed,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    if (isFullscreen) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                        ) {
                            IconButton(onClick = onToggleFullscreen) {
                                Icon(
                                    imageVector = Icons.Rounded.FullscreenExit,
                                    contentDescription = "Exit Fullscreen",
                                    tint = TextWhite
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
