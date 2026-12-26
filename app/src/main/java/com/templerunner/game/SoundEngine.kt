package com.templerunner.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class SoundEngine {
    @Volatile
    var isMuted: Boolean = false

    private val executor = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    fun playCoin(streak: Int) {
        if (isMuted) return
        val baseFreq = 880.0 + (streak.coerceAtMost(10) * 55.0)
        playTone(baseFreq, baseFreq * 1.45, 0.09, 0.35)
    }

    fun playJump() {
        if (isMuted) return
        playTone(240.0, 580.0, 0.14, 0.30)
    }

    fun playSlide() {
        if (isMuted) return
        playNoiseSweep(0.16, 0.22)
    }

    fun playPowerUp() {
        if (isMuted) return
        executor.execute {
            try {
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
                val stepSamples = (sampleRate * 0.065).toInt()
                val buf = ShortArray(stepSamples * notes.size)
                for (n in notes.indices) {
                    val freq = notes[n]
                    for (i in 0 until stepSamples) {
                        val t = i.toDouble() / sampleRate
                        val env = exp(-t * 14.0)
                        val v = sin(2.0 * PI * freq * t) * env * 0.38
                        buf[n * stepSamples + i] = (v * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    }
                }
                writePcm(buf)
            } catch (_: Throwable) {
            }
        }
    }

    fun playShieldBreak() {
        if (isMuted) return
        playTone(720.0, 180.0, 0.22, 0.42)
    }

    fun playCrash() {
        if (isMuted) return
        playTone(150.0, 42.0, 0.32, 0.50)
    }

    private fun playTone(startFreq: Double, endFreq: Double, durationSec: Double, volume: Double) {
        executor.execute {
            try {
                val count = (sampleRate * durationSec).toInt()
                val buf = ShortArray(count)
                var phase = 0.0
                for (i in 0 until count) {
                    val frac = i.toDouble() / count
                    val freq = startFreq + (endFreq - startFreq) * frac
                    phase += 2.0 * PI * freq / sampleRate
                    val env = (1.0 - frac) * exp(-frac * 2.5)
                    val sample = sin(phase) * env * volume
                    buf[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                writePcm(buf)
            } catch (_: Throwable) {
            }
        }
    }

    private fun playNoiseSweep(durationSec: Double, volume: Double) {
        executor.execute {
            try {
                val count = (sampleRate * durationSec).toInt()
                val buf = ShortArray(count)
                val rng = Random(System.nanoTime())
                var lp = 0.0
                for (i in 0 until count) {
                    val frac = i.toDouble() / count
                    val white = rng.nextDouble(-1.0, 1.0)
                    lp = lp * 0.78 + white * 0.22
                    val env = (1.0 - frac) * volume
                    buf[i] = (lp * env * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                writePcm(buf)
            } catch (_: Throwable) {
            }
        }
    }

    private fun writePcm(samples: ShortArray) {
        val byteLen = samples.size * 2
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
            .setBufferSizeInBytes(byteLen.coerceAtLeast(1024))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        val sleepMs = (samples.size * 1000L / sampleRate) + 25L
        Thread.sleep(sleepMs)
        track.stop()
        track.release()
    }

    fun release() {
        executor.shutdownNow()
    }
}
