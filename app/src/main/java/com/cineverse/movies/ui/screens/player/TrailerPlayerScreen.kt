package com.cineverse.movies.ui.screens.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cineverse.movies.data.model.VideoItemDto
import com.cineverse.movies.data.repository.ResultState
import com.cineverse.movies.ui.components.EmptyStateView
import com.cineverse.movies.ui.components.ErrorStateView
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineBorder
import com.cineverse.movies.ui.theme.CineCard
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineSurface
import com.cineverse.movies.ui.theme.CineTextMuted
import com.cineverse.movies.ui.theme.CineTextPrimary
import com.cineverse.movies.ui.theme.CineTextSecondary
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView

@Composable
fun TrailerPlayerScreen(
    title: String,
    viewModel: TrailerPlayerViewModel,
    onBackClick: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedVideo by viewModel.selectedVideo.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isFullscreen by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var exitFullscreenCallback by remember { mutableStateOf<(() -> Unit)?>(null) }
    var activePlayer by remember { mutableStateOf<YouTubePlayer?>(null) }

    fun applyFullscreenMode(fullscreen: Boolean) {
        isFullscreen = fullscreen
        activity?.let { act ->
            val controller = WindowCompat.getInsetsController(act.window, act.window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (fullscreen) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, act.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler {
        if (isFullscreen) {
            exitFullscreenCallback?.invoke()
            applyFullscreenMode(false)
            customFullscreenView = null
        } else {
            onBackClick()
        }
    }

    LaunchedEffect(selectedVideo?.key, activePlayer) {
        val key = selectedVideo?.key ?: return@LaunchedEffect
        activePlayer?.loadVideo(key, 0f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBlack)
    ) {
        when (val current = state) {
            is ResultState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CineCrimson)
                }
            }

            is ResultState.Error -> {
                ErrorStateView(
                    message = current.message,
                    onRetry = { viewModel.loadTrailers() }
                )
            }

            is ResultState.Success -> {
                val videos = current.data
                val currentVideo = selectedVideo

                if (videos.isEmpty() || currentVideo == null) {
                    EmptyStateView(
                        icon = Icons.Rounded.VideocamOff,
                        title = "No Trailer Available",
                        subtitle = "No official YouTube trailer or teaser is currently listed on TMDB for this title.",
                        actionLabel = "Go Back",
                        onActionClick = onBackClick
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!isFullscreen) Modifier.statusBarsPadding().navigationBarsPadding() else Modifier)
                    ) {
                        if (!isFullscreen) {
                            // Top Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                IconButton(
                                    onClick = onBackClick,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(CineCard)
                                        .border(0.75.dp, CineBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back to details",
                                        tint = CineTextPrimary
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title.ifBlank { "Official Trailer" },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CineTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = currentVideo.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CineTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = { applyFullscreenMode(!isFullscreen) },
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(CineCard)
                                        .border(0.75.dp, CineBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Fullscreen,
                                        contentDescription = "Fullscreen landscape",
                                        tint = CineTextPrimary
                                    )
                                }
                            }
                        }

                        // Official YouTube IFrame Player
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (isFullscreen) Modifier.fillMaxSize()
                                    else Modifier.aspectRatio(16f / 9f)
                                )
                                .background(Color.Black)
                        ) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    YouTubePlayerView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        enableAutomaticInitialization = false
                                        lifecycleOwner.lifecycle.addObserver(this)

                                        addFullscreenListener(object : FullscreenListener {
                                            override fun onEnterFullscreen(
                                                fullscreenView: View,
                                                exitFullscreen: () -> Unit
                                            ) {
                                                customFullscreenView = fullscreenView
                                                exitFullscreenCallback = exitFullscreen
                                                applyFullscreenMode(true)
                                            }

                                            override fun onExitFullscreen() {
                                                customFullscreenView = null
                                                exitFullscreenCallback = null
                                                applyFullscreenMode(false)
                                            }
                                        })

                                        val options = IFramePlayerOptions.Builder()
                                            .controls(1)
                                            .fullscreen(1)
                                            .rel(0)
                                            .build()

                                        initialize(
                                            object : AbstractYouTubePlayerListener() {
                                                override fun onReady(youTubePlayer: YouTubePlayer) {
                                                    activePlayer = youTubePlayer
                                                    val initialKey = selectedVideo?.key ?: currentVideo.key
                                                    youTubePlayer.loadVideo(initialKey, 0f)
                                                }
                                            },
                                            options
                                        )
                                    }
                                },
                                onRelease = { view ->
                                    lifecycleOwner.lifecycle.removeObserver(view)
                                    view.release()
                                }
                            )

                            if (isFullscreen && customFullscreenView == null) {
                                IconButton(
                                    onClick = { applyFullscreenMode(false) },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(16.dp)
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xAA000000))
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FullscreenExit,
                                        contentDescription = "Exit fullscreen",
                                        tint = CineTextPrimary
                                    )
                                }
                            }
                        }

                        if (!isFullscreen) {
                            // Trailer Details & Playlist Switcher
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item(key = "now_playing_info") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CineSurface)
                                            .border(0.75.dp, CineBorder, RoundedCornerShape(14.dp))
                                            .padding(14.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = currentVideo.type.uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = CineTextPrimary,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(CineCrimson)
                                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                            )
                                            if (currentVideo.official) {
                                                Text(
                                                    text = "OFFICIAL",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = CineTextSecondary,
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(CineCard)
                                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = currentVideo.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CineTextPrimary
                                        )
                                    }
                                }

                                if (videos.size > 1) {
                                    item(key = "more_videos_title") {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = "More Trailers & Teasers (${videos.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = CineTextPrimary
                                        )
                                    }

                                    items(videos, key = { it.id }) { video ->
                                        val isSelected = video.id == currentVideo.id
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(if (isSelected) CineCrimson.copy(alpha = 0.16f) else CineSurface)
                                                .border(
                                                    0.75.dp,
                                                    if (isSelected) CineCrimson else CineBorder,
                                                    RoundedCornerShape(12.dp)
                                                )
                                                .clickable { viewModel.selectVideo(video) }
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayCircle,
                                                contentDescription = null,
                                                tint = if (isSelected) CineCrimson else CineTextSecondary,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = video.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = CineTextPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = buildString {
                                                        append(video.type)
                                                        if (video.official) append(" · Official")
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = CineTextMuted
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Fullscreen custom view container returned by YouTube IFrame Player
        customFullscreenView?.let { fsView ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { ctx ->
                    FrameLayout(ctx).apply {
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        addView(
                            fsView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }

        // Back button overlay when empty/error
        if (state !is ResultState.Success || (state as? ResultState.Success)?.data.isNullOrEmpty()) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(14.dp)
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CineCard)
                    .border(0.75.dp, CineBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = CineTextPrimary
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
