package com.audiostudio.pro.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import com.audiostudio.pro.domain.model.AudioMetadata
import com.audiostudio.pro.utils.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.coroutines.coroutineContext

class AudioDecoder(private val context: Context) {

    suspend fun inspectUri(uri: Uri): AudioMetadata = withContext(Dispatchers.IO) {
        var displayName = "Imported_Audio"
        var fileSize = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
            }
        }

        val ext = displayName.substringAfterLast('.', "").uppercase().ifBlank { "AUDIO" }
        var sampleRate = 44100
        var channels = 2
        var durationMs = 0L

        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val audioTrackIndex = findAudioTrack(extractor)
            if (audioTrackIndex >= 0) {
                val format = extractor.getTrackFormat(audioTrackIndex)
                if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                }
                if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                }
                if (format.containsKey(MediaFormat.KEY_DURATION)) {
                    durationMs = format.getLong(MediaFormat.KEY_DURATION) / 1000L
                }
            }
        } catch (_: Exception) {
            // Fallback values will be refined during decoding
        } finally {
            extractor.release()
        }

        AudioMetadata(
            fileName = displayName,
            format = ext,
            durationMs = durationMs,
            sampleRate = sampleRate,
            channelCount = channels,
            fileSizeBytes = fileSize,
            sourceUri = uri.toString()
        )
    }

    suspend fun importAndDecodeToWav(
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<AudioMetadata> = withContext(Dispatchers.IO) {
        runCatching {
            val inspected = inspectUri(uri)
            val projectsDir = StorageUtils.getWorkspaceDir(context, "projects/sources")
            val destWav = File(projectsDir, "src_${UUID.randomUUID()}.wav")

            // Fast-path: if it's already a valid uncompressed WAV, copy directly
            if (inspected.format.equals("WAV", ignoreCase = true)) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destWav).use { output ->
                        input.copyTo(output, bufferSize = 32768)
                    }
                }
                val parsed = WavFileCodec.parseHeader(destWav)
                if (parsed != null && (parsed.bitsPerSample == 16 || parsed.bitsPerSample == 24)) {
                    onProgress(1f)
                    return@runCatching inspected.copy(
                        durationMs = parsed.durationMs,
                        sampleRate = parsed.sampleRate,
                        channelCount = parsed.channels,
                        localWavPath = destWav.absolutePath
                    )
                }
                destWav.delete()
            }

            // Decode MP3, AAC, M4A, FLAC, OGG, OPUS, or non-standard WAV via MediaExtractor + MediaCodec
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, uri, null)
                val trackIndex = findAudioTrack(extractor)
                require(trackIndex >= 0) { "No supported audio track found in file." }
                extractor.selectTrack(trackIndex)

                val inputFormat = extractor.getTrackFormat(trackIndex)
                val mime = inputFormat.getString(MediaFormat.KEY_MIME)
                    ?: error("Unsupported audio MIME type.")
                var outSampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else 44100
                var outChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                } else 2
                val totalDurationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                    inputFormat.getLong(MediaFormat.KEY_DURATION)
                } else 0L

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(inputFormat, null, null, 0)
                codec.start()

                var totalPcmBytes = 0L
                BufferedOutputStream(FileOutputStream(destWav), 32768).use { bos ->
                    bos.write(ByteArray(44)) // Placeholder WAV header

                    val bufferInfo = MediaCodec.BufferInfo()
                    var inputDone = false
                    var outputDone = false
                    val timeoutUs = 10_000L

                    while (!outputDone && coroutineContext.isActive) {
                        if (!inputDone) {
                            val inIdx = codec.dequeueInputBuffer(timeoutUs)
                            if (inIdx >= 0) {
                                val inputBuf = codec.getInputBuffer(inIdx)!!
                                val sampleSize = extractor.readSampleData(inputBuf, 0)
                                if (sampleSize < 0) {
                                    codec.queueInputBuffer(
                                        inIdx, 0, 0, 0L,
                                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                    )
                                    inputDone = true
                                } else {
                                    val pts = extractor.sampleTime
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                    extractor.advance()
                                    if (totalDurationUs > 0 && pts >= 0) {
                                        onProgress((pts.toFloat() / totalDurationUs).coerceIn(0f, 0.98f))
                                    }
                                }
                            }
                        }

                        val outIdx = codec.dequeueOutputBuffer(bufferInfo, timeoutUs)
                        when {
                            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                                val newFormat = codec.outputFormat
                                if (newFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                                    outSampleRate = newFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                                }
                                if (newFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                                    outChannels = newFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                                }
                            }
                            outIdx >= 0 -> {
                                val outBuf = codec.getOutputBuffer(outIdx)
                                if (outBuf != null && bufferInfo.size > 0) {
                                    val chunk = ByteArray(bufferInfo.size)
                                    outBuf.position(bufferInfo.offset)
                                    outBuf.get(chunk)
                                    bos.write(chunk)
                                    totalPcmBytes += chunk.size
                                }
                                codec.releaseOutputBuffer(outIdx, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    outputDone = true
                                }
                            }
                        }
                    }
                    bos.flush()
                }

                require(totalPcmBytes > 0) { "Decoded audio stream is empty or corrupted." }
                WavFileCodec.patchWavHeaderSizes(
                    destWav,
                    totalPcmBytes,
                    outSampleRate,
                    outChannels.coerceIn(1, 2),
                    16
                )
                val verified = WavFileCodec.parseHeader(destWav)
                    ?: error("Failed to validate decoded WAV file.")
                onProgress(1f)

                inspected.copy(
                    durationMs = verified.durationMs,
                    sampleRate = verified.sampleRate,
                    channelCount = verified.channels,
                    localWavPath = destWav.absolutePath
                )
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                extractor.release()
            }
        }
    }

    private fun findAudioTrack(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith("audio/")) return i
        }
        return -1
    }
}
