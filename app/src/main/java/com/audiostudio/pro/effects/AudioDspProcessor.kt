package com.audiostudio.pro.effects

import com.audiostudio.pro.audio.WavFileCodec
import com.audiostudio.pro.domain.model.EffectChainConfig
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Second-order IIR Biquad filter (Audio EQ Cookbook) for peaking EQ, low-shelf, and high-shelf.
 */
class BiquadFilter {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0

    private var x1L = 0.0; private var x2L = 0.0; private var y1L = 0.0; private var y2L = 0.0
    private var x1R = 0.0; private var x2R = 0.0; private var y1R = 0.0; private var y2R = 0.0

    fun configurePeaking(sampleRate: Int, freqHz: Double, q: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) {
            setBypass(); return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cosW0) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha / a) / a0
    }

    fun configureLowShelf(sampleRate: Int, freqHz: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) {
            setBypass(); return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt(2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    fun configureHighShelf(sampleRate: Int, freqHz: Double, gainDb: Double) {
        if (abs(gainDb) < 0.05) {
            setBypass(); return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt(2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    private fun setBypass() {
        b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
    }

    fun processLeft(x: Float): Float {
        val xd = x.toDouble()
        val y = b0 * xd + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
        x2L = x1L; x1L = xd; y2L = y1L; y1L = y
        return y.toFloat()
    }

    fun processRight(x: Float): Float {
        val xd = x.toDouble()
        val y = b0 * xd + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
        x2R = x1R; x1R = xd; y2R = y1R; y1R = y
        return y.toFloat()
    }
}

/**
 * Feedback stereo echo / delay line.
 */
class FeedbackEcho(sampleRate: Int, maxDelayMs: Int = 1200) {
    private val maxSamples = ((sampleRate * maxDelayMs) / 1000).coerceAtLeast(1)
    private val bufferL = FloatArray(maxSamples)
    private val bufferR = FloatArray(maxSamples)
    private var writePos = 0
    private val sr = sampleRate

    fun process(stereo: FloatArray, frames: Int, delayMs: Float, feedback: Float, wet: Float) {
        if (wet <= 0.001f) return
        val delaySamples = ((sr * delayMs) / 1000f).toInt().coerceIn(1, maxSamples - 1)
        val fb = feedback.coerceIn(0f, 0.85f)
        val w = wet.coerceIn(0f, 1f)
        for (i in 0 until frames) {
            val readPos = (writePos - delaySamples + maxSamples) % maxSamples
            val inL = stereo[i * 2]
            val inR = stereo[i * 2 + 1]
            val delayedL = bufferL[readPos]
            val delayedR = bufferR[readPos]
            bufferL[writePos] = (inL + delayedL * fb).coerceIn(-2f, 2f)
            bufferR[writePos] = (inR + delayedR * fb).coerceIn(-2f, 2f)
            stereo[i * 2] = inL + delayedL * w
            stereo[i * 2 + 1] = inR + delayedR * w
            writePos = (writePos + 1) % maxSamples
        }
    }
}

/**
 * Lightweight Schroeder algorithmic reverb (4 parallel comb filters + 2 series allpass filters).
 */
class SchroederReverb(sampleRate: Int) {
    private val scale = sampleRate / 44100.0
    private val combDelays = intArrayOf(1116, 1188, 1277, 1356).map { (it * scale).toInt().coerceAtLeast(32) }
    private val allpassDelays = intArrayOf(556, 441).map { (it * scale).toInt().coerceAtLeast(16) }

    private val combL = combDelays.map { FloatArray(it) }
    private val combR = combDelays.map { FloatArray(it + 23) }
    private val combIdxL = IntArray(combDelays.size)
    private val combIdxR = IntArray(combDelays.size)

    private val apL = allpassDelays.map { FloatArray(it) }
    private val apR = allpassDelays.map { FloatArray(it + 17) }
    private val apIdxL = IntArray(allpassDelays.size)
    private val apIdxR = IntArray(allpassDelays.size)

    fun process(stereo: FloatArray, frames: Int, wet: Float, roomSize: Float) {
        if (wet <= 0.001f) return
        val fb = 0.70f + roomSize.coerceIn(0f, 1f) * 0.24f
        val w = wet.coerceIn(0f, 1f)
        val dry = 1f - w * 0.45f

        for (i in 0 until frames) {
            val inL = stereo[i * 2]
            val inR = stereo[i * 2 + 1]
            val monoIn = (inL + inR) * 0.25f

            var outL = 0f
            var outR = 0f
            for (c in combL.indices) {
                val bufL = combL[c]
                val idxL = combIdxL[c]
                val yL = bufL[idxL]
                bufL[idxL] = monoIn + yL * fb
                combIdxL[c] = (idxL + 1) % bufL.size
                outL += yL

                val bufR = combR[c]
                val idxR = combIdxR[c]
                val yR = bufR[idxR]
                bufR[idxR] = monoIn + yR * fb
                combIdxR[c] = (idxR + 1) % bufR.size
                outR += yR
            }

            for (a in apL.indices) {
                val bufL = apL[a]
                val idxL = apIdxL[a]
                val delayedL = bufL[idxL]
                val vL = outL + delayedL * 0.5f
                bufL[idxL] = vL
                outL = delayedL - vL * 0.5f
                apIdxL[a] = (idxL + 1) % bufL.size

                val bufR = apR[a]
                val idxR = apIdxR[a]
                val delayedR = bufR[idxR]
                val vR = outR + delayedR * 0.5f
                bufR[idxR] = vR
                outR = delayedR - vR * 0.5f
                apIdxR[a] = (idxR + 1) % bufR.size
            }

            stereo[i * 2] = inL * dry + outL * w
            stereo[i * 2 + 1] = inR * dry + outR * w
        }
    }
}

/**
 * Stateful real-time DSP chain applied to stereo float buffers during playback and offline rendering.
 */
class RealTimeDspChain(private val sampleRate: Int) {
    private val eq60 = BiquadFilter()
    private val eq230 = BiquadFilter()
    private val eq910 = BiquadFilter()
    private val eq3600 = BiquadFilter()
    private val eq14000 = BiquadFilter()
    private val bassShelf = BiquadFilter()
    private val trebleShelf = BiquadFilter()
    private val echo = FeedbackEcho(sampleRate)
    private val reverb = SchroederReverb(sampleRate)
    private var compEnvelope = 0f

    fun processBuffer(stereo: FloatArray, frames: Int, config: EffectChainConfig) {
        eq60.configurePeaking(sampleRate, 60.0, 1.0, config.eq60HzDb.toDouble())
        eq230.configurePeaking(sampleRate, 230.0, 1.0, config.eq230HzDb.toDouble())
        eq910.configurePeaking(sampleRate, 910.0, 1.0, config.eq910HzDb.toDouble())
        eq3600.configurePeaking(sampleRate, 3600.0, 1.0, config.eq3600HzDb.toDouble())
        eq14000.configurePeaking(sampleRate, 14000.0, 1.0, config.eq14000HzDb.toDouble())
        bassShelf.configureLowShelf(sampleRate, 120.0, config.bassBoostDb.toDouble())
        trebleShelf.configureHighShelf(sampleRate, 8000.0, config.trebleDb.toDouble())

        val linearGain = AudioDspProcessor.dbToLinear(config.volumeDb)
        val bal = config.channelBalance.coerceIn(-1f, 1f)
        val leftBal = if (bal > 0f) 1f - bal else 1f
        val rightBal = if (bal < 0f) 1f + bal else 1f

        val attackCoeff = exp(-1.0 / (0.008 * sampleRate)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.120 * sampleRate)).toFloat()
        val compMakeup = AudioDspProcessor.dbToLinear(config.compressorMakeupDb)
        val limiterCeiling = AudioDspProcessor.dbToLinear(config.limiterCeilingDb)

        for (i in 0 until frames) {
            var l = stereo[i * 2] * linearGain * leftBal
            var r = stereo[i * 2 + 1] * linearGain * rightBal

            // 5-band EQ + Bass/Treble shelves
            l = eq60.processLeft(l); r = eq60.processRight(r)
            l = eq230.processLeft(l); r = eq230.processRight(r)
            l = eq910.processLeft(l); r = eq910.processRight(r)
            l = eq3600.processLeft(l); r = eq3600.processRight(r)
            l = eq14000.processLeft(l); r = eq14000.processRight(r)
            l = bassShelf.processLeft(l); r = bassShelf.processRight(r)
            l = trebleShelf.processLeft(l); r = trebleShelf.processRight(r)

            // Dynamic Range Compressor
            if (config.compressorEnabled) {
                val peak = maxOf(abs(l), abs(r))
                compEnvelope = if (peak > compEnvelope) {
                    attackCoeff * compEnvelope + (1f - attackCoeff) * peak
                } else {
                    releaseCoeff * compEnvelope + (1f - releaseCoeff) * peak
                }
                val envDb = AudioDspProcessor.linearToDb(compEnvelope)
                var gainReductionDb = 0f
                if (envDb > config.compressorThresholdDb) {
                    val over = envDb - config.compressorThresholdDb
                    gainReductionDb = over * (1f - 1f / config.compressorRatio.coerceAtLeast(1f))
                }
                val compGain = AudioDspProcessor.dbToLinear(-gainReductionDb) * compMakeup
                l *= compGain
                r *= compGain
            }

            stereo[i * 2] = l
            stereo[i * 2 + 1] = r
        }

        // Time-based effects
        echo.process(stereo, frames, config.echoDelayMs, config.echoFeedback, config.echoWet)
        reverb.process(stereo, frames, config.reverbWet, config.reverbRoomSize)

        // Brickwall / Soft-Knee Limiter
        for (i in 0 until frames * 2) {
            var s = stereo[i]
            if (config.limiterEnabled) {
                if (abs(s) > limiterCeiling) {
                    s = (tanh((s / limiterCeiling).toDouble()) * limiterCeiling).toFloat()
                }
            }
            stereo[i] = s.coerceIn(-1f, 1f)
        }
    }
}

/**
 * Stateless and file-level offline DSP utilities.
 */
object AudioDspProcessor {

    fun dbToLinear(db: Float): Float = 10.0.pow(db / 20.0).toFloat()

    fun linearToDb(linear: Float): Float {
        return if (linear <= 1e-6f) -120f else (20.0 * log10(linear.toDouble())).toFloat()
    }

    fun normalizeSamples(samples: FloatArray, targetDb: Float = -1.0f): FloatArray {
        val peak = samples.maxOfOrNull { abs(it) } ?: 0f
        if (peak < 1e-6f) return samples.copyOf()
        val targetLinear = dbToLinear(targetDb).coerceIn(0.05f, 1.0f)
        val gain = targetLinear / peak
        return FloatArray(samples.size) { (samples[it] * gain).coerceIn(-1f, 1f) }
    }

    fun applyFadeIn(stereo: FloatArray, sampleRate: Int, fadeDurationMs: Long): FloatArray {
        val out = stereo.copyOf()
        val totalFrames = out.size / 2
        val fadeFrames = ((sampleRate * fadeDurationMs) / 1000L).toInt().coerceIn(0, totalFrames)
        if (fadeFrames <= 0) return out
        for (f in 0 until fadeFrames) {
            val factor = f.toFloat() / fadeFrames.toFloat()
            out[f * 2] *= factor
            out[f * 2 + 1] *= factor
        }
        return out
    }

    fun applyFadeOut(stereo: FloatArray, sampleRate: Int, fadeDurationMs: Long): FloatArray {
        val out = stereo.copyOf()
        val totalFrames = out.size / 2
        val fadeFrames = ((sampleRate * fadeDurationMs) / 1000L).toInt().coerceIn(0, totalFrames)
        if (fadeFrames <= 0) return out
        val startFrame = totalFrames - fadeFrames
        for (f in startFrame until totalFrames) {
            val factor = (totalFrames - f).toFloat() / fadeFrames.toFloat()
            out[f * 2] *= factor
            out[f * 2 + 1] *= factor
        }
        return out
    }

    fun convertStereoToMono(stereo: FloatArray): FloatArray {
        val frames = stereo.size / 2
        val mono = FloatArray(frames)
        for (f in 0 until frames) {
            mono[f] = ((stereo[f * 2] + stereo[f * 2 + 1]) * 0.5f).coerceIn(-1f, 1f)
        }
        return mono
    }

    fun convertMonoToStereo(mono: FloatArray): FloatArray {
        val stereo = FloatArray(mono.size * 2)
        for (f in mono.indices) {
            stereo[f * 2] = mono[f]
            stereo[f * 2 + 1] = mono[f]
        }
        return stereo
    }

    /**
     * Adaptive RMS noise gate + gentle 1-pole low-pass noise floor suppression.
     */
    fun applyNoiseReduction(
        stereo: FloatArray,
        sampleRate: Int,
        noiseFloorDb: Float = -42f,
        strength: Float = 0.5f
    ): FloatArray {
        val out = stereo.copyOf()
        val frames = out.size / 2
        val threshold = dbToLinear(noiseFloorDb)
        val attenuation = (1f - strength.coerceIn(0f, 0.95f))
        val windowFrames = (sampleRate * 0.015f).toInt().coerceAtLeast(64)
        var smoothGain = 1f
        var f = 0
        while (f < frames) {
            val end = (f + windowFrames).coerceAtMost(frames)
            var sumSq = 0.0
            for (i in f until end) {
                val m = (out[i * 2] + out[i * 2 + 1]) * 0.5f
                sumSq += m * m
            }
            val rms = sqrt(sumSq / (end - f).coerceAtLeast(1)).toFloat()
            val targetGain = if (rms < threshold) attenuation else 1f
            for (i in f until end) {
                smoothGain = smoothGain * 0.95f + targetGain * 0.05f
                out[i * 2] *= smoothGain
                out[i * 2 + 1] *= smoothGain
            }
            f = end
        }
        return out
    }

    /**
     * Pitch/Speed resampling via linear interpolation.
     * ratio > 1.0 raises pitch / increases speed; ratio < 1.0 lowers pitch / slows down.
     */
    fun resampleStereo(stereo: FloatArray, ratio: Float): FloatArray {
        val safeRatio = ratio.coerceIn(0.5f, 2.0f)
        val inFrames = stereo.size / 2
        if (inFrames <= 1 || abs(safeRatio - 1f) < 0.001f) return stereo.copyOf()
        val outFrames = (inFrames / safeRatio).toInt().coerceAtLeast(1)
        val out = FloatArray(outFrames * 2)
        for (i in 0 until outFrames) {
            val srcPos = i * safeRatio
            val idx0 = srcPos.toInt().coerceIn(0, inFrames - 1)
            val idx1 = (idx0 + 1).coerceIn(0, inFrames - 1)
            val frac = srcPos - idx0
            out[i * 2] = stereo[idx0 * 2] * (1f - frac) + stereo[idx1 * 2] * frac
            out[i * 2 + 1] = stereo[idx0 * 2 + 1] * (1f - frac) + stereo[idx1 * 2 + 1] * frac
        }
        return out
    }

    fun semitonesToRatio(semitones: Float): Float = 2.0.pow(semitones / 12.0).toFloat()

    /**
     * Applies offline processing to a WAV file and writes a new processed WAV file.
     */
    fun processWavOffline(
        inputWav: File,
        outputWav: File,
        operation: OfflineEffectOperation,
        config: EffectChainConfig,
        onProgress: (Float) -> Unit = {}
    ): Result<File> = runCatching {
        val header = WavFileCodec.parseHeader(inputWav) ?: error("Invalid source WAV file.")
        val totalFrames = header.totalFrames.toInt()
        require(totalFrames > 0) { "Source audio is empty." }

        val stereo = WavFileCodec.readPcm16RangeAsFloatStereo(inputWav, header, 0, totalFrames)
        onProgress(0.35f)

        val processed: Pair<FloatArray, Int> = when (operation) {
            OfflineEffectOperation.NORMALIZE ->
                normalizeSamples(stereo, config.normalizeTargetDb) to 2
            OfflineEffectOperation.FADE_IN ->
                applyFadeIn(stereo, header.sampleRate, config.fadeInMs) to 2
            OfflineEffectOperation.FADE_OUT ->
                applyFadeOut(stereo, header.sampleRate, config.fadeOutMs) to 2
            OfflineEffectOperation.NOISE_REDUCTION ->
                applyNoiseReduction(stereo, header.sampleRate, config.noiseFloorDb, config.noiseReductionStrength) to 2
            OfflineEffectOperation.PITCH_SHIFT ->
                resampleStereo(stereo, semitonesToRatio(config.pitchSemitones)) to 2
            OfflineEffectOperation.PLAYBACK_SPEED ->
                resampleStereo(stereo, config.playbackSpeed) to 2
            OfflineEffectOperation.STEREO_TO_MONO ->
                convertStereoToMono(stereo) to 1
            OfflineEffectOperation.MONO_TO_STEREO -> {
                val mono = convertStereoToMono(stereo)
                convertMonoToStereo(mono) to 2
            }
            OfflineEffectOperation.BAKE_REALTIME_CHAIN -> {
                val chain = RealTimeDspChain(header.sampleRate)
                val copy = stereo.copyOf()
                chain.processBuffer(copy, totalFrames, config)
                copy to 2
            }
        }
        onProgress(0.8f)

        WavFileCodec.writeFloatSamplesToWav(
            outputFile = outputWav,
            samples = processed.first,
            sampleRate = header.sampleRate,
            channels = processed.second,
            bitsPerSample = 16
        )
        onProgress(1f)
        outputWav
    }
}

enum class OfflineEffectOperation(val label: String) {
    NORMALIZE("Normalize Audio"),
    FADE_IN("Fade In"),
    FADE_OUT("Fade Out"),
    NOISE_REDUCTION("Noise Reduction"),
    PITCH_SHIFT("Pitch Shift"),
    PLAYBACK_SPEED("Playback Speed"),
    STEREO_TO_MONO("Stereo to Mono"),
    MONO_TO_STEREO("Mono to Stereo"),
    BAKE_REALTIME_CHAIN("Apply Live Effects Chain")
}
