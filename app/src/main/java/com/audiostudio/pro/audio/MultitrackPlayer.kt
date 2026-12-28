package com.audiostudio.pro.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.PlaybackParams
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.EffectChainConfig
import com.audiostudio.pro.effects.RealTimeDspChain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MultitrackPlayer(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var playbackJob: Job? = null
    private var audioTrack: AudioTrack? = null
    private var focusRequest: AudioFocusRequest? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    @Volatile
    private var currentProject: AudioProject? = null

    @Volatile
    private var currentEffects: EffectChainConfig = EffectChainConfig()

    @Volatile
    private var seekTargetMs: Long = -1L

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> pause()
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                runCatching { audioTrack?.setVolume(0.25f) }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                runCatching { audioTrack?.setVolume(1.0f) }
            }
        }
    }

    fun updateProject(project: AudioProject) {
        currentProject = project
    }

    fun updateEffects(config: EffectChainConfig) {
        currentEffects = config
        runCatching {
            audioTrack?.let { track ->
                val speed = config.playbackSpeed.coerceIn(0.5f, 2.0f)
                track.playbackParams = PlaybackParams().setSpeed(speed)
            }
        }
    }

    fun seekTo(ms: Long) {
        val clamped = ms.coerceAtLeast(0L)
        _positionMs.value = clamped
        seekTargetMs = clamped
    }

    fun play(project: AudioProject, effects: EffectChainConfig, startMs: Long = _positionMs.value) {
        currentProject = project
        currentEffects = effects
        if (project.totalDurationMs <= 0L) return

        stopInternal(resetPosition = false)
        if (!requestAudioFocus()) return

        _positionMs.value = startMs.coerceIn(0L, project.totalDurationMs)
        _isPlaying.value = true

        playbackJob = scope.launch {
            val sampleRate = project.sampleRate.coerceIn(22050, 48000)
            val chunkFrames = 2048
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkFrames * 4)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            audioTrack = track
            runCatching {
                val speed = currentEffects.playbackSpeed.coerceIn(0.5f, 2.0f)
                if (speed != 1.0f) {
                    track.playbackParams = PlaybackParams().setSpeed(speed)
                }
            }
            track.play()

            val dspChain = RealTimeDspChain(sampleRate)
            val mixBuffer = FloatArray(chunkFrames * 2)
            val pcmOut = ShortArray(chunkFrames * 2)
            val headerCache = mutableMapOf<String, WavHeaderInfo>()

            var currentFrame = (_positionMs.value * sampleRate) / 1000L

            try {
                while (isActive && _isPlaying.value) {
                    val proj = currentProject ?: break
                    val totalFrames = (proj.totalDurationMs * sampleRate) / 1000L
                    if (totalFrames <= 0) break

                    val requestedSeek = seekTargetMs
                    if (requestedSeek >= 0L) {
                        currentFrame = (requestedSeek * sampleRate) / 1000L
                        seekTargetMs = -1L
                    }

                    if (currentFrame >= totalFrames) {
                        _positionMs.value = 0L
                        _isPlaying.value = false
                        break
                    }

                    val framesToMix = chunkFrames.toLong().coerceAtMost(totalFrames - currentFrame).toInt()
                    mixBuffer.fill(0f, 0, framesToMix * 2)

                    val chunkStartMs = (currentFrame * 1000L) / sampleRate
                    val chunkEndMs = ((currentFrame + framesToMix) * 1000L) / sampleRate

                    val anySolo = proj.tracks.any { it.isSolo }
                    val activeTracks = proj.tracks.filter { if (anySolo) it.isSolo else !it.isMuted }

                    for (t in activeTracks) {
                        val panAngle = ((t.pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI
                        val gainL = (cos(panAngle) * t.volume).toFloat()
                        val gainR = (sin(panAngle) * t.volume).toFloat()

                        for (clip in t.clips) {
                            if (clip.endPositionMs <= chunkStartMs || clip.startPositionMs >= chunkEndMs) continue
                            val file = File(clip.sourceFilePath)
                            if (!file.exists()) continue
                            val header = headerCache[clip.sourceFilePath]
                                ?: WavFileCodec.parseHeader(file)?.also { headerCache[clip.sourceFilePath] = it }
                                ?: continue

                            val clipStartFrame = (clip.startPositionMs * sampleRate) / 1000L
                            val clipEndFrame = (clip.endPositionMs * sampleRate) / 1000L
                            val overlapStart = maxOf(currentFrame, clipStartFrame)
                            val overlapEnd = minOf(currentFrame + framesToMix, clipEndFrame)
                            val overlapFrames = (overlapEnd - overlapStart).toInt()
                            if (overlapFrames <= 0) continue

                            val srcOffset = ((clip.trimStartMs * header.sampleRate) / 1000L) +
                                (((overlapStart - clipStartFrame) * header.sampleRate) / sampleRate)
                            val srcFrames = ((overlapFrames.toLong() * header.sampleRate) / sampleRate)
                                .toInt().coerceAtLeast(1)
                            val clipSamples = WavFileCodec.readPcm16RangeAsFloatStereo(
                                file, header, srcOffset, srcFrames
                            )

                            val destOffset = (overlapStart - currentFrame).toInt()
                            for (i in 0 until overlapFrames) {
                                val srcIdx = ((i.toLong() * srcFrames) / overlapFrames)
                                    .toInt().coerceIn(0, srcFrames - 1)
                                mixBuffer[(destOffset + i) * 2] += clipSamples[srcIdx * 2] * gainL
                                mixBuffer[(destOffset + i) * 2 + 1] += clipSamples[srcIdx * 2 + 1] * gainR
                            }
                        }
                    }

                    dspChain.processBuffer(mixBuffer, framesToMix, currentEffects)

                    for (i in 0 until framesToMix * 2) {
                        pcmOut[i] = (mixBuffer[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    }
                    track.write(pcmOut, 0, framesToMix * 2)
                    currentFrame += framesToMix
                    _positionMs.value = (currentFrame * 1000L) / sampleRate
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                if (audioTrack === track) audioTrack = null
                abandonAudioFocus()
                _isPlaying.value = false
            }
        }
    }

    fun previewSingleWavFile(file: File, sampleRate: Int = 44100) {
        val header = WavFileCodec.parseHeader(file) ?: return
        val dummyClip = com.audiostudio.pro.domain.model.AudioClip(
            trackId = "preview",
            name = file.name,
            sourceFilePath = file.absolutePath,
            startPositionMs = 0L,
            trimStartMs = 0L,
            trimEndMs = header.durationMs,
            sourceDurationMs = header.durationMs,
            sampleRate = header.sampleRate,
            channels = header.channels
        )
        val dummyProject = AudioProject(
            id = "preview",
            name = "Preview",
            sampleRate = header.sampleRate.coerceIn(22050, 48000),
            tracks = listOf(
                com.audiostudio.pro.domain.model.AudioTrackModel(
                    id = "preview",
                    projectId = "preview",
                    name = "Preview",
                    clips = listOf(dummyClip)
                )
            )
        )
        play(dummyProject, EffectChainConfig(), 0L)
    }

    fun pause() {
        stopInternal(resetPosition = false)
    }

    fun stop() {
        stopInternal(resetPosition = true)
    }

    private fun stopInternal(resetPosition: Boolean) {
        _isPlaying.value = false
        playbackJob?.cancel()
        playbackJob = null
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        }
        audioTrack = null
        abandonAudioFocus()
        if (resetPosition) _positionMs.value = 0L
    }

    private fun requestAudioFocus(): Boolean {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        focusRequest = req
        return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
    }

    fun release() {
        stop()
    }
}
