package com.personal.moviebox.ui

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
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.nuvio.engine.NuvioEngine
import com.nuvio.engine.NuvioEngineConfig
import com.nuvio.engine.NuvioTorrentProfile
import com.nuvio.engine.NuvioUploadMode
import com.personal.moviebox.databinding.ActivityPlayerBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
            Toast.makeText(this, "Invalid stream URL", Toast.LENGTH_SHORT).show()
            finish()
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
                    val stream = engine.prepareStream(
                        torrentId = torrentId,
                        fileIndex = if (fileIdx >= 0) fileIdx else null,
                        filenameHint = null
                    )
                    stream.url
                }
                if (localStreamUrl.isNotBlank()) {
                    startExoPlayer(localStreamUrl, headers, isLocalP2p = true)
                } else {
                    binding.progressPlayer.visibility = View.GONE
                    Toast.makeText(this@PlayerActivity, "Could not start P2P stream", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                binding.progressPlayer.visibility = View.GONE
                Toast.makeText(
                    this@PlayerActivity,
                    "P2P Engine error: ${e.localizedMessage ?: "Failed to connect to peers"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun startExoPlayer(streamUrl: String, headers: HashMap<String, String>, isLocalP2p: Boolean) {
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

                    override fun onPlayerError(error: PlaybackException) {
                        val causeMsg = error.cause?.localizedMessage ?: error.localizedMessage ?: "Source error"
                        Toast.makeText(
                            this@PlayerActivity,
                            "Playback error: $causeMsg",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                })
                exo.prepare()
                exo.playWhenReady = true
            }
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
                } catch (_: Exception) {
                }
                try {
                    engineToClose.close()
                } catch (_: Exception) {
                }
            }
        }
    }
}
