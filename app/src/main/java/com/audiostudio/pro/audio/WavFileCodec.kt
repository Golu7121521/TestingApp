package com.audiostudio.pro.audio

import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class WavHeaderInfo(
    val sampleRate: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val dataOffset: Long,
    val dataSizeBytes: Long
) {
    val bytesPerFrame: Int get() = (channels * (bitsPerSample / 8)).coerceAtLeast(1)
    val totalFrames: Long get() = dataSizeBytes / bytesPerFrame
    val durationMs: Long
        get() = if (sampleRate > 0) (totalFrames * 1000L) / sampleRate else 0L
}

object WavFileCodec {

    fun parseHeader(file: File): WavHeaderInfo? {
        if (!file.exists() || file.length() < 44) return null
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                val riff = ByteArray(12)
                raf.readFully(riff)
                if (String(riff, 0, 4) != "RIFF" || String(riff, 8, 4) != "WAVE") {
                    return null
                }

                var sampleRate = 44100
                var channels = 2
                var bitsPerSample = 16
                var dataOffset = -1L
                var dataSize = 0L

                val chunkHeader = ByteArray(8)
                while (raf.filePointer + 8 <= raf.length()) {
                    raf.readFully(chunkHeader)
                    val chunkId = String(chunkHeader, 0, 4)
                    val chunkSize = ByteBuffer.wrap(chunkHeader, 4, 4)
                        .order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL

                    when (chunkId) {
                        "fmt " -> {
                            val fmtBytes = ByteArray(chunkSize.coerceAtLeast(16).toInt())
                            raf.readFully(fmtBytes, 0, fmtBytes.size.coerceAtMost((raf.length() - raf.filePointer).toInt()))
                            val bb = ByteBuffer.wrap(fmtBytes).order(ByteOrder.LITTLE_ENDIAN)
                            bb.short // audioFormat
                            channels = bb.short.toInt().coerceIn(1, 2)
                            sampleRate = bb.int.coerceAtLeast(8000)
                            bb.int // byteRate
                            bb.short // blockAlign
                            bitsPerSample = bb.short.toInt().coerceIn(8, 32)
                        }
                        "data" -> {
                            dataOffset = raf.filePointer
                            dataSize = chunkSize.coerceAtMost(raf.length() - dataOffset)
                            break
                        }
                        else -> {
                            val skip = chunkSize + (chunkSize % 2)
                            raf.seek((raf.filePointer + skip).coerceAtMost(raf.length()))
                        }
                    }
                }
                if (dataOffset < 0) return null
                WavHeaderInfo(sampleRate, channels, bitsPerSample, dataOffset, dataSize)
            }
        }.getOrNull()
    }

    fun buildWavHeader(
        pcmDataBytes: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int = 16
    ): ByteArray {
        val byteRate = sampleRate * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val chunkSize = (36L + pcmDataBytes).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val subchunk2Size = pcmDataBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(chunkSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1) // PCM format
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(subchunk2Size)
        return header.array()
    }

    fun writeFloatSamplesToWav(
        outputFile: File,
        samples: FloatArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int = 16
    ) {
        val bytesPerSample = if (bitsPerSample == 24) 3 else 2
        val dataBytes = samples.size.toLong() * bytesPerSample
        outputFile.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(outputFile)).use { out ->
            out.write(buildWavHeader(dataBytes, sampleRate, channels, if (bitsPerSample == 24) 24 else 16))
            writeFloatBufferToStream(out, samples, samples.size, bitsPerSample)
        }
    }

    fun writeFloatBufferToStream(
        out: OutputStream,
        samples: FloatArray,
        count: Int,
        bitsPerSample: Int = 16
    ) {
        if (bitsPerSample == 24) {
            val buf = ByteArray(count * 3)
            var idx = 0
            for (i in 0 until count) {
                val clamped = samples[i].coerceIn(-1f, 1f)
                val v = (clamped * 8388607f).toInt()
                buf[idx++] = (v and 0xFF).toByte()
                buf[idx++] = ((v shr 8) and 0xFF).toByte()
                buf[idx++] = ((v shr 16) and 0xFF).toByte()
            }
            out.write(buf)
        } else {
            val buf = ByteArray(count * 2)
            var idx = 0
            for (i in 0 until count) {
                val clamped = samples[i].coerceIn(-1f, 1f)
                val s = (clamped * 32767f).toInt().coerceIn(-32768, 32767)
                buf[idx++] = (s and 0xFF).toByte()
                buf[idx++] = ((s shr 8) and 0xFF).toByte()
            }
            out.write(buf)
        }
    }

    fun readPcm16RangeAsFloatStereo(
        file: File,
        header: WavHeaderInfo,
        startFrame: Long,
        frameCount: Int
    ): FloatArray {
        val out = FloatArray(frameCount * 2)
        if (startFrame >= header.totalFrames || frameCount <= 0) return out
        val framesToRead = frameCount.toLong().coerceAtMost(header.totalFrames - startFrame).toInt()
        val byteOffset = header.dataOffset + startFrame * header.bytesPerFrame
        val byteCount = framesToRead * header.bytesPerFrame
        val raw = ByteArray(byteCount)

        RandomAccessFile(file, "r").use { raf ->
            raf.seek(byteOffset)
            val actuallyRead = raf.read(raw)
            if (actuallyRead <= 0) return out
            val readFrames = actuallyRead / header.bytesPerFrame
            decodeRawToStereoFloat(raw, readFrames, header.channels, header.bitsPerSample, out)
        }
        return out
    }

    fun decodeRawToStereoFloat(
        raw: ByteArray,
        frames: Int,
        channels: Int,
        bitsPerSample: Int,
        outStereo: FloatArray
    ) {
        var byteIdx = 0
        for (f in 0 until frames) {
            val left = readSample(raw, byteIdx, bitsPerSample)
            byteIdx += bitsPerSample / 8
            val right = if (channels >= 2) {
                val r = readSample(raw, byteIdx, bitsPerSample)
                byteIdx += bitsPerSample / 8
                r
            } else {
                left
            }
            outStereo[f * 2] = left
            outStereo[f * 2 + 1] = right
        }
    }

    private fun readSample(raw: ByteArray, offset: Int, bitsPerSample: Int): Float {
        if (offset + (bitsPerSample / 8) > raw.size) return 0f
        return when (bitsPerSample) {
            24 -> {
                val b0 = raw[offset].toInt() and 0xFF
                val b1 = raw[offset + 1].toInt() and 0xFF
                val b2 = raw[offset + 2].toInt()
                val v = b0 or (b1 shl 8) or (b2 shl 16)
                (v / 8388608f).coerceIn(-1f, 1f)
            }
            8 -> ((raw[offset].toInt() and 0xFF) - 128) / 128f
            else -> {
                val lo = raw[offset].toInt() and 0xFF
                val hi = raw[offset + 1].toInt()
                val s = (hi shl 8) or lo
                (s / 32768f).coerceIn(-1f, 1f)
            }
        }
    }

    fun patchWavHeaderSizes(file: File, totalPcmBytes: Long, sampleRate: Int, channels: Int, bitsPerSample: Int = 16) {
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(buildWavHeader(totalPcmBytes, sampleRate, channels, bitsPerSample))
        }
    }

    fun isValidWavFile(file: File): Boolean {
        val info = parseHeader(file) ?: return false
        return info.dataSizeBytes > 0 && info.sampleRate in 8000..192000 && info.channels in 1..2
    }

    fun copyFileChunked(source: File, destination: OutputStream) {
        FileInputStream(source).use { input ->
            val buf = ByteArray(16384)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                destination.write(buf, 0, n)
            }
        }
    }
}
