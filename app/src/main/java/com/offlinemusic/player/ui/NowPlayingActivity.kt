package com.offlinemusic.player.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.offlinemusic.player.R
import com.offlinemusic.player.data.AlbumArtLoader
import com.offlinemusic.player.data.FavoritesManager
import com.offlinemusic.player.data.MusicRepository
import com.offlinemusic.player.databinding.ActivityNowPlayingBinding
import com.offlinemusic.player.model.RepeatMode
import com.offlinemusic.player.service.MusicService
import com.offlinemusic.player.service.PlaybackUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class NowPlayingActivity : AppCompatActivity() {

    private lateinit var binding: ActivityNowPlayingBinding
    private lateinit var favoritesManager: FavoritesManager

    private var musicService: MusicService? = null
    private var isBound = false
    private var stateJob: Job? = null
    private var isUserSeeking = false
    private var lastLoadedSongId = -1L

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as MusicService.MusicBinder
            musicService = binder.getService()
            isBound = true
            observeState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            musicService = null
            stateJob?.cancel()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNowPlayingBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        favoritesManager = FavoritesManager(this)
        setupControls()

        val intent = Intent(this, MusicService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun setupControls() {
        binding.btnBack.setOnClickListener { finish() }

        binding.btnPlayPause.setOnClickListener {
            musicService?.togglePlayPause()
        }
        binding.btnNext.setOnClickListener {
            musicService?.playNext(fromUser = true)
        }
        binding.btnPrevious.setOnClickListener {
            musicService?.playPrevious()
        }
        binding.btnShuffle.setOnClickListener {
            musicService?.toggleShuffle()
        }
        binding.btnRepeat.setOnClickListener {
            musicService?.cycleRepeatMode()
        }

        binding.btnFavorite.setOnClickListener {
            val song = musicService?.uiState?.value?.currentSong ?: return@setOnClickListener
            val added = favoritesManager.toggleFavorite(song.id)
            updateFavoriteIcon(added)
            Toast.makeText(
                this,
                if (added) "Added to Favorites" else "Removed from Favorites",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnQueue.setOnClickListener { showQueueDialog() }
        binding.btnSpeed.setOnClickListener { showSpeedDialog() }
        binding.btnTimer.setOnClickListener { showSleepTimerDialog() }

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.tvCurrentTime.text = MusicRepository.formatDuration(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = false
                seekBar?.let { musicService?.seekTo(it.progress.toLong()) }
            }
        })
    }

    private fun observeState() {
        stateJob?.cancel()
        stateJob = lifecycleScope.launch {
            musicService?.uiState?.collectLatest { state ->
                renderState(state)
            }
        }
    }

    private fun renderState(state: PlaybackUiState) {
        val song = state.currentSong
        if (song == null) {
            finish()
            return
        }

        binding.tvNowTitle.text = song.title
        binding.tvNowArtist.text = "${song.artist} • ${song.album}"
        binding.tvQueuePosition.text = if (state.queue.isNotEmpty()) {
            "Track ${state.currentIndex + 1} of ${state.queue.size}"
        } else {
            "Now Playing"
        }

        binding.btnPlayPause.setImageResource(
            if (state.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        )

        val activeColor = ContextCompat.getColor(this, R.color.accent_primary)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_secondary)

        binding.btnShuffle.setColorFilter(if (state.isShuffleEnabled) activeColor else inactiveColor)

        when (state.repeatMode) {
            RepeatMode.OFF -> {
                binding.btnRepeat.setImageResource(R.drawable.ic_repeat)
                binding.btnRepeat.setColorFilter(inactiveColor)
            }
            RepeatMode.ALL -> {
                binding.btnRepeat.setImageResource(R.drawable.ic_repeat)
                binding.btnRepeat.setColorFilter(activeColor)
            }
            RepeatMode.ONE -> {
                binding.btnRepeat.setImageResource(R.drawable.ic_repeat_one)
                binding.btnRepeat.setColorFilter(activeColor)
            }
        }

        binding.tvSpeedLabel.text = if (state.playbackSpeed % 1.0f == 0f) {
            "${state.playbackSpeed.toInt()}x"
        } else {
            "${state.playbackSpeed}x"
        }
        binding.tvTimerLabel.text = if (state.sleepTimerEndMs > System.currentTimeMillis()) {
            val minsLeft = ((state.sleepTimerEndMs - System.currentTimeMillis()) / 60_000L) + 1
            "${minsLeft}m"
        } else {
            "Timer"
        }

        val duration = state.durationMs.coerceAtLeast(1L)
        binding.seekBar.max = duration.toInt()
        if (!isUserSeeking) {
            binding.seekBar.progress = state.positionMs.toInt().coerceIn(0, duration.toInt())
            binding.tvCurrentTime.text = MusicRepository.formatDuration(state.positionMs)
        }
        binding.tvTotalTime.text = MusicRepository.formatDuration(duration)

        if (lastLoadedSongId != song.id) {
            lastLoadedSongId = song.id
            updateFavoriteIcon(favoritesManager.isFavorite(song.id))
            val cached = AlbumArtLoader.getCached(song.id)
            if (cached != null) {
                binding.ivNowArt.setImageBitmap(cached)
            } else {
                binding.ivNowArt.setImageResource(R.drawable.ic_music_note_placeholder)
                lifecycleScope.launch {
                    val bmp = AlbumArtLoader.loadArt(this@NowPlayingActivity, song, 640)
                    if (bmp != null && lastLoadedSongId == song.id) {
                        binding.ivNowArt.setImageBitmap(bmp)
                    }
                }
            }
        }
    }

    private fun updateFavoriteIcon(isFav: Boolean) {
        binding.btnFavorite.setImageResource(
            if (isFav) R.drawable.ic_favorite else R.drawable.ic_favorite_border
        )
        val tint = ContextCompat.getColor(
            this,
            if (isFav) R.color.accent_heart else R.color.text_secondary
        )
        binding.btnFavorite.setColorFilter(tint)
    }

    private fun showQueueDialog() {
        val state = musicService?.uiState?.value ?: return
        if (state.queue.isEmpty()) return
        val titles = state.queue.mapIndexed { idx, s ->
            val prefix = if (idx == state.currentIndex) "▶ " else "${idx + 1}. "
            "$prefix${s.title} — ${s.artist}"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Up Next (${state.queue.size})")
            .setItems(titles) { _, which ->
                musicService?.playIndexInActiveQueue(which)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showSpeedDialog() {
        val speeds = floatArrayOf(0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f)
        val labels = arrayOf("0.75x", "1.0x (Normal)", "1.25x", "1.5x", "1.75x", "2.0x")
        val current = musicService?.uiState?.value?.playbackSpeed ?: 1.0f
        val checked = speeds.indexOfFirst { it == current }.coerceAtLeast(1)

        AlertDialog.Builder(this)
            .setTitle("Playback Speed")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                musicService?.setPlaybackSpeed(speeds[which])
                dialog.dismiss()
            }
            .show()
    }

    private fun showSleepTimerDialog() {
        val minutes = intArrayOf(0, 10, 15, 30, 45, 60)
        val labels = arrayOf("Off", "10 minutes", "15 minutes", "30 minutes", "45 minutes", "60 minutes")

        AlertDialog.Builder(this)
            .setTitle("Sleep Timer")
            .setItems(labels) { _, which ->
                val m = minutes[which]
                musicService?.setSleepTimerMinutes(m)
                val msg = if (m == 0) "Sleep timer turned off" else "Music will stop in $m minutes"
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        stateJob?.cancel()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }
}
