package com.cinestream.app

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class MainActivity : FlutterActivity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var systemChannel: MethodChannel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        val engines = CineStreamEngines.get(applicationContext)
        val messenger = flutterEngine.dartExecutor.binaryMessenger

        // Register Media3 ExoPlayer PlatformView
        flutterEngine.platformViewsController.registry.registerViewFactory(
            "com.cinestream.app/exo_player",
            ExoPlayerViewFactory(messenger)
        )

        // QuickJS Plugin Runtime Channel
        MethodChannel(messenger, "com.cinestream.app/quickjs").setMethodCallHandler { call, result ->
            when (call.method) {
                "executeProvider" -> {
                    val scriptUrl = call.argument<String>("scriptUrl").orEmpty()
                    val tmdbId = call.argument<String>("tmdbId").orEmpty()
                    val mediaType = call.argument<String>("mediaType") ?: "movie"
                    val season = call.argument<Int>("season")
                    val episode = call.argument<Int>("episode")
                    val extraArgsJson = call.argument<String>("extraArgsJson")
                    scope.launch {
                        val json = engines.quickJsRuntime.executeProvider(
                            scriptUrl = scriptUrl,
                            tmdbId = tmdbId,
                            mediaType = mediaType,
                            season = season,
                            episode = episode,
                            extraArgsJson = extraArgsJson
                        )
                        result.success(json)
                    }
                }
                "getScriptCacheSizeBytes" -> {
                    result.success(engines.quickJsRuntime.getScriptCacheSizeBytes())
                }
                "clearScriptCache" -> {
                    engines.quickJsRuntime.clearScriptCache()
                    result.success(null)
                }
                else -> result.notImplemented()
            }
        }

        // Torrent Engine Channel + EventChannel
        MethodChannel(messenger, "com.cinestream.app/torrent").setMethodCallHandler { call, result ->
            when (call.method) {
                "startMagnet" -> {
                    val magnetUri = call.argument<String>("magnetUri").orEmpty()
                    val fileIdx = call.argument<Int>("preferredFileIdx")
                    engines.torrentEngine.startMagnet(magnetUri, fileIdx)
                    result.success(null)
                }
                "stop" -> {
                    engines.torrentEngine.stop()
                    result.success(null)
                }
                else -> result.notImplemented()
            }
        }

        EventChannel(messenger, "com.cinestream.app/torrent_events").setStreamHandler(
            object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    engines.torrentEngine.onStateChanged = { state ->
                        events?.success(state)
                    }
                }

                override fun onCancel(arguments: Any?) {
                    engines.torrentEngine.onStateChanged = null
                }
            }
        )

        // Download Vault Channel + EventChannel
        MethodChannel(messenger, "com.cinestream.app/downloads").setMethodCallHandler { call, result ->
            when (call.method) {
                "enqueueDownload" -> {
                    val downloadId = call.argument<String>("downloadId").orEmpty()
                    val streamUrl = call.argument<String>("streamUrl").orEmpty()
                    val headers = call.argument<Map<String, String>>("headers").orEmpty()
                    val subtitles = call.argument<List<Map<String, String>>>("subtitles").orEmpty()
                    val ok = engines.downloadVaultManager.enqueueDownload(downloadId, streamUrl, headers, subtitles)
                    result.success(ok)
                }
                "pause" -> {
                    engines.downloadVaultManager.pause(call.argument<String>("downloadId").orEmpty())
                    result.success(null)
                }
                "resume" -> {
                    engines.downloadVaultManager.resume(call.argument<String>("downloadId").orEmpty())
                    result.success(null)
                }
                "retry" -> {
                    val id = call.argument<String>("downloadId").orEmpty()
                    val url = call.argument<String>("streamUrl").orEmpty()
                    val headers = call.argument<Map<String, String>>("headers").orEmpty()
                    engines.downloadVaultManager.retry(id, url, headers)
                    result.success(null)
                }
                "pauseAll" -> {
                    engines.downloadVaultManager.pauseAll()
                    result.success(null)
                }
                "resumeAll" -> {
                    engines.downloadVaultManager.resumeAll()
                    result.success(null)
                }
                "delete" -> {
                    engines.downloadVaultManager.delete(call.argument<String>("downloadId").orEmpty())
                    result.success(null)
                }
                "deleteAll" -> {
                    engines.downloadVaultManager.deleteAll()
                    result.success(null)
                }
                "getVaultSizeBytes" -> {
                    result.success(engines.downloadVaultManager.getVaultSizeBytes())
                }
                "syncAll" -> {
                    result.success(engines.downloadVaultManager.getSnapshotStates())
                }
                else -> result.notImplemented()
            }
        }

        EventChannel(messenger, "com.cinestream.app/download_events").setStreamHandler(
            object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    engines.downloadVaultManager.onDownloadEvent = { payload ->
                        events?.success(payload)
                    }
                }

                override fun onCancel(arguments: Any?) {
                    engines.downloadVaultManager.onDownloadEvent = null
                }
            }
        )

        // System Control Channel (Orientation, Immersive Fullscreen, Brightness, Volume, PiP, Share, URL)
        systemChannel = MethodChannel(messenger, "com.cinestream.app/system").apply {
            setMethodCallHandler { call, result ->
                when (call.method) {
                    "setOrientation" -> {
                        val mode = call.argument<String>("mode") ?: "auto"
                        requestedOrientation = when (mode) {
                            "landscape" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            "portrait" -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                        result.success(null)
                    }
                    "setFullscreen" -> {
                        val enabled = call.argument<Boolean>("enabled") ?: false
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        if (enabled) {
                            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.systemBars())
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                            controller.show(WindowInsetsCompat.Type.systemBars())
                        }
                        result.success(null)
                    }
                    "enterPip" -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
                        ) {
                            val params = PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build()
                            enterPictureInPictureMode(params)
                            result.success(true)
                        } else {
                            result.success(false)
                        }
                    }
                    "getBrightness" -> {
                        val b = window.attributes.screenBrightness
                        result.success((if (b > 0f) b else 0.5f).toDouble())
                    }
                    "setBrightness" -> {
                        val value = (call.argument<Number>("value")?.toFloat() ?: 0.5f).coerceIn(0.05f, 1.0f)
                        val lp = window.attributes
                        lp.screenBrightness = value
                        window.attributes = lp
                        result.success(null)
                    }
                    "getVolume" -> {
                        val am = getSystemService(AUDIO_SERVICE) as AudioManager
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                        result.success(cur.toDouble() / max.toDouble())
                    }
                    "setVolume" -> {
                        val value = (call.argument<Number>("value")?.toDouble() ?: 0.5).coerceIn(0.0, 1.0)
                        val am = getSystemService(AUDIO_SERVICE) as AudioManager
                        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val target = (value * max).toInt().coerceIn(0, max)
                        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                        result.success(null)
                    }
                    "shareText" -> {
                        val text = call.argument<String>("text").orEmpty()
                        val subject = call.argument<String>("subject").orEmpty()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                            if (subject.isNotBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
                        }
                        startActivity(Intent.createChooser(intent, subject.ifBlank { "Share" }))
                        result.success(null)
                    }
                    "openUrl" -> {
                        val url = call.argument<String>("url").orEmpty()
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            startActivity(intent)
                            result.success(true)
                        }.onFailure {
                            result.success(false)
                        }
                    }
                    "getAppInfo" -> {
                        val pInfo = runCatching {
                            packageManager.getPackageInfo(packageName, 0)
                        }.getOrNull()
                        val vCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            pInfo?.longVersionCode ?: 1L
                        } else {
                            @Suppress("DEPRECATION")
                            pInfo?.versionCode?.toLong() ?: 1L
                        }
                        result.success(
                            mapOf(
                                "versionName" to (pInfo?.versionName ?: "1.0.0"),
                                "versionCode" to vCode,
                                "abi" to (Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a")
                            )
                        )
                    }
                    else -> result.notImplemented()
                }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        systemChannel?.invokeMethod("onPipChanged", isInPictureInPictureMode)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
