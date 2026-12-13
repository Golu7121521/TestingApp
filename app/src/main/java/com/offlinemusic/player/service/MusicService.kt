package com.offlinemusic.player.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.offlinemusic.player.R
import com.offlinemusic.player.data.AlbumArtLoader
import com.offlinemusic.player.model.RepeatMode
import com.offlinemusic.player.model.Song
import com.offlinemusic.player.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val sleepTimerEndMs: Long = 0L
)

class MusicService : Service(), AudioManager.OnAudioFocusChangeListener {

    companion object {
        const val CHANNEL_ID = "pulseplay_playback_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_PLAY_PAUSE = "com.offlinemusic.player.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.offlinemusic.player.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.offlinemusic.player.ACTION_PREVIOUS"
        const val ACTION_STOP = "com.offlinemusic.player.ACTION_STOP"
    }

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var mediaPlayer: MediaPlayer? = null
    private lateinit var mediaSession: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private var originalQueue: List<Song> = emptyList()
    private var activeQueue: MutableList<Song> = mutableListOf()
    private var currentIndex: Int = -1
    private var isPrepared: Boolean = false
    private var resumeOnFocusGain: Boolean = false
    private var currentArtBitmap: Bitmap? = null

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                pausePlayback()
            }
        }
    }

    private val progressUpdater = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && isPrepared) {
                val pos = try { mp.currentPosition.toLong() } catch (_: Exception) { 0L }
                val dur = try { mp.duration.toLong() } catch (_: Exception) { _uiState.value.durationMs }
                val sleepEnd = _uiState.value.sleepTimerEndMs
                if (sleepEnd > 0L && System.currentTimeMillis() >= sleepEnd) {
                    _uiState.value = _uiState.value.copy(sleepTimerEndMs = 0L)
                    pausePlayback()
                } else {
                    _uiState.value = _uiState.value.copy(positionMs = pos, durationMs = dur)
                }
            }
            if (_uiState.value.isPlaying) {
                mainHandler.postDelayed(this, 400L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createNotificationChannel()
        initMediaSession()
        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun initMediaSession() {
        mediaSession = MediaSessionCompat(this, "PulsePlaySession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() { resumePlayback() }
                override fun onPause() { pausePlayback() }
                override fun onSkipToNext() { playNext(fromUser = true) }
                override fun onSkipToPrevious() { playPrevious() }
                override fun onSeekTo(pos: Long) { seekTo(pos) }
                override fun onStop() { stopPlaybackAndService() }
            })
            isActive = true
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> togglePlayPause()
            ACTION_NEXT -> playNext(fromUser = true)
            ACTION_PREVIOUS -> playPrevious()
            ACTION_STOP -> stopPlaybackAndService()
        }
        return START_NOT_STICKY
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty() || startIndex !in songs.indices) return
        originalQueue = songs.toList()
        val selectedSong = songs[startIndex]

        if (_uiState.value.isShuffleEnabled) {
            val rest = songs.filterIndexed { index, _ -> index != startIndex }.shuffled()
            activeQueue = (listOf(selectedSong) + rest).toMutableList()
            currentIndex = 0
        } else {
            activeQueue = songs.toMutableList()
            currentIndex = startIndex
        }

        playSongAt(currentIndex)
    }

    fun playIndexInActiveQueue(index: Int) {
        if (index in activeQueue.indices) {
            currentIndex = index
            playSongAt(currentIndex)
        }
    }

    private fun playSongAt(index: Int) {
        val song = activeQueue.getOrNull(index) ?: return
        if (!requestAudioFocus()) return

        releasePlayer()
        isPrepared = false
        currentArtBitmap = AlbumArtLoader.getCached(song.id)

        _uiState.value = _uiState.value.copy(
            currentSong = song,
            queue = activeQueue.toList(),
            currentIndex = index,
            isPlaying = false,
            positionMs = 0L,
            durationMs = song.duration
        )

        val mp = MediaPlayer().apply {
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { player ->
                isPrepared = true
                applySpeed(player, _uiState.value.playbackSpeed)
                player.start()
                val realDur = if (player.duration > 0) player.duration.toLong() else song.duration
                _uiState.value = _uiState.value.copy(isPlaying = true, durationMs = realDur)
                startProgressLoop()
                updateSessionAndNotification()
            }
            setOnCompletionListener {
                handleTrackCompletion()
            }
            setOnErrorListener { _, _, _ ->
                playNext(fromUser = false)
                true
            }
        }

        try {
            mp.setDataSource(applicationContext, song.uri)
            mp.prepareAsync()
            mediaPlayer = mp
        } catch (_: Exception) {
            releasePlayer()
            return
        }

        serviceScope.launch {
            val loaded = AlbumArtLoader.loadArt(applicationContext, song, 384)
            if (_uiState.value.currentSong?.id == song.id) {
                currentArtBitmap = loaded
                updateSessionAndNotification()
            }
        }
    }

    private fun handleTrackCompletion() {
        when (_uiState.value.repeatMode) {
            RepeatMode.ONE -> playSongAt(currentIndex)
            RepeatMode.ALL -> playNext(fromUser = true)
            RepeatMode.OFF -> {
                if (currentIndex + 1 < activeQueue.size) {
                    playNext(fromUser = false)
                } else {
                    _uiState.value = _uiState.value.copy(isPlaying = false, positionMs = 0L)
                    try { mediaPlayer?.seekTo(0) } catch (_: Exception) {}
                    stopProgressLoop()
                    updateSessionAndNotification()
                }
            }
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            resumePlayback()
        }
    }

    fun resumePlayback() {
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            if (!requestAudioFocus()) return
            applySpeed(mp, _uiState.value.playbackSpeed)
            mp.start()
            _uiState.value = _uiState.value.copy(isPlaying = true)
            startProgressLoop()
            updateSessionAndNotification()
        } else if (currentIndex in activeQueue.indices) {
            playSongAt(currentIndex)
        }
    }

    fun pausePlayback() {
        val mp = mediaPlayer
        if (mp != null && isPrepared && mp.isPlaying) {
            mp.pause()
        }
        _uiState.value = _uiState.value.copy(isPlaying = false)
        stopProgressLoop()
        updateSessionAndNotification()
    }

    fun playNext(fromUser: Boolean = true) {
        if (activeQueue.isEmpty()) return
        val nextIndex = currentIndex + 1
        if (nextIndex < activeQueue.size) {
            currentIndex = nextIndex
            playSongAt(currentIndex)
        } else if (fromUser || _uiState.value.repeatMode == RepeatMode.ALL) {
            currentIndex = 0
            playSongAt(currentIndex)
        }
    }

    fun playPrevious() {
        if (activeQueue.isEmpty()) return
        val mp = mediaPlayer
        if (mp != null && isPrepared && mp.currentPosition > 3500) {
            seekTo(0L)
            return
        }
        currentIndex = if (currentIndex - 1 >= 0) currentIndex - 1 else activeQueue.lastIndex
        playSongAt(currentIndex)
    }

    fun seekTo(positionMs: Long) {
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            val safePos = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(1L))
            try {
                mp.seekTo(safePos.toInt())
                _uiState.value = _uiState.value.copy(positionMs = safePos)
                updateMediaSessionState()
            } catch (_: Exception) {
            }
        }
    }

    fun toggleShuffle() {
        val enable = !_uiState.value.isShuffleEnabled
        val currentSong = activeQueue.getOrNull(currentIndex)
        if (enable) {
            if (currentSong != null) {
                val others = originalQueue.filter { it.id != currentSong.id }.shuffled()
                activeQueue = (listOf(currentSong) + others).toMutableList()
                currentIndex = 0
            }
        } else {
            activeQueue = originalQueue.toMutableList()
            currentIndex = if (currentSong != null) {
                activeQueue.indexOfFirst { it.id == currentSong.id }.coerceAtLeast(0)
            } else {
                0
            }
        }
        _uiState.value = _uiState.value.copy(
            isShuffleEnabled = enable,
            queue = activeQueue.toList(),
            currentIndex = currentIndex
        )
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _uiState.value = _uiState.value.copy(repeatMode = next)
    }

    fun setPlaybackSpeed(speed: Float) {
        _uiState.value = _uiState.value.copy(playbackSpeed = speed)
        val mp = mediaPlayer
        if (mp != null && isPrepared) {
            applySpeed(mp, speed)
            updateMediaSessionState()
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        val endMs = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        _uiState.value = _uiState.value.copy(sleepTimerEndMs = endMs)
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        try {
            val wasPlaying = mp.isPlaying
            val params = mp.playbackParams
            params.speed = speed
            mp.playbackParams = params
            if (!wasPlaying && mp.isPlaying) {
                mp.pause()
            }
        } catch (_: Exception) {
        }
    }

    private fun stopPlaybackAndService() {
        releasePlayer()
        abandonAudioFocus()
        stopProgressLoop()
        _uiState.value = _uiState.value.copy(isPlaying = false, sleepTimerEndMs = 0L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startProgressLoop() {
        mainHandler.removeCallbacks(progressUpdater)
        mainHandler.post(progressUpdater)
    }

    private fun stopProgressLoop() {
        mainHandler.removeCallbacks(progressUpdater)
    }

    private fun updateSessionAndNotification() {
        val song = _uiState.value.currentSong ?: return
        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, song.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, song.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, song.album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, _uiState.value.durationMs)
            .apply {
                currentArtBitmap?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) }
            }
            .build()
        mediaSession.setMetadata(metadata)
        updateMediaSessionState()

        val notification = buildNotification(song)
        if (_uiState.value.isPlaying) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
        }
    }

    private fun updateMediaSessionState() {
        val state = if (_uiState.value.isPlaying) {
            PlaybackStateCompat.STATE_PLAYING
        } else {
            PlaybackStateCompat.STATE_PAUSED
        }
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(
                PlaybackStateCompat.ACTION_PLAY or
                    PlaybackStateCompat.ACTION_PAUSE or
                    PlaybackStateCompat.ACTION_PLAY_PAUSE or
                    PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                    PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackStateCompat.ACTION_SEEK_TO or
                    PlaybackStateCompat.ACTION_STOP
            )
            .setState(state, _uiState.value.positionMs, _uiState.value.playbackSpeed)
            .build()
        mediaSession.setPlaybackState(playbackState)
    }

    private fun buildNotification(song: Song): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = serviceActionPendingIntent(ACTION_PREVIOUS, 1)
        val playPausePending = serviceActionPendingIntent(ACTION_PLAY_PAUSE, 2)
        val nextPending = serviceActionPendingIntent(ACTION_NEXT, 3)
        val stopPending = serviceActionPendingIntent(ACTION_STOP, 4)

        val isPlaying = _uiState.value.isPlaying
        val playPauseIcon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        val playPauseLabel = if (isPlaying) "Pause" else "Play"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(song.title)
            .setContentText("${song.artist} • ${song.album}")
            .setLargeIcon(currentArtBitmap)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(stopPending)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(R.drawable.ic_previous, "Previous", prevPending)
            .addAction(playPauseIcon, playPauseLabel, playPausePending)
            .addAction(R.drawable.ic_next, "Next", nextPending)
            .setStyle(
                MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun serviceActionPendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, MusicService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for offline music playback"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    private fun requestAudioFocus(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(this)
                .build()
            audioFocusRequest = req
            audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(
                this,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(this)
        }
    }

    override fun onAudioFocusChange(focusChange: Int) {
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                resumeOnFocusGain = false
                pausePlayback()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                resumeOnFocusGain = _uiState.value.isPlaying
                pausePlayback()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                try { mediaPlayer?.setVolume(0.25f, 0.25f) } catch (_: Exception) {}
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                try { mediaPlayer?.setVolume(1.0f, 1.0f) } catch (_: Exception) {}
                if (resumeOnFocusGain) {
                    resumeOnFocusGain = false
                    resumePlayback()
                }
            }
        }
    }

    private fun releasePlayer() {
        mediaPlayer?.let {
            try {
                if (it.isPlaying) it.stop()
            } catch (_: Exception) {
            }
            try {
                it.release()
            } catch (_: Exception) {
            }
        }
        mediaPlayer = null
        isPrepared = false
    }

    override fun onDestroy() {
        super.onDestroy()
        stopProgressLoop()
        releasePlayer()
        abandonAudioFocus()
        mediaSession.isActive = false
        mediaSession.release()
        try {
            unregisterReceiver(noisyReceiver)
        } catch (_: Exception) {
        }
        serviceScope.cancel()
    }
}
