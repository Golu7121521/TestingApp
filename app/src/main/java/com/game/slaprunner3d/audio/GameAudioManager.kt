package com.game.slaprunner3d.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full audio engine:
 * - Looping original upbeat cartoon background music (synthesized PCM, zero copyright issues)
 * - Sound effects: UI click, running footsteps, cartoon slap impact, pedestrian fly-away whistle,
 *   stumble/bump, game over sting
 * - Non-overlapping custom MP3 dialogue playback (Chaser max 5s, 5 Slap slots max 3s randomly selected)
 * - Master sound toggle + separate Music & SFX volume controls
 */
class GameAudioManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    // Single dialogue player guarantees dialogues NEVER overlap
    private var activeDialoguePlayer: MediaPlayer? = null
    private var dialogueStopRunnable: Runnable? = null

    // Looping background music track
    private var bgmTrack: AudioTrack? = null
    private var isBgmRunning = false

    private fun isSoundOn(): Boolean = AudioPrefs.isMasterSoundEnabled(context)
    private fun musicGain(): Float = if (isSoundOn()) AudioPrefs.getMusicVolumePct(context) / 100f else 0f
    private fun sfxGain(): Float = if (isSoundOn()) AudioPrefs.getSfxVolumePct(context) / 100f else 0f

    fun applyVolumeSettings() {
        val gain = musicGain()
        try {
            bgmTrack?.setVolume(gain * 0.45f)
        } catch (_: Exception) {
        }
        if (!isSoundOn()) {
            stopActiveDialogue()
        }
    }

    fun startBackgroundMusic() {
        if (isBgmRunning) {
            applyVolumeSettings()
            return
        }
        isBgmRunning = true
        thread(isDaemon = true) {
            try {
                val sampleRate = 22050
                // Cheerful 16-beat cartoon arcade melody loop (4 seconds)
                val bpm = 120.0
                val beatSec = 60.0 / bpm
                val notes = doubleArrayOf(
                    261.63, 329.63, 392.00, 329.63,
                    293.66, 349.23, 440.00, 349.23,
                    329.63, 392.00, 523.25, 392.00,
                    293.66, 392.00, 493.88, 392.00
                )
                val bass = doubleArrayOf(
                    130.81, 130.81, 146.83, 146.83,
                    164.81, 164.81, 146.83, 196.00
                )
                val totalSec = notes.size * (beatSec * 0.5)
                val numSamples = (sampleRate * totalSec).toInt()
                val buffer = ShortArray(numSamples)

                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val noteIdx = ((t / (beatSec * 0.5)).toInt()).coerceIn(0, notes.size - 1)
                    val bassIdx = ((t / beatSec).toInt()).coerceIn(0, bass.size - 1)
                    val localT = t % (beatSec * 0.5)
                    val env = exp(-localT * 6.0)
                    val lead = sin(2.0 * PI * notes[noteIdx] * t) * 0.35 * env
                    val low = sin(2.0 * PI * bass[bassIdx] * t) * 0.25
                    val sample = (lead + low).coerceIn(-1.0, 1.0)
                    buffer[i] = (sample * Short.MAX_VALUE * 0.5).toInt().toShort()
                }

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(buffer, 0, buffer.size)
                track.setLoopPoints(0, buffer.size, -1)
                track.setVolume(musicGain() * 0.45f)
                if (isBgmRunning) {
                    track.play()
                    bgmTrack = track
                } else {
                    track.release()
                }
            } catch (_: Exception) {
                isBgmRunning = false
            }
        }
    }

    fun pauseBackgroundMusic() {
        try {
            bgmTrack?.pause()
        } catch (_: Exception) {
        }
    }

    fun resumeBackgroundMusic() {
        applyVolumeSettings()
        if (bgmTrack != null) {
            try {
                bgmTrack?.play()
            } catch (_: Exception) {
            }
        } else {
            startBackgroundMusic()
        }
    }

    fun playMenuClick() {
        val gain = sfxGain()
        if (gain <= 0.01f) return
        playShortTone(freqStart = 660.0, freqEnd = 880.0, durSec = 0.07, gain = gain * 0.45f)
    }

    fun playFootstep() {
        val gain = sfxGain()
        if (gain <= 0.01f) return
        playNoiseBurst(durSec = 0.045, toneFreq = 110.0, decay = 48.0, gain = gain * 0.22f)
    }

    fun playIntroComedySound() {
        val gain = sfxGain()
        if (gain <= 0.01f) return
        thread(isDaemon = true) {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * 0.42).toInt()
                val buf = ShortArray(numSamples)
                var phase = 0.0
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = 185.0 - 95.0 * (t / 0.42) + 16.0 * sin(2.0 * PI * 26.0 * t)
                    phase += 2.0 * PI * freq / sampleRate
                    val env = sin(PI * (i.toDouble() / numSamples))
                    val s = (sin(phase) * 0.65 + sin(phase * 2.0) * 0.25) * env * gain
                    buf[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.55).toInt().toShort()
                }
                playPcmOneShot(buf, sampleRate)
            } catch (_: Exception) {
            }
        }
    }

    fun playObstacleBump() {
        val gain = sfxGain()
        if (gain <= 0.01f) return
        playShortTone(freqStart = 180.0, freqEnd = 65.0, durSec = 0.22, gain = gain * 0.75f)
    }

    fun playGameOverSound() {
        val gain = sfxGain()
        if (gain <= 0.01f) return
        playShortTone(freqStart = 380.0, freqEnd = 120.0, durSec = 0.55, gain = gain * 0.65f)
    }

    fun playChaserDialogue() {
        if (!isSoundOn()) return
        val file = AudioPrefs.getChaserFile(context)
        if (file.exists() && file.length() > 0L) {
            playDialogueFile(file, AudioPrefs.MAX_CHASER_MS)
        } else {
            // Default cartoon chaser shout SFX
            playShortTone(freqStart = 520.0, freqEnd = 360.0, durSec = 0.34, gain = sfxGain() * 0.55f)
        }
    }

    fun playSlapInteraction(specificSlotIndex: Int? = null) {
        if (!isSoundOn()) return
        val gain = sfxGain()

        // 1. Crisp cartoon slap impact + pedestrian fly-away whistle SFX
        playNoiseBurst(durSec = 0.14, toneFreq = 250.0, decay = 32.0, gain = gain * 0.75f)
        playShortTone(freqStart = 420.0, freqEnd = 980.0, durSec = 0.24, gain = gain * 0.35f)

        // 2. Play specific slot (Settings preview) OR random configured slap MP3
        if (specificSlotIndex != null) {
            val f = AudioPrefs.getSlapFile(context, specificSlotIndex)
            if (f.exists() && f.length() > 0L) {
                playDialogueFile(f, AudioPrefs.MAX_SLAP_MS)
            }
            return
        }

        val slapFiles = AudioPrefs.getAvailableSlapFiles(context)
        if (slapFiles.isNotEmpty()) {
            val chosen = slapFiles[Random.nextInt(slapFiles.size)]
            playDialogueFile(chosen, AudioPrefs.MAX_SLAP_MS)
        }
    }

    private fun playDialogueFile(file: File, maxDurationMs: Long) {
        val vol = sfxGain()
        if (vol <= 0.01f) return

        mainHandler.post {
            try {
                // Prevent overlapping dialogues
                stopActiveDialogueInternal()

                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(file.absolutePath)
                    setVolume(vol, vol)
                    setOnCompletionListener { mp ->
                        try {
                            mp.release()
                        } catch (_: Exception) {
                        }
                        if (activeDialoguePlayer === mp) {
                            activeDialoguePlayer = null
                        }
                    }
                    prepare()
                    start()
                }

                activeDialoguePlayer = player
                val stopTask = Runnable { stopActiveDialogueInternal() }
                dialogueStopRunnable = stopTask
                mainHandler.postDelayed(stopTask, maxDurationMs)
            } catch (_: Exception) {
                stopActiveDialogueInternal()
            }
        }
    }

    fun stopActiveDialogue() {
        mainHandler.post { stopActiveDialogueInternal() }
    }

    private fun stopActiveDialogueInternal() {
        dialogueStopRunnable?.let { mainHandler.removeCallbacks(it) }
        dialogueStopRunnable = null
        try {
            activeDialoguePlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            activeDialoguePlayer?.release()
        } catch (_: Exception) {
        }
        activeDialoguePlayer = null
    }

    private fun playShortTone(freqStart: Double, freqEnd: Double, durSec: Double, gain: Float) {
        thread(isDaemon = true) {
            try {
                val sr = 22050
                val n = (sr * durSec).toInt()
                val buf = ShortArray(n)
                var phase = 0.0
                for (i in 0 until n) {
                    val frac = i.toDouble() / n
                    val freq = freqStart + (freqEnd - freqStart) * frac
                    phase += 2.0 * PI * freq / sr
                    val env = sin(PI * frac)
                    val s = sin(phase) * env * gain
                    buf[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.6).toInt().toShort()
                }
                playPcmOneShot(buf, sr)
            } catch (_: Exception) {
            }
        }
    }

    private fun playNoiseBurst(durSec: Double, toneFreq: Double, decay: Double, gain: Float) {
        thread(isDaemon = true) {
            try {
                val sr = 22050
                val n = (sr * durSec).toInt()
                val buf = ShortArray(n)
                for (i in 0 until n) {
                    val t = i.toDouble() / sr
                    val env = exp(-t * decay)
                    val noise = Random.nextDouble() * 2.0 - 1.0
                    val punch = sin(2.0 * PI * toneFreq * t) * 0.5
                    val s = (noise * 0.72 + punch) * env * gain
                    buf[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.75).toInt().toShort()
                }
                playPcmOneShot(buf, sr)
            } catch (_: Exception) {
            }
        }
    }

    private fun playPcmOneShot(samples: ShortArray, sampleRate: Int) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuf, samples.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        val durationMs = (samples.size * 1000L) / sampleRate + 45L
        Thread.sleep(durationMs)
        track.stop()
        track.release()
    }

    fun release() {
        stopActiveDialogue()
        isBgmRunning = false
        try {
            bgmTrack?.stop()
        } catch (_: Exception) {
        }
        try {
            bgmTrack?.release()
        } catch (_: Exception) {
        }
        bgmTrack = null
    }
}
