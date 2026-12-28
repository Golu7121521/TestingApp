package com.audiostudio.pro

import com.audiostudio.pro.domain.model.EffectChainConfig
import com.audiostudio.pro.effects.AudioDspProcessor
import com.audiostudio.pro.effects.RealTimeDspChain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class AudioDspProcessorTest {

    @Test
    fun normalizeSamples_scalesPeakToTargetDb() {
        val input = floatArrayOf(0.25f, -0.5f, 0.1f, -0.25f)
        val normalized = AudioDspProcessor.normalizeSamples(input, targetDb = 0f)
        val peak = normalized.maxOf { abs(it) }
        assertEquals(1.0f, peak, 0.01f)
    }

    @Test
    fun fadeInAndFadeOut_rampAmplitudeCorrectly() {
        val sr = 1000
        val stereo = FloatArray(sr * 2) { 0.8f }
        val fadedIn = AudioDspProcessor.applyFadeIn(stereo, sr, 500L)
        assertEquals(0f, fadedIn[0], 0.001f)
        assertTrue(fadedIn[500 * 2] > 0.7f)

        val fadedOut = AudioDspProcessor.applyFadeOut(stereo, sr, 500L)
        assertTrue(fadedOut[0] > 0.7f)
        assertTrue(fadedOut[(sr - 1) * 2] < 0.02f)
    }

    @Test
    fun stereoMonoConversions_preserveSignalEnergy() {
        val stereo = floatArrayOf(0.6f, 0.2f, -0.4f, 0.4f)
        val mono = AudioDspProcessor.convertStereoToMono(stereo)
        assertEquals(2, mono.size)
        assertEquals(0.4f, mono[0], 0.001f)
        assertEquals(0.0f, mono[1], 0.001f)

        val backToStereo = AudioDspProcessor.convertMonoToStereo(mono)
        assertEquals(4, backToStereo.size)
        assertEquals(0.4f, backToStereo[0], 0.001f)
        assertEquals(0.4f, backToStereo[1], 0.001f)
    }

    @Test
    fun realTimeDspChain_limiterClampsHotSignal() {
        val frames = 512
        val stereo = FloatArray(frames * 2) { i ->
            sin(i * 0.05).toFloat() * 0.95f
        }
        val chain = RealTimeDspChain(44100)
        val config = EffectChainConfig(
            volumeDb = 12f,
            limiterEnabled = true,
            limiterCeilingDb = -1f
        )
        chain.processBuffer(stereo, frames, config)
        val maxAmp = stereo.maxOf { abs(it) }
        assertTrue("Expected limiter to keep output <= 1.0, was $maxAmp", maxAmp <= 1.0f)
    }

    @Test
    fun resampleStereo_changesFrameCountProportionally() {
        val stereo = FloatArray(2000) { 0.5f }
        val doubled = AudioDspProcessor.resampleStereo(stereo, 2.0f)
        assertEquals(1000, doubled.size)
    }
}
