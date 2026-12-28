package com.audiostudio.pro.recording

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.audiostudio.pro.audio.WavFileCodec
import com.audiostudio.pro.domain.model.RecordingItem
import com.audiostudio.pro.utils.StorageUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

enum class RecordingState { IDLE, RECORDING, PAUSED }

class AudioRecorderEngine(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null
    private var audioRecord: AudioRecord? = null

    private val _state = MutableStateFlow(RecordingState.IDLE)
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _levelDb = MutableStateFlow(-60f)
    val levelDb: StateFlow<Float> = _levelDb.asStateFlow()

    private val _liveWaveform = MutableStateFlow<List<Float>>(emptyList())
    val liveWaveform: StateFlow<List<Float>> = _liveWaveform.asStateFlow()

    @Volatile
    private var isPaused = false

    private var activeFile: File? = null
    private var activeSampleRate: Int = 44100
    private var totalPcmBytesWritten: Long = 0L

    @SuppressLint("MissingPermission")
    fun startRecording(sampleRate: Int = 44100): Boolean {
        if (_state.value != RecordingState.IDLE) return false
        val recordingsDir = StorageUtils.getWorkspaceDir(context, "recordings")
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(recordingsDir, "Recording_$timestamp.wav")

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        audioRecord = recorder
        activeFile = outFile
        activeSampleRate = sampleRate
        totalPcmBytesWritten = 0L
        isPaused = false
        _elapsedMs.value = 0L
        _liveWaveform.value = emptyList()
        _state.value = RecordingState.RECORDING

        AudioProcessingService.start(context, "Recording Audio", "Capturing microphone input...", isMic = true)

        recordingJob = scope.launch {
            val shortBuf = ShortArray(2048)
            val byteBuf = ByteArray(shortBuf.size * 2)
            val waveAccumulator = ArrayList<Float>(120)

            BufferedOutputStream(FileOutputStream(outFile), 16384).use { bos ->
                bos.write(ByteArray(44)) // WAV header placeholder
                recorder.startRecording()

                while (isActive && _state.value != RecordingState.IDLE) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read <= 0) continue

                    if (isPaused) {
                        _levelDb.value = -60f
                        continue
                    }

                    var peak = 0f
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = shortBuf[i]
                        byteBuf[i * 2] = (s.toInt() and 0xFF).toByte()
                        byteBuf[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                        val norm = abs(s / 32768f)
                        if (norm > peak) peak = norm
                        sumSq += norm * norm
                    }
                    bos.write(byteBuf, 0, read * 2)
                    totalPcmBytesWritten += read * 2L

                    val rms = sqrt(sumSq / read).toFloat()
                    val db = if (rms <= 1e-5f) -60f else (20.0 * log10(rms.toDouble())).toFloat().coerceIn(-60f, 0f)
                    _levelDb.value = db

                    val framesWritten = totalPcmBytesWritten / 2L
                    _elapsedMs.value = (framesWritten * 1000L) / sampleRate

                    waveAccumulator.add(peak)
                    if (waveAccumulator.size > 140) {
                        waveAccumulator.removeAt(0)
                    }
                    _liveWaveform.value = waveAccumulator.toList()
                }
                bos.flush()
            }
        }
        return true
    }

    fun pauseRecording() {
        if (_state.value == RecordingState.RECORDING) {
            isPaused = true
            _state.value = RecordingState.PAUSED
        }
    }

    fun resumeRecording() {
        if (_state.value == RecordingState.PAUSED) {
            isPaused = false
            _state.value = RecordingState.RECORDING
        }
    }

    fun stopRecording(): RecordingItem? {
        if (_state.value == RecordingState.IDLE) return null
        _state.value = RecordingState.IDLE
        isPaused = false

        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        recordingJob?.cancel()
        recordingJob = null
        AudioProcessingService.stop(context)

        val file = activeFile ?: return null
        if (totalPcmBytesWritten <= 0L || !file.exists()) {
            file.delete()
            return null
        }

        WavFileCodec.patchWavHeaderSizes(
            file = file,
            totalPcmBytes = totalPcmBytesWritten,
            sampleRate = activeSampleRate,
            channels = 1,
            bitsPerSample = 16
        )
        val durationMs = ((totalPcmBytesWritten / 2L) * 1000L) / activeSampleRate
        _levelDb.value = -60f

        return RecordingItem(
            name = file.nameWithoutExtension,
            filePath = file.absolutePath,
            durationMs = durationMs,
            sampleRate = activeSampleRate,
            fileSizeBytes = file.length()
        )
    }

    fun listSavedRecordings(): List<RecordingItem> {
        val dir = StorageUtils.getWorkspaceDir(context, "recordings")
        return dir.listFiles { f -> f.extension.equals("wav", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?.mapNotNull { file ->
                val header = WavFileCodec.parseHeader(file) ?: return@mapNotNull null
                RecordingItem(
                    id = file.name,
                    name = file.nameWithoutExtension,
                    filePath = file.absolutePath,
                    durationMs = header.durationMs,
                    sampleRate = header.sampleRate,
                    fileSizeBytes = file.length(),
                    createdAt = file.lastModified()
                )
            } ?: emptyList()
    }

    fun renameRecording(item: RecordingItem, newName: String): RecordingItem? {
        val clean = newName.trim().replace(Regex("[^a-zA-Z0-9_\\- ]"), "")
        if (clean.isBlank()) return null
        val oldFile = File(item.filePath)
        val newFile = File(oldFile.parentFile, "$clean.wav")
        return if (oldFile.renameTo(newFile)) {
            item.copy(name = clean, filePath = newFile.absolutePath)
        } else null
    }
}
