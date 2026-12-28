package com.audiostudio.pro

import com.audiostudio.pro.audio.WavFileCodec
import com.audiostudio.pro.domain.model.ExportFormat
import com.audiostudio.pro.export.AudioExporter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.math.sin

class WavCodecAndExportValidatorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun writeAndParseWav_roundTripsHeaderAndPassesValidation() {
        val wavFile = tempFolder.newFile("test_output.wav")
        val sampleRate = 44100
        val samples = FloatArray(sampleRate * 2) { i ->
            (sin(2.0 * Math.PI * 440.0 * (i / 2) / sampleRate) * 0.5).toFloat()
        }
        WavFileCodec.writeFloatSamplesToWav(
            outputFile = wavFile,
            samples = samples,
            sampleRate = sampleRate,
            channels = 2,
            bitsPerSample = 16
        )

        val header = WavFileCodec.parseHeader(wavFile)
        assertNotNull(header)
        assertEquals(44100, header!!.sampleRate)
        assertEquals(2, header.channels)
        assertEquals(16, header.bitsPerSample)
        assertEquals(1000L, header.durationMs)
        assertTrue(WavFileCodec.isValidWavFile(wavFile))
        assertNull(AudioExporter.validateExportedFile(wavFile, ExportFormat.WAV))
    }

    @Test
    fun exportValidator_rejectsEmptyFile() {
        val emptyFile = tempFolder.newFile("broken.wav")
        val error = AudioExporter.validateExportedFile(emptyFile, ExportFormat.WAV)
        assertNotNull(error)
    }
}
