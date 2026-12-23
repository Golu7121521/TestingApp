package com.personal.moviebox

import android.os.Bundle
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.nuvio.engine.*
import kotlinx.coroutines.*
import java.io.File

@OptIn(UnstableApi::class)
class PlayerActivity : AppCompatActivity() {
    private var player: ExoPlayer? = null
    private var engine: NuvioEngine? = null
    private lateinit var view: PlayerView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        view = PlayerView(this).apply { setShowBuffering(PlayerView.SHOW_BUFFERING_ALWAYS) }
        setContentView(view)
        val magnet = intent.getStringExtra("magnet").orEmpty()
        @Suppress("UNCHECKED_CAST", "DEPRECATION")
        val headers = intent.getSerializableExtra("headers") as? HashMap<String, String> ?: hashMapOf()
        if (magnet.isEmpty()) play(intent.getStringExtra("url").orEmpty(), headers)
        else lifecycleScope.launch {
            try {
                play(torrentUrl(magnet, intent.getIntExtra("idx", -1)), emptyMap())
            } catch (e: TimeoutCancellationException) {
                fail("P2P timeout. Zyada seeders wala source chuno.")
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                fail("P2P error: ${t.message}")
            }
        }
    }

    private suspend fun torrentUrl(magnet: String, wanted: Int): String = withContext(Dispatchers.IO) {
        val e = NuvioEngine.create(
            NuvioEngineConfig(
                dataDirectory = File(filesDir, "p2p").apply { mkdirs() },
                cacheDirectory = File(cacheDir, "p2p").apply { mkdirs() },
                diskCacheCapacityBytes = 2L shl 30,
                torrentProfile = NuvioTorrentProfile.Fast,
                uploadMode = NuvioUploadMode.Disabled,
                streamInactivityTimeoutMilliseconds = 0
            )
        )
        engine = e
        val id = e.addMagnet(magnet)
        // Metadata aane tak wait
        val files = withTimeout(90_000) {
            var list = emptyList<NuvioTorrentFile>()
            while (list.isEmpty()) {
                try {
                    list = e.files(id)
                } catch (_: NuvioEngineException) {
                }
                if (list.isEmpty()) delay(500)
            }
            list
        }
        val file = files.firstOrNull { it.index == wanted } ?: files.maxByOrNull { it.size }!!
        withTimeout(60_000) { e.prepareStream(torrentId = id, fileIndex = file.index, filenameHint = null).url }
    }

    private fun play(url: String, headers: Map<String, String>) {
        val http = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(60_000)
            .setReadTimeoutMs(60_000)
            .setUserAgent(headers["User-Agent"] ?: "Mozilla/5.0 (Linux; Android 10)")
            .setDefaultRequestProperties(headers)
        val renderers = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
            .setEnableDecoderFallback(true)
        val p = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http)).build()
        player = p
        view.player = p
        p.addListener(object : Player.Listener {
            private var retry = 0
            override fun onPlayerError(error: PlaybackException) {
                if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && retry < 2) {
                    val mime = if (retry++ == 0) MimeTypes.APPLICATION_M3U8 else MimeTypes.APPLICATION_MPD
                    p.setMediaItem(MediaItem.Builder().setUri(url).setMimeType(mime).build())
                    p.prepare()
                    return
                }
                val code = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                fail(
                    when {
                        code != null -> "Source server error $code. Dusra source chuno."
                        error.errorCode in 4000..4999 -> "Phone ye format decode nahi kar sakta. 720p/1080p H.264 chuno."
                        else -> "Ye video nahi chala (${error.errorCodeName})"
                    }
                )
            }
        })
        p.setMediaItem(MediaItem.fromUri(url))
        p.prepare()
        p.play()
    }

    private fun fail(message: String) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this).setMessage(message).setCancelable(false)
            .setPositiveButton("OK") { _, _ -> finish() }.show()
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        engine?.let { e -> CoroutineScope(Dispatchers.IO).launch { runCatching { e.shutdown(); e.close() } } }
    }
}
