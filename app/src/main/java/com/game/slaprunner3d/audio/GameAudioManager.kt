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
 * Plays custom user-selected MP3 files for the Chaser (max 5s) and Main Character Slaps (4-5 clips, max 3s),
 * with procedural cartoon sound effects as fallback when no custom MP3 is configured.
 */
class GameAudioManager(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var chaserPlayer: MediaPlayer? = null
    private var slapPlayer: MediaPlayer? = null
    private var chaserStopRunnable: Runnable? = null
    private var slapStopRunnable: Runnable? = null

    private var slapCycleIndex = 0

    fun playChaserVoice() {
        val file = AudioPrefs.getChaserFile(context)
        if (file.exists() && file.length() > 0L) {
            playFile(file, AudioPrefs.MAX_CHASER_MS, isChaser = true)
        } else {
            playFallbackChaserBeep()
        }
    }

    fun playSlapVoice(specificSlotIndex: Int? = null) {
        playFallbackSlapCrack()

        if (specificSlotIndex != null) {
            val file = AudioPrefs.getSlapFile(context, specificSlotIndex)
            if (file.exists() && file.length() > 0L) {
                playFile(file, AudioPrefs.MAX_SLAP_MS, isChaser = false)
            }
            return
        }

        val slapFiles = AudioPrefs.getAvailableSlapFiles(context)
        if (slapFiles.isNotEmpty()) {
            val chosen = slapFiles[slapCycleIndex % slapFiles.size]
            slapCycleIndex++
            playFile(chosen, AudioPrefs.MAX_SLAP_MS, isChaser = false)
        }
    }

    fun playIntroPoopSound() {
        thread(isDaemon = true) {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * 0.45).toInt()
                val buffer = ShortArray(numSamples)
                var phase = 0.0
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = 180.0 - 95.0 * (t / 0.45) + 18.0 * sin(2.0 * PI * 28.0 * t)
                    phase += 2.0 * PI * freq / sampleRate
                    val env = sin(PI * (i.toDouble() / numSamples))
                    val sample = (sin(phase) * 0.6 + sin(phase * 2.0) * 0.25) * env
                    buffer[i] = (sample * Short.MAX_VALUE * 0.45).toInt().toShort()
                }
                playPcm(buffer, sampleRate)
            } catch (_: Exception) {
            }
        }
    }

    private fun playFile(file: File, maxDurationMs: Long, isChaser: Boolean) {
        mainHandler.post {
            try {
                if (isChaser) {
                    stopChaser()
                } else {
                    stopSlap()
                }

                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    setDataSource(file.absolutePath)
                    setOnCompletionListener { mp ->
                        try {
                            mp.release()
                        } catch (_: Exception) {
                        }
                        if (isChaser && chaserPlayer === mp) chaserPlayer = null
                        if (!isChaser && slapPlayer === mp) slapPlayer = null
                    }
                    prepare()
                    start()
                }

                val stopTask = Runnable {
                    if (isChaser) stopChaser() else stopSlap()
                }

                if (isChaser) {
                    chaserPlayer = player
                    chaserStopRunnable = stopTask
                } else {
                    slapPlayer = player
                    slapStopRunnable = stopTask
                }
                mainHandler.postDelayed(stopTask, maxDurationMs)
            } catch (_: Exception) {
            }
        }
    }

    private fun playFallbackSlapCrack() {
        thread(isDaemon = true) {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * 0.16).toInt()
                val buffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val env = exp(-t * 32.0)
                    val noise = (Random.nextDouble() * 2.0 - 1.0)
                    val punch = sin(2.0 * PI * 240.0 * t) * 0.5
                    val sample = (noise * 0.75 + punch) * env
                    buffer[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.7).toInt().toShort()
                }
                playPcm(buffer, sampleRate)
            } catch (_: Exception) {
            }
        }
    }

    private fun playFallbackChaserBeep() {
        thread(isDaemon = true) {
            try {
                val sampleRate = 22050
                val numSamples = (sampleRate * 0.35).toInt()
                val buffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val freq = if (t < 0.16) 520.0 else 390.0
                    val env = exp(-t * 4.5)
                    val sample = sin(2.0 * PI * freq * t) * env
                    buffer[i] = (sample * Short.MAX_VALUE * 0.45).toInt().toShort()
                }
                playPcm(buffer, sampleRate)
            } catch (_: Exception) {
            }
        }
    }

    private fun playPcm(samples: ShortArray, sampleRate: Int) {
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
        val durationMs = (samples.size * 1000L) / sampleRate + 60L
        Thread.sleep(durationMs)
        track.stop()
        track.release()
    }

    fun stopChaser() {
        chaserStopRunnable?.let { mainHandler.removeCallbacks(it) }
        chaserStopRunnable = null
        try {
            chaserPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            chaserPlayer?.release()
        } catch (_: Exception) {
        }
        chaserPlayer = null
    }

    fun stopSlap() {
        slapStopRunnable?.let { mainHandler.removeCallbacks(it) }
        slapStopRunnable = null
        try {
            slapPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            slapPlayer?.release()
        } catch (_: Exception) {
        }
        slapPlayer = null
    }

    fun release() {
        stopChaser()
        stopSlap()
    }
}
