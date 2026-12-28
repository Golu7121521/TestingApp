package com.audiostudio.pro.domain.model

import java.util.UUID

enum class StudioTheme(val displayName: String) {
    OBSIDIAN_DARK("Obsidian Dark"),
    MIDNIGHT_SLATE("Midnight Slate"),
    HIGH_CONTRAST("High-Contrast Studio")
}

enum class ExportFormat(
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val supportsBitDepth: Boolean,
    val supportsBitrate: Boolean
) {
    WAV("WAV (Lossless PCM)", "wav", "audio/wav", true, false),
    AAC_M4A("M4A (AAC Hardware Encoder)", "m4a", "audio/mp4", false, true)
}

data class AudioMetadata(
    val fileName: String,
    val format: String,
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
    val fileSizeBytes: Long,
    val sourceUri: String = "",
    val localWavPath: String = ""
)

data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String,
    val name: String,
    val sourceFilePath: String,
    val startPositionMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val sourceDurationMs: Long = 0L,
    val sampleRate: Int = 44100,
    val channels: Int = 2,
    val waveformPeaks: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)

    val endPositionMs: Long
        get() = startPositionMs + effectiveDurationMs
}

data class AudioTrackModel(
    val id: String = UUID.randomUUID().toString(),
    val projectId: String,
    val name: String,
    val orderIndex: Int = 0,
    val volume: Float = 1.0f,
    val pan: Float = 0.0f,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val colorHex: Long = 0xFF00E5FF,
    val clips: List<AudioClip> = emptyList()
)

data class AudioProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val sampleRate: Int = 44100,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val tracks: List<AudioTrackModel> = emptyList()
) {
    val totalDurationMs: Long
        get() = tracks.flatMap { it.clips }.maxOfOrNull { it.endPositionMs } ?: 0L
}

data class TimeSelection(
    val startMs: Long = 0L,
    val endMs: Long = 0L
) {
    val isValid: Boolean get() = endMs > startMs
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

data class EffectChainConfig(
    // Real-time + Offline capable
    val volumeDb: Float = 0f,
    val eq60HzDb: Float = 0f,
    val eq230HzDb: Float = 0f,
    val eq910HzDb: Float = 0f,
    val eq3600HzDb: Float = 0f,
    val eq14000HzDb: Float = 0f,
    val bassBoostDb: Float = 0f,
    val trebleDb: Float = 0f,
    val reverbWet: Float = 0f,
    val reverbRoomSize: Float = 0.5f,
    val echoWet: Float = 0f,
    val echoDelayMs: Float = 250f,
    val echoFeedback: Float = 0.35f,
    val compressorEnabled: Boolean = false,
    val compressorThresholdDb: Float = -18f,
    val compressorRatio: Float = 4f,
    val compressorMakeupDb: Float = 2f,
    val limiterEnabled: Boolean = false,
    val limiterCeilingDb: Float = -1f,
    val channelBalance: Float = 0f,
    val playbackSpeed: Float = 1.0f,

    // Offline processing parameters
    val normalizeTargetDb: Float = -1.0f,
    val fadeInMs: Long = 1000L,
    val fadeOutMs: Long = 1000L,
    val noiseReductionStrength: Float = 0.4f,
    val noiseFloorDb: Float = -42f,
    val pitchSemitones: Float = 0f
)

data class ExportConfig(
    val format: ExportFormat = ExportFormat.WAV,
    val sampleRate: Int = 44100,
    val bitDepth: Int = 16,
    val channels: Int = 2,
    val bitrateKbps: Int = 192,
    val fileName: String = "AudioStudio_Mixdown"
)

data class ExportResult(
    val success: Boolean,
    val outputFilePath: String? = null,
    val outputUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

data class RecordingItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val filePath: String,
    val durationMs: Long,
    val sampleRate: Int,
    val fileSizeBytes: Long,
    val createdAt: Long = System.currentTimeMillis()
)

data class AppSettings(
    val theme: StudioTheme = StudioTheme.OBSIDIAN_DARK,
    val defaultExportFormat: ExportFormat = ExportFormat.WAV,
    val defaultSampleRate: Int = 44100,
    val defaultBitrateKbps: Int = 192,
    val lowLatencyPlayback: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val autosaveIntervalSeconds: Int = 30
)
