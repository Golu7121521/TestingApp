package com.cinestream.app

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.StandardMessageCodec
import io.flutter.plugin.platform.PlatformView
import io.flutter.plugin.platform.PlatformViewFactory
import java.io.File

class ExoPlayerViewFactory(
    private val messenger: BinaryMessenger
) : PlatformViewFactory(StandardMessageCodec.INSTANCE) {

    override fun create(context: Context, viewId: Int, args: Any?): PlatformView {
        return ExoPlayerPlatformView(context, messenger)
    }
}

@OptIn(UnstableApi::class)
class ExoPlayerPlatformView(
    private val context: Context,
    messenger: BinaryMessenger
) : PlatformView, MethodChannel.MethodCallHandler, EventChannel.StreamHandler {

    private val rootView: View = LayoutInflater.from(context).inflate(R.layout.exo_player_texture_view, null)
    private val playerView: PlayerView = rootView.findViewById(R.id.exo_player_view)
    private val methodChannel = MethodChannel(messenger, "com.cinestream.app/player")
    private val eventChannel = EventChannel(messenger, "com.cinestream.app/player_events")
    private val mainHandler = Handler(Looper.getMainLooper())

    private var eventSink: EventChannel.EventSink? = null
    private var exoPlayer: ExoPlayer? = null
    private var currentTrackGroups: List<Tracks.Group> = emptyList()
    private var currentSpeed: Float = 1.0f
    private var disposed = false

    private val progressRunnable = object : Runnable {
        override fun run() {
            if (disposed) return
            emitPlayerState()
            mainHandler.postDelayed(this, 400L)
        }
    }

    init {
        methodChannel.setMethodCallHandler(this)
        eventChannel.setStreamHandler(this)
        mainHandler.postDelayed(progressRunnable, 400L)
    }

    override fun getView(): View = rootView

    override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
        eventSink = events
        emitPlayerState()
    }

    override fun onCancel(arguments: Any?) {
        eventSink = null
    }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "load" -> {
                val url = call.argument<String>("url").orEmpty()
                val headers = call.argument<Map<String, String>>("headers").orEmpty()
                val isOffline = call.argument<Boolean>("isOffline") ?: false
                val startPositionMs = (call.argument<Number>("startPositionMs")?.toLong() ?: 0L).coerceAtLeast(0L)
                val subtitles = call.argument<List<Map<String, Any?>>>("subtitles").orEmpty()
                val aspectRatio = call.argument<String>("aspectRatio") ?: "FIT"
                val speed = (call.argument<Number>("speed")?.toFloat() ?: 1.0f).coerceIn(0.25f, 3.0f)
                loadStream(url, headers, isOffline, startPositionMs, subtitles, aspectRatio, speed)
                result.success(null)
            }
            "play" -> {
                exoPlayer?.play()
                emitPlayerState()
                result.success(null)
            }
            "pause" -> {
                exoPlayer?.pause()
                emitPlayerState()
                result.success(null)
            }
            "seekTo" -> {
                val pos = call.argument<Number>("positionMs")?.toLong() ?: 0L
                exoPlayer?.seekTo(pos.coerceAtLeast(0L))
                emitPlayerState()
                result.success(null)
            }
            "setSpeed" -> {
                val speed = (call.argument<Number>("speed")?.toFloat() ?: 1.0f).coerceIn(0.25f, 3.0f)
                currentSpeed = speed
                exoPlayer?.playbackParameters = PlaybackParameters(speed)
                emitPlayerState()
                result.success(null)
            }
            "setAspectRatio" -> {
                val mode = call.argument<String>("mode") ?: "FIT"
                applyAspectRatio(mode)
                result.success(null)
            }
            "selectAudioTrack" -> {
                val gIdx = call.argument<Int>("groupIndex") ?: -1
                val tIdx = call.argument<Int>("trackIndex") ?: 0
                selectTrack(C.TRACK_TYPE_AUDIO, gIdx, tIdx)
                result.success(null)
            }
            "selectSubtitleTrack" -> {
                val gIdx = call.argument<Int>("groupIndex") ?: -1
                val tIdx = call.argument<Int>("trackIndex") ?: 0
                selectTrack(C.TRACK_TYPE_TEXT, gIdx, tIdx)
                result.success(null)
            }
            "disableSubtitles" -> {
                val p = exoPlayer
                if (p != null) {
                    p.trackSelectionParameters = p.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        .build()
                }
                emitPlayerState()
                result.success(null)
            }
            else -> result.notImplemented()
        }
    }

    private fun loadStream(
        url: String,
        headers: Map<String, String>,
        isOffline: Boolean,
        startPositionMs: Long,
        subtitles: List<Map<String, Any?>>,
        aspectRatio: String,
        speed: Float
    ) {
        if (url.isBlank()) return
        releasePlayer()
        currentSpeed = speed
        applyAspectRatio(aspectRatio)

        val vault = CineStreamEngines.get(context).downloadVaultManager
        val dataSourceFactory = if (isOffline) {
            vault.createOfflineDataSourceFactory()
        } else {
            val reqHeaders = HashMap(headers)
            val ua = reqHeaders.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value
                ?: HttpClientProvider.CHROME_USER_AGENT
            OkHttpDataSource.Factory(HttpClientProvider.okHttpClient)
                .setUserAgent(ua)
                .setDefaultRequestProperties(reqHeaders)
        }

        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()

        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                emitPlayerState()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                emitPlayerState()
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTrackGroups = tracks.groups
                emitPlayerState()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                emitPlayerState()
            }

            override fun onPlayerError(error: PlaybackException) {
                emitPlayerState(errorMsg = error.localizedMessage ?: "Playback error (${error.errorCodeName})")
            }
        })

        val subConfigs = subtitles.mapNotNull { sub ->
            val subUrl = sub["url"]?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val isLocal = sub["isLocal"] == true
            val uri = if (isLocal) Uri.fromFile(File(subUrl)) else Uri.parse(subUrl)
            val lower = subUrl.lowercase()
            val mime = when {
                lower.contains(".srt") -> MimeTypes.APPLICATION_SUBRIP
                lower.contains(".ass") || lower.contains(".ssa") -> MimeTypes.TEXT_SSA
                else -> MimeTypes.TEXT_VTT
            }
            MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mime)
                .setLanguage(sub["lang"]?.toString() ?: "en")
                .setLabel(sub["label"]?.toString()?.ifBlank { null } ?: sub["lang"]?.toString() ?: "Subtitle")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.parse(url))
            .setSubtitleConfigurations(subConfigs)

        val lowerUrl = url.lowercase()
        when {
            lowerUrl.contains(".m3u8") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            lowerUrl.contains(".mpd") -> mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_MPD)
        }

        exoPlayer = player
        playerView.player = player
        player.setMediaItem(mediaItemBuilder.build(), startPositionMs)
        player.playbackParameters = PlaybackParameters(speed)
        player.prepare()
        player.playWhenReady = true
        emitPlayerState()
    }

    private fun applyAspectRatio(mode: String) {
        playerView.resizeMode = when (mode.uppercase()) {
            "FILL" -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            "ZOOM" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            "RATIO_16_9" -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    private fun selectTrack(trackType: Int, groupIndex: Int, trackIndex: Int) {
        val player = exoPlayer ?: return
        val group = currentTrackGroups.getOrNull(groupIndex) ?: return
        val override = TrackSelectionOverride(group.mediaTrackGroup, listOf(trackIndex))
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(override)
            .build()
        emitPlayerState()
    }

    private fun extractTracks(trackType: Int): List<Map<String, Any?>> {
        val list = mutableListOf<Map<String, Any?>>()
        currentTrackGroups.forEachIndexed { gIdx, group ->
            if (group.type == trackType) {
                for (tIdx in 0 until group.length) {
                    val format = group.getTrackFormat(tIdx)
                    val labelParts = listOfNotNull(
                        format.label?.takeIf { it.isNotBlank() },
                        format.language?.takeIf { it.isNotBlank() }?.uppercase(),
                        if (trackType == C.TRACK_TYPE_AUDIO && format.channelCount > 0) "${format.channelCount}ch" else null
                    ).distinct()
                    list.add(
                        mapOf(
                            "groupIndex" to gIdx,
                            "trackIndex" to tIdx,
                            "label" to if (labelParts.isNotEmpty()) labelParts.joinToString(" • ") else "Track ${list.size + 1}",
                            "language" to (format.language ?: ""),
                            "selected" to group.isTrackSelected(tIdx)
                        )
                    )
                }
            }
        }
        return list
    }

    private fun emitPlayerState(errorMsg: String? = null) {
        val sink = eventSink ?: return
        val p = exoPlayer
        val stateName = when (p?.playbackState) {
            Player.STATE_IDLE -> "idle"
            Player.STATE_BUFFERING -> "buffering"
            Player.STATE_READY -> "ready"
            Player.STATE_ENDED -> "ended"
            else -> "idle"
        }
        val audioTracks = extractTracks(C.TRACK_TYPE_AUDIO)
        val subtitleTracks = extractTracks(C.TRACK_TYPE_TEXT)
        val subtitlesDisabled = p?.trackSelectionParameters?.disabledTrackTypes?.contains(C.TRACK_TYPE_TEXT) == true

        sink.success(
            mapOf(
                "positionMs" to (p?.currentPosition?.coerceAtLeast(0L) ?: 0L),
                "durationMs" to (p?.duration?.takeIf { it > 0L } ?: 0L),
                "bufferedPositionMs" to (p?.bufferedPosition?.coerceAtLeast(0L) ?: 0L),
                "isPlaying" to (p?.isPlaying ?: false),
                "isBuffering" to (p?.playbackState == Player.STATE_BUFFERING),
                "playbackState" to stateName,
                "speed" to currentSpeed.toDouble(),
                "error" to errorMsg,
                "audioTracks" to audioTracks,
                "subtitleTracks" to subtitleTracks,
                "subtitlesDisabled" to subtitlesDisabled
            )
        )
    }

    private fun releasePlayer() {
        playerView.player = null
        exoPlayer?.release()
        exoPlayer = null
        currentTrackGroups = emptyList()
    }

    override fun dispose() {
        disposed = true
        mainHandler.removeCallbacks(progressRunnable)
        releasePlayer()
        methodChannel.setMethodCallHandler(null)
        eventChannel.setStreamHandler(null)
    }
}
