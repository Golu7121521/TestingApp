package com.slaprunner.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEngine {
    var enabled: Boolean = true
    private val sampleRate = 22050

    fun playSlap() {
        if (!enabled) return
        playTone(durationMs = 110) { t, progress ->
            val noise = (Random.nextFloat() * 2f - 1f) * exp(-progress * 18.0).toFloat()
            val punch = sin(2.0 * PI * (190.0 - 120.0 * progress) * t).toFloat() * exp(-progress * 14.0).toFloat()
            (noise * 0.7f + punch * 0.5f).coerceIn(-1f, 1f)
        }
    }

    fun playJump() {
        if (!enabled) return
        playTone(durationMs = 130) { t, progress ->
            val freq = 260.0 + 360.0 * progress
            (sin(2.0 * PI * freq * t).toFloat() * (1f - progress) * 0.45f)
        }
    }

    fun playCoin() {
        if (!enabled) return
        playTone(durationMs = 120) { t, progress ->
            val freq = if (progress < 0.5f) 880.0 else 1320.0
            (sin(2.0 * PI * freq * t).toFloat() * (1f - progress) * 0.4f)
        }
    }

    fun playCrash() {
        if (!enabled) return
        playTone(durationMs = 260) { t, progress ->
            val noise = (Random.nextFloat() * 2f - 1f) * exp(-progress * 8.0).toFloat()
            val low = sin(2.0 * PI * (95.0 - 55.0 * progress) * t).toFloat() * exp(-progress * 6.0).toFloat()
            (noise * 0.6f + low * 0.7f).coerceIn(-1f, 1f)
        }
    }

    fun playPunch() {
        if (!enabled) return
        playTone(durationMs = 85) { t, progress ->
            val low = sin(2.0 * PI * (140.0 - 90.0 * progress) * t).toFloat() * exp(-progress * 15.0).toFloat()
            val smack = (Random.nextFloat() * 2f - 1f) * exp(-progress * 22.0).toFloat()
            (low * 0.7f + smack * 0.4f).coerceIn(-1f, 1f)
        }
    }

    private fun playTone(durationMs: Int, generator: (t: Double, progress: Float) -> Float) {
        thread(isDaemon = true) {
            try {
                val count = (sampleRate * durationMs / 1000.0).toInt()
                val samples = ShortArray(count)
                for (i in 0 until count) {
                    val t = i.toDouble() / sampleRate
                    val p = i.toFloat() / count
                    val v = generator(t, p).coerceIn(-1f, 1f)
                    samples[i] = (v * Short.MAX_VALUE).toInt().toShort()
                }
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 40L)
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
    }
}
