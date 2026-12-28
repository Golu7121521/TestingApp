package com.audiostudio.pro.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs

class WaveformGenerator {

    suspend fun extractPeaks(
        wavFile: File,
        bucketCount: Int = 180
    ): List<Float> = withContext(Dispatchers.IO) {
        extractPeaksBlocking(wavFile, bucketCount)
    }

    fun extractPeaksBlocking(wavFile: File, bucketCount: Int = 180): List<Float> {
        val header = WavFileCodec.parseHeader(wavFile) ?: return emptyList()
        if (header.totalFrames <= 0 || bucketCount <= 0) return emptyList()

        val peaks = FloatArray(bucketCount)
        val framesPerBucket = (header.totalFrames / bucketCount).coerceAtLeast(1L)
        val chunkFrames = 2048
        val rawBuf = ByteArray(chunkFrames * header.bytesPerFrame)
        val stereoBuf = FloatArray(chunkFrames * 2)

        RandomAccessFile(wavFile, "r").use { raf ->
            raf.seek(header.dataOffset)
            var frameIndex = 0L
            val maxFrames = header.totalFrames
            while (frameIndex < maxFrames) {
                val toReadFrames = chunkFrames.toLong().coerceAtMost(maxFrames - frameIndex).toInt()
                val bytesRead = raf.read(rawBuf, 0, toReadFrames * header.bytesPerFrame)
                if (bytesRead <= 0) break
                val actualFrames = bytesRead / header.bytesPerFrame
                WavFileCodec.decodeRawToStereoFloat(
                    rawBuf,
                    actualFrames,
                    header.channels,
                    header.bitsPerSample,
                    stereoBuf
                )
                for (f in 0 until actualFrames) {
                    val bucket = ((frameIndex + f) / framesPerBucket).toInt().coerceIn(0, bucketCount - 1)
                    val amp = maxOf(abs(stereoBuf[f * 2]), abs(stereoBuf[f * 2 + 1]))
                    if (amp > peaks[bucket]) {
                        peaks[bucket] = amp
                    }
                }
                frameIndex += actualFrames
            }
        }
        return peaks.toList()
    }
}
