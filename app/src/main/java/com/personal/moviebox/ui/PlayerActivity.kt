package com.personal.moviebox.ui

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.nuvio.engine.NuvioEngine
import com.nuvio.engine.NuvioEngineConfig
import com.nuvio.engine.NuvioEngineException
import com.nuvio.engine.NuvioTorrentFile
import com.nuvio.engine.NuvioTorrentProfile
import com.nuvio.engine.NuvioUploadMode
import com.personal.moviebox.databinding.ActivityPlayerBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_STREAM_URL = "extra_stream_url"
        const val EXTRA_HEADERS = "extra_headers"
        const val EXTRA_MAGNET_URL = "extra_magnet_url"
        const val EXTRA_FILE_IDX = "extra_file_idx"
        private const val CHROME_UA =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }

    private lateinit var binding: ActivityPlayerBinding
    private var player: ExoPlayer? = null
    private var nuvioEngine: NuvioEngine? = null

    @OptIn(UnstableApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val title = intent.getStringExtra(EXTRA_TITLE) ?: "MovieBox Player"
        val streamUrl = intent.getStringExtra(EXTRA_STREAM_URL) ?: ""
        val magnetUrl = intent.getStringExtra(EXTRA_MAGNET_URL) ?: ""
        val fileIdx = intent.getIntExtra(EXTRA_FILE_IDX, -1)
        @Suppress("UNCHECKED_CAST")
        val headers = (intent.getSerializableExtra(EXTRA_HEADERS) as? HashMap<String, String>) ?: hashMapOf()

        binding.tvPlayerTitle.text = title
        binding.btnPlayerBack.setOnClickListener { finish() }

        if (magnetUrl.isNotBlank()) {
            startP2pTorrentPlayback(magnetUrl, fileIdx, headers)
        } else if (streamUrl.isNotBlank()) {
            startExoPlayer(streamUrl, headers, isLocalP2p = false)
        } else {
            showErrorDialog("Invalid Stream", "Stream URL is empty.")
        }
    }

    @OptIn(UnstableApi::class)
    private fun startP2pTorrentPlayback(magnetUrl: String, fileIdx: Int, headers: HashMap<String, String>) {
        binding.progressPlayer.visibility = View.VISIBLE
        Toast.makeText(this, "Connecting to P2P peers... please wait", Toast.LENGTH_LONG).show()

        lifecycleScope.launch {
            try {
                val localStreamUrl = withContext(Dispatchers.IO) {
                    val stateDir = File(filesDir, "nuvio_p2p_state").apply { mkdirs() }
                    val cacheDir = File(cacheDir, "nuvio_p2p_cache").apply { mkdirs() }
                    val config = NuvioEngineConfig(
                        dataDirectory = stateDir,
                        cacheDirectory = cacheDir,
                        diskCacheCapacityBytes = 2L * 1024L * 1024L * 1024L,
                        torrentProfile = NuvioTorrentProfile.Fast,
                        uploadMode = NuvioUploadMode.Disabled,
                        streamInactivityTimeoutMilliseconds = 0
                    )
                    val engine = NuvioEngine.create(config)
                    nuvioEngine = engine
                    val torrentId = engine.addMagnet(magnetUrl)
                    // addMagnet ke turant baad metadata ready nahi hota, pehle uska wait karo
                    val files = withTimeoutOrNull(90_000L) {
                        var list: List<NuvioTorrentFile> = emptyList()
                        while (list.isEmpty()) {
                            try {
                                list = engine.files(torrentId)
                            } catch (_: NuvioEngineException) {
                                // metadata abhi nahi aaya
                            }
                            if (list.isEmpty()) delay(500L)
                        }
                        list
                    } ?: throw IllegalStateException("Torrent metadata nahi mila (90s). Seeders kam hain ya network P2P block kar raha hai.")

                    val videoExt = listOf(".mkv", ".mp4", ".avi", ".webm", ".mov", ".m4v", ".ts")
                    val chosenIdx = files.firstOrNull { it.index == fileIdx }?.index
                        ?: files.filter { f -> videoExt.any { f.path.endsWith(it, ignoreCase = true) } }
                            .maxByOrNull { it.size }?.index
                        ?: files.maxByOrNull { it.size }?.index

                    val stream = withTimeoutOrNull(60_000L) {
                        engine.prepareStream(
                            torrentId = torrentId,
                            fileIndex = chosenIdx,
                            filenameHint = null
                        )
                    } ?: throw IllegalStateException("Stream prepare nahi hua (60s). Dusra source try karo.")
                    stream.url
                }

                if (isFinishing || isDestroyed) return@launch

                if (localStreamUrl.isNotBlank()) {
                    startExoPlayer(localStreamUrl, hashMapOf(), isLocalP2p = true)
                } else {
                    binding.progressPlayer.visibility = View.GONE
                    showErrorDialog("P2P Stream Error", "Engine returned an empty stream URL.")
                }
            } catch (t: Throwable) {
                if (isFinishing || isDestroyed) return@launch
                binding.progressPlayer.visibility = View.GONE
                val detail = "${t.javaClass.simpleName}: ${t.localizedMessage ?: "Unknown error"}"
                showErrorDialog("P2P Engine Error", detail)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun startExoPlayer(streamUrl: String, headers: HashMap<String, String>, isLocalP2p: Boolean) {
        try {
            val userAgent = headers["User-Agent"] ?: headers["user-agent"] ?: CHROME_UA
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(if (isLocalP2p) 60_000 else 30_000)
                .setReadTimeoutMs(if (isLocalP2p) 60_000 else 30_000)
                .setUserAgent(userAgent)
                .setDefaultRequestProperties(headers)

            val renderersFactory = DefaultRenderersFactory(this)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                .setEnableDecoderFallback(true)

            val trackSelector = DefaultTrackSelector(this).apply {
                setParameters(
                    buildUponParameters()
                        .setExceedVideoConstraintsIfNecessary(true)
                        .setExceedRendererCapabilitiesIfNecessary(true)
                        .setExceedAudioConstraintsIfNecessary(true)
                )
            }

            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()

            player = ExoPlayer.Builder(this, renderersFactory)
                .setTrackSelector(trackSelector)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .setAudioAttributes(audioAttributes, true)
                .build()
                .also { exo ->
                    binding.playerView.player = exo
                    exo.setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
                    exo.addListener(object : Player.Listener {
                        override fun onPlaybackStateChanged(playbackState: Int) {
                            binding.progressPlayer.visibility =
                                if (playbackState == Player.STATE_BUFFERING) View.VISIBLE else View.GONE
                        }

                        private var formatRetry = 0

                        override fun onPlayerError(error: PlaybackException) {
                            // URL mein .m3u8/.mpd na ho to HLS/DASH pehchana nahi jaata, isliye dobara try
                            if (error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && formatRetry < 2) {
                                val mime = if (formatRetry == 0) MimeTypes.APPLICATION_M3U8 else MimeTypes.APPLICATION_MPD
                                formatRetry++
                                exo.setMediaItem(MediaItem.Builder().setUri(streamUrl).setMimeType(mime).build())
                                exo.prepare()
                                return
                            }
                            val code = (error.cause as? HttpDataSource.InvalidResponseCodeException)?.responseCode
                            val msg = when {
                                code == 403 -> "Server ne access mana kar diya (403). Link expire ya block ho sakta hai. Dusra source chuno."
                                code != null && code >= 500 -> "Source ka server kharab hai ($code). Dusra source chuno."
                                formatRetry >= 2 -> "Is link se playable video nahi mil raha. Dusra source chuno."
                                error.errorCode in 4000..4999 -> "Phone ye video format decode nahi kar paa raha (${error.errorCodeName}). 1080p ya 720p H.264 source chuno."
                                else -> "${error.errorCodeName}: ${error.cause?.localizedMessage ?: error.localizedMessage}"
                            }
                            showErrorDialog("Playback Error", msg)
                        }
                    })
                    exo.prepare()
                    exo.playWhenReady = true
                }
        } catch (t: Throwable) {
            binding.progressPlayer.visibility = View.GONE
            showErrorDialog("Player Init Error", "${t.javaClass.simpleName}: ${t.localizedMessage ?: "Unknown error"}")
        }
    }

    private fun showErrorDialog(title: String, message: String) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton("OK") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    override fun onStop() {
        super.onStop()
        player?.pause()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
        player = null
        val engineToClose = nuvioEngine
        nuvioEngine = null
        if (engineToClose != null) {
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    engineToClose.shutdown()
                } catch (_: Throwable) {
                }
                try {
                    engineToClose.close()
                } catch (_: Throwable) {
                }
            }
        }
    }
}
