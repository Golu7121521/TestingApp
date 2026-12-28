package com.audiostudio.pro.export

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import com.audiostudio.pro.audio.TimelineEditorEngine
import com.audiostudio.pro.audio.WavFileCodec
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.EffectChainConfig
import com.audiostudio.pro.domain.model.ExportConfig
import com.audiostudio.pro.domain.model.ExportFormat
import com.audiostudio.pro.domain.model.ExportResult
import com.audiostudio.pro.recording.AudioProcessingService
import com.audiostudio.pro.utils.AudioTimeUtils
import com.audiostudio.pro.utils.NotificationHelper
import com.audiostudio.pro.utils.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean

class AudioExporter(
    private val context: Context,
    private val timelineEngine: TimelineEditorEngine
) {
    private val cancelled = AtomicBoolean(false)

    fun cancelExport() {
        cancelled.set(true)
    }

    suspend fun exportProject(
        project: AudioProject,
        effectConfig: EffectChainConfig,
        exportConfig: ExportConfig,
        destinationSafUri: Uri? = null,
        onProgress: (Float) -> Unit
    ): ExportResult = withContext(Dispatchers.IO) {
        cancelled.set(false)
        AudioProcessingService.start(context, "Exporting Audio", "Rendering ${exportConfig.fileName}...")
        try {
            val exportsDir = StorageUtils.getWorkspaceDir(context, "exports")
            val safeName = exportConfig.fileName
                .trim()
                .replace(Regex("[^a-zA-Z0-9_\\- ]"), "_")
                .ifBlank { "AudioStudio_Mixdown" }

            val intermediateWav = File(context.cacheDir, "mixdown_temp_${System.currentTimeMillis()}.wav")
            val finalLocalFile = File(exportsDir, "$safeName.${exportConfig.format.extension}")

            val mixResult = timelineEngine.renderProjectMixdownToWav(
                project = project,
                effectConfig = effectConfig,
                outputWav = if (exportConfig.format == ExportFormat.WAV) finalLocalFile else intermediateWav,
                targetSampleRate = exportConfig.sampleRate,
                targetChannels = exportConfig.channels,
                targetBitDepth = if (exportConfig.format == ExportFormat.WAV) exportConfig.bitDepth else 16,
                isCancelled = { cancelled.get() },
                onProgress = { p ->
                    val weight = if (exportConfig.format == ExportFormat.WAV) 0.90f else 0.55f
                    onProgress(p * weight)
                }
            )
            if (mixResult.isFailure) {
                intermediateWav.delete()
                return@withContext ExportResult(
                    success = false,
                    errorMessage = mixResult.exceptionOrNull()?.message ?: "Mixdown failed."
                )
            }

            if (exportConfig.format == ExportFormat.AAC_M4A) {
                encodeWavToAacM4a(
                    wavFile = intermediateWav,
                    outputM4a = finalLocalFile,
                    bitrateKbps = exportConfig.bitrateKbps,
                    onProgress = { p -> onProgress(0.55f + p * 0.35f) }
                )
                intermediateWav.delete()
            }

            // Validate output file before reporting success
            val validationError = validateExportedFile(finalLocalFile, exportConfig.format)
            if (validationError != null) {
                finalLocalFile.delete()
                return@withContext ExportResult(success = false, errorMessage = validationError)
            }

            // If user selected a Storage Access Framework destination, stream the validated file there
            if (destinationSafUri != null) {
                context.contentResolver.openOutputStream(destinationSafUri)?.use { out ->
                    WavFileCodec.copyFileChunked(finalLocalFile, out)
                } ?: return@withContext ExportResult(
                    success = false,
                    errorMessage = "Unable to write to the selected destination."
                )
            }

            onProgress(1f)
            NotificationHelper.showExportComplete(
                context,
                finalLocalFile.name,
                AudioTimeUtils.formatFileSize(finalLocalFile.length())
            )

            ExportResult(
                success = true,
                outputFilePath = finalLocalFile.absolutePath,
                outputUri = destinationSafUri?.toString(),
                fileSizeBytes = finalLocalFile.length(),
                durationMs = project.totalDurationMs
            )
        } catch (e: Exception) {
            ExportResult(
                success = false,
                errorMessage = e.message ?: "Unexpected export failure."
            )
        } finally {
            AudioProcessingService.stop(context)
        }
    }

    private fun encodeWavToAacM4a(
        wavFile: File,
        outputM4a: File,
        bitrateKbps: Int,
        onProgress: (Float) -> Unit
    ) {
        val header = WavFileCodec.parseHeader(wavFile) ?: error("Invalid intermediate WAV for AAC encoding.")
        val mime = MediaFormat.MIMETYPE_AUDIO_AAC
        val format = MediaFormat.createAudioFormat(mime, header.sampleRate, header.channels).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrateKbps * 1000)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
        }

        val codec = MediaCodec.createEncoderByType(mime)
        val muxer = MediaMuxer(outputM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var trackIndex = -1

        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            FileInputStream(wavFile).use { fis ->
                fis.skip(header.dataOffset)
                val readChunk = ByteArray(8192)
                val bufferInfo = MediaCodec.BufferInfo()
                var totalBytesRead = 0L
                var inputDone = false
                var outputDone = false
                val bytesPerSecond = header.sampleRate * header.bytesPerFrame

                while (!outputDone) {
                    if (cancelled.get()) error("Export cancelled by user.")

                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)!!
                            val maxRead = minOf(readChunk.size, inBuf.capacity())
                            val n = fis.read(readChunk, 0, maxRead)
                            if (n <= 0) {
                                codec.queueInputBuffer(
                                    inIdx, 0, 0, 0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val ptsUs = (totalBytesRead * 1_000_000L) / bytesPerSecond
                                inBuf.clear()
                                inBuf.put(readChunk, 0, n)
                                codec.queueInputBuffer(inIdx, 0, n, ptsUs, 0)
                                totalBytesRead += n
                                onProgress((totalBytesRead.toFloat() / header.dataSizeBytes.coerceAtLeast(1L)).coerceIn(0f, 0.98f))
                            }
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                muxerStarted
                            ) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            }
        } finally {
            runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxerStarted) runCatching { muxer.stop() }
            runCatching { muxer.release() }
        }
    }

    companion object {
        fun validateExportedFile(file: File, format: ExportFormat): String? {
            if (!file.exists()) return "Exported file was not created."
            if (file.length() < 44L) return "Exported file is empty or incomplete."
            return when (format) {
                ExportFormat.WAV -> {
                    if (!WavFileCodec.isValidWavFile(file)) {
                        "Generated WAV header validation failed."
                    } else null
                }
                ExportFormat.AAC_M4A -> {
                    if (file.length() < 256L) {
                        "Generated M4A container is too small to be valid."
                    } else null
                }
            }
        }
    }
}
