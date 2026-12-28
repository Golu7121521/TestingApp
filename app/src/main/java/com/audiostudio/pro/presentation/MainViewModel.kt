package com.audiostudio.pro.presentation

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.audiostudio.pro.AppContainer
import com.audiostudio.pro.audio.WavFileCodec
import com.audiostudio.pro.domain.model.AppSettings
import com.audiostudio.pro.domain.model.AudioClip
import com.audiostudio.pro.domain.model.AudioMetadata
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.AudioTrackModel
import com.audiostudio.pro.domain.model.EffectChainConfig
import com.audiostudio.pro.domain.model.ExportConfig
import com.audiostudio.pro.domain.model.ExportResult
import com.audiostudio.pro.domain.model.RecordingItem
import com.audiostudio.pro.domain.model.TimeSelection
import com.audiostudio.pro.effects.AudioDspProcessor
import com.audiostudio.pro.effects.OfflineEffectOperation
import com.audiostudio.pro.recording.RecordingState
import com.audiostudio.pro.utils.StorageStats
import com.audiostudio.pro.utils.StorageUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class MainViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    val projects: StateFlow<List<AudioProject>> = container.projectRepository
        .observeProjectSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentFiles: StateFlow<List<AudioMetadata>> = container.projectRepository
        .observeRecentFiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = container.settingsDataStore
        .settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val isPlaying: StateFlow<Boolean> = container.multitrackPlayer.isPlaying
    val playheadMs: StateFlow<Long> = container.multitrackPlayer.positionMs

    val recordingState: StateFlow<RecordingState> = container.recorderEngine.state
    val recordingElapsedMs: StateFlow<Long> = container.recorderEngine.elapsedMs
    val recordingLevelDb: StateFlow<Float> = container.recorderEngine.levelDb
    val liveRecordingWaveform: StateFlow<List<Float>> = container.recorderEngine.liveWaveform

    private val _activeProject = MutableStateFlow<AudioProject?>(null)
    val activeProject: StateFlow<AudioProject?> = _activeProject.asStateFlow()

    private val _selectedTrackId = MutableStateFlow<String?>(null)
    val selectedTrackId: StateFlow<String?> = _selectedTrackId.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _selection = MutableStateFlow(TimeSelection())
    val selection: StateFlow<TimeSelection> = _selection.asStateFlow()

    private val _zoomLevel = MutableStateFlow(1.0f)
    val zoomLevel: StateFlow<Float> = _zoomLevel.asStateFlow()

    private val _effectConfig = MutableStateFlow(EffectChainConfig())
    val effectConfig: StateFlow<EffectChainConfig> = _effectConfig.asStateFlow()

    private val _exportConfig = MutableStateFlow(ExportConfig())
    val exportConfig: StateFlow<ExportConfig> = _exportConfig.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportProgress = MutableStateFlow(0f)
    val exportProgress: StateFlow<Float> = _exportProgress.asStateFlow()

    private val _lastExportResult = MutableStateFlow<ExportResult?>(null)
    val lastExportResult: StateFlow<ExportResult?> = _lastExportResult.asStateFlow()

    private val _savedRecordings = MutableStateFlow<List<RecordingItem>>(emptyList())
    val savedRecordings: StateFlow<List<RecordingItem>> = _savedRecordings.asStateFlow()

    private val _inspectedImport = MutableStateFlow<AudioMetadata?>(null)
    val inspectedImport: StateFlow<AudioMetadata?> = _inspectedImport.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _processingLabel = MutableStateFlow("")
    val processingLabel: StateFlow<String> = _processingLabel.asStateFlow()

    private val _processingProgress = MutableStateFlow(0f)
    val processingProgress: StateFlow<Float> = _processingProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _recoverableProjectId = MutableStateFlow<String?>(null)
    val recoverableProjectId: StateFlow<String?> = _recoverableProjectId.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _canUndo = MutableStateFlow(false)
    val canUndo: StateFlow<Boolean> = _canUndo.asStateFlow()

    private val _canRedo = MutableStateFlow(false)
    val canRedo: StateFlow<Boolean> = _canRedo.asStateFlow()

    private val _hasClipboard = MutableStateFlow(false)
    val hasClipboard: StateFlow<Boolean> = _hasClipboard.asStateFlow()

    private var autosaveJob: Job? = null
    private var exportJob: Job? = null

    init {
        refreshRecordings()
        refreshStorageStats()
        viewModelScope.launch {
            val recoverable = container.projectRepository.getRecoverableProjectId()
            _recoverableProjectId.value = recoverable
            val lastId = container.settingsDataStore.lastOpenProjectIdFlow.first()
            if (lastId != null) {
                openProject(lastId)
            }
        }
        startAutosaveLoop()
    }

    private fun startAutosaveLoop() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            while (isActive) {
                val cfg = settings.value
                delay((cfg.autosaveIntervalSeconds.coerceAtLeast(10)) * 1000L)
                if (cfg.autosaveEnabled) {
                    _activeProject.value?.let { proj ->
                        container.projectRepository.saveProject(proj, markDirty = false)
                    }
                }
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun postMessage(msg: String) {
        _statusMessage.value = msg
    }

    // --- Project Management ---

    fun createNewProject(name: String, onCreated: () -> Unit = {}) {
        viewModelScope.launch {
            val sr = settings.value.defaultSampleRate
            val created = container.projectRepository.createProject(name, sr)
            setActiveProjectInternal(created)
            _exportConfig.value = _exportConfig.value.copy(
                format = settings.value.defaultExportFormat,
                sampleRate = sr,
                bitrateKbps = settings.value.defaultBitrateKbps,
                fileName = created.name.replace(" ", "_")
            )
            postMessage("Created project \"${created.name}\"")
            onCreated()
        }
    }

    fun openProject(projectId: String, onOpened: () -> Unit = {}) {
        viewModelScope.launch {
            container.multitrackPlayer.stop()
            val loaded = container.projectRepository.loadProject(projectId)
            if (loaded != null) {
                setActiveProjectInternal(loaded)
                if (_recoverableProjectId.value == projectId) {
                    container.projectRepository.clearRecoveryFlag(projectId)
                    _recoverableProjectId.value = null
                }
                onOpened()
            } else {
                postMessage("Unable to open project.")
            }
        }
    }

    fun renameProject(projectId: String, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            container.projectRepository.renameProject(projectId, newName)
            if (_activeProject.value?.id == projectId) {
                _activeProject.value = _activeProject.value?.copy(name = newName.trim())
            }
            postMessage("Project renamed to \"$newName\"")
        }
    }

    fun duplicateProject(projectId: String) {
        viewModelScope.launch {
            val copy = container.projectRepository.duplicateProject(projectId)
            if (copy != null) postMessage("Duplicated project as \"${copy.name}\"")
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            if (_activeProject.value?.id == projectId) {
                container.multitrackPlayer.stop()
                _activeProject.value = null
                container.settingsDataStore.setLastOpenProjectId(null)
            }
            container.projectRepository.deleteProject(projectId)
            refreshStorageStats()
            postMessage("Project deleted.")
        }
    }

    fun saveActiveProjectNow() {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            container.projectRepository.saveProject(proj, markDirty = false)
            postMessage("Project saved.")
        }
    }

    private suspend fun setActiveProjectInternal(project: AudioProject) {
        container.timelineEngine.clearHistory()
        _activeProject.value = project
        _selectedTrackId.value = project.tracks.firstOrNull()?.id
        _selectedClipId.value = project.tracks.firstOrNull()?.clips?.firstOrNull()?.id
        _selection.value = TimeSelection()
        container.multitrackPlayer.updateProject(project)
        container.settingsDataStore.setLastOpenProjectId(project.id)
        syncHistoryFlags()
    }

    // --- Audio Import (SAF) ---

    fun inspectAudioUri(uri: Uri) {
        viewModelScope.launch {
            val meta = container.audioDecoder.inspectUri(uri)
            _inspectedImport.value = meta
        }
    }

    fun importAudioUriToEditor(uri: Uri, onImported: () -> Unit = {}) {
        viewModelScope.launch {
            _isProcessing.value = true
            _processingLabel.value = "Decoding audio file..."
            _processingProgress.value = 0f

            val decodeResult = container.audioDecoder.importAndDecodeToWav(uri) { p ->
                _processingProgress.value = p
            }
            if (decodeResult.isFailure) {
                _isProcessing.value = false
                postMessage("Import failed: ${decodeResult.exceptionOrNull()?.message ?: "Unsupported file"}")
                return@launch
            }

            val meta = decodeResult.getOrThrow()
            container.projectRepository.recordRecentFile(meta)
            addDecodedWavToActiveProject(File(meta.localWavPath), meta.fileName)
            _inspectedImport.value = null
            _isProcessing.value = false
            refreshStorageStats()
            postMessage("Imported ${meta.fileName}")
            onImported()
        }
    }

    fun importLocalWavToEditor(file: File, displayName: String, onImported: () -> Unit = {}) {
        viewModelScope.launch {
            if (!file.exists()) {
                postMessage("Audio file no longer exists.")
                return@launch
            }
            addDecodedWavToActiveProject(file, displayName)
            postMessage("Added \"$displayName\" to timeline.")
            onImported()
        }
    }

    private suspend fun addDecodedWavToActiveProject(wavFile: File, displayName: String) {
        val header = WavFileCodec.parseHeader(wavFile) ?: return
        val peaks = container.waveformGenerator.extractPeaks(wavFile, bucketCount = 180)

        var proj = _activeProject.value
        if (proj == null) {
            proj = container.projectRepository.createProject(
                displayName.substringBeforeLast('.').ifBlank { "New Studio Project" },
                header.sampleRate.coerceIn(22050, 48000)
            )
            setActiveProjectInternal(proj)
        }

        val trackId = _selectedTrackId.value ?: proj.tracks.first().id
        val track = proj.tracks.find { it.id == trackId } ?: proj.tracks.first()
        val insertPos = track.clips.maxOfOrNull { it.endPositionMs } ?: 0L

        val newClip = AudioClip(
            trackId = track.id,
            name = displayName.substringBeforeLast('.'),
            sourceFilePath = wavFile.absolutePath,
            startPositionMs = insertPos,
            trimStartMs = 0L,
            trimEndMs = header.durationMs,
            sourceDurationMs = header.durationMs,
            sampleRate = header.sampleRate,
            channels = header.channels,
            waveformPeaks = peaks
        )
        mutateProject { current ->
            current.copy(
                tracks = current.tracks.map { t ->
                    if (t.id == track.id) t.copy(clips = t.clips + newClip) else t
                }
            )
        }
        _selectedTrackId.value = track.id
        _selectedClipId.value = newClip.id
    }

    fun previewLocalFile(path: String) {
        val file = File(path)
        if (file.exists()) {
            container.multitrackPlayer.previewSingleWavFile(file)
        } else {
            postMessage("Audio file not found for preview.")
        }
    }

    // --- Transport & Timeline Editing ---

    fun togglePlayPause() {
        val proj = _activeProject.value ?: return
        if (isPlaying.value) {
            container.multitrackPlayer.pause()
        } else {
            container.multitrackPlayer.play(proj, _effectConfig.value, playheadMs.value)
        }
    }

    fun stopPlayback() = container.multitrackPlayer.stop()

    fun seekTo(ms: Long) = container.multitrackPlayer.seekTo(ms)

    fun zoomIn() {
        _zoomLevel.value = (_zoomLevel.value * 1.4f).coerceAtMost(8.0f)
    }

    fun zoomOut() {
        _zoomLevel.value = (_zoomLevel.value / 1.4f).coerceAtLeast(0.5f)
    }

    fun selectTrack(trackId: String) {
        _selectedTrackId.value = trackId
        val track = _activeProject.value?.tracks?.find { it.id == trackId }
        _selectedClipId.value = track?.clips?.firstOrNull()?.id
    }

    fun selectClip(trackId: String, clipId: String) {
        _selectedTrackId.value = trackId
        _selectedClipId.value = clipId
    }

    fun setSelectionStartToPlayhead() {
        val pos = playheadMs.value
        val end = _selection.value.endMs.coerceAtLeast(pos + 500L)
        _selection.value = TimeSelection(startMs = pos, endMs = end)
    }

    fun setSelectionEndToPlayhead() {
        val pos = playheadMs.value
        val start = _selection.value.startMs.coerceAtMost((pos - 100L).coerceAtLeast(0L))
        _selection.value = TimeSelection(startMs = start, endMs = pos)
    }

    fun clearSelection() {
        _selection.value = TimeSelection()
    }

    fun addNewTrack() {
        val colors = listOf(0xFF00E5FF, 0xFFFFAB40, 0xFF00E676, 0xFFB388FF, 0xFFFF5252)
        mutateProject { proj ->
            val nextIdx = proj.tracks.size
            val newTrack = AudioTrackModel(
                projectId = proj.id,
                name = "Track ${nextIdx + 1}",
                orderIndex = nextIdx,
                colorHex = colors[nextIdx % colors.size]
            )
            _selectedTrackId.value = newTrack.id
            proj.copy(tracks = proj.tracks + newTrack)
        }
    }

    fun renameTrack(trackId: String, newName: String) {
        if (newName.isBlank()) return
        mutateProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(name = newName.trim()) else it })
        }
    }

    fun toggleTrackMute(trackId: String) {
        mutateProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it })
        }
    }

    fun toggleTrackSolo(trackId: String) {
        mutateProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(isSolo = !it.isSolo) else it })
        }
    }

    fun updateTrackVolume(trackId: String, volume: Float) {
        mutateProject(recordHistory = false) { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(volume = volume.coerceIn(0f, 1.5f)) else it })
        }
    }

    fun updateTrackPan(trackId: String, pan: Float) {
        mutateProject(recordHistory = false) { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(pan = pan.coerceIn(-1f, 1f)) else it })
        }
    }

    fun cutSelection() {
        val trackId = _selectedTrackId.value ?: return
        if (!_selection.value.isValid) {
            postMessage("Set selection start and end first.")
            return
        }
        mutateProject { proj ->
            container.timelineEngine.cutSelection(proj, trackId, _selection.value)
        }
        _selection.value = TimeSelection()
        syncHistoryFlags()
        postMessage("Selection cut to clipboard.")
    }

    fun copySelection() {
        val proj = _activeProject.value ?: return
        val trackId = _selectedTrackId.value ?: return
        val ok = container.timelineEngine.copySelection(proj, trackId, _selection.value)
        syncHistoryFlags()
        postMessage(if (ok) "Copied to clipboard." else "No clip available to copy.")
    }

    fun pasteAtPlayhead() {
        val trackId = _selectedTrackId.value ?: return
        if (!container.timelineEngine.hasClipboard) {
            postMessage("Clipboard is empty.")
            return
        }
        mutateProject { proj ->
            container.timelineEngine.pasteAtPlayhead(proj, trackId, playheadMs.value)
        }
        postMessage("Pasted clip at playhead.")
    }

    fun deleteSelection() {
        val trackId = _selectedTrackId.value ?: return
        if (!_selection.value.isValid) {
            postMessage("Set a valid selection region first.")
            return
        }
        mutateProject { proj ->
            container.timelineEngine.deleteSelection(proj, trackId, _selection.value)
        }
        _selection.value = TimeSelection()
        postMessage("Deleted selection.")
    }

    fun splitAtPlayhead() {
        val trackId = _selectedTrackId.value ?: return
        mutateProject { proj ->
            container.timelineEngine.splitClipAtPlayhead(proj, trackId, playheadMs.value)
        }
        postMessage("Split clip at playhead.")
    }

    fun trimStartToPlayhead() {
        val trackId = _selectedTrackId.value ?: return
        mutateProject { proj ->
            container.timelineEngine.trimClipStartToPlayhead(proj, trackId, playheadMs.value)
        }
        postMessage("Trimmed clip start.")
    }

    fun trimEndToPlayhead() {
        val trackId = _selectedTrackId.value ?: return
        mutateProject { proj ->
            container.timelineEngine.trimClipEndToPlayhead(proj, trackId, playheadMs.value)
        }
        postMessage("Trimmed clip end.")
    }

    fun duplicateSelectedClip() {
        val trackId = _selectedTrackId.value ?: return
        val clipId = _selectedClipId.value ?: return
        mutateProject { proj ->
            container.timelineEngine.duplicateClip(proj, trackId, clipId)
        }
        postMessage("Clip duplicated.")
    }

    fun nudgeSelectedClip(deltaMs: Long) {
        val trackId = _selectedTrackId.value ?: return
        val clipId = _selectedClipId.value ?: return
        val clip = _activeProject.value?.tracks?.find { it.id == trackId }?.clips?.find { it.id == clipId } ?: return
        mutateProject { proj ->
            container.timelineEngine.repositionClip(proj, trackId, clipId, clip.startPositionMs + deltaMs)
        }
    }

    fun undo() {
        val current = _activeProject.value ?: return
        val prev = container.timelineEngine.undo(current) ?: return
        _activeProject.value = prev
        container.multitrackPlayer.updateProject(prev)
        syncHistoryFlags()
    }

    fun redo() {
        val current = _activeProject.value ?: return
        val next = container.timelineEngine.redo(current) ?: return
        _activeProject.value = next
        container.multitrackPlayer.updateProject(next)
        syncHistoryFlags()
    }

    private fun mutateProject(recordHistory: Boolean = true, transform: (AudioProject) -> AudioProject) {
        val current = _activeProject.value ?: return
        if (recordHistory) container.timelineEngine.recordSnapshot(current)
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        _activeProject.value = updated
        container.multitrackPlayer.updateProject(updated)
        syncHistoryFlags()
        viewModelScope.launch {
            container.projectRepository.saveProject(updated, markDirty = true)
        }
    }

    private fun syncHistoryFlags() {
        _canUndo.value = container.timelineEngine.canUndo
        _canRedo.value = container.timelineEngine.canRedo
        _hasClipboard.value = container.timelineEngine.hasClipboard
    }

    // --- Effects ---

    fun updateEffects(transform: (EffectChainConfig) -> EffectChainConfig) {
        val updated = transform(_effectConfig.value)
        _effectConfig.value = updated
        container.multitrackPlayer.updateEffects(updated)
    }

    fun resetEffects() {
        val fresh = EffectChainConfig()
        _effectConfig.value = fresh
        container.multitrackPlayer.updateEffects(fresh)
        postMessage("All real-time effects reset.")
    }

    fun applyOfflineEffectToSelectedClip(operation: OfflineEffectOperation) {
        val proj = _activeProject.value
        val trackId = _selectedTrackId.value
        val clipId = _selectedClipId.value
        val clip = proj?.tracks?.find { it.id == trackId }?.clips?.find { it.id == clipId }
            ?: proj?.tracks?.firstOrNull()?.clips?.firstOrNull()
        if (proj == null || clip == null) {
            postMessage("Open a project with an audio clip before applying offline effects.")
            return
        }

        viewModelScope.launch {
            _isProcessing.value = true
            _processingLabel.value = "Applying ${operation.label}..."
            _processingProgress.value = 0f

            val outDir = StorageUtils.getWorkspaceDir(getApplication(), "projects/processed")
            val outFile = File(outDir, "fx_${UUID.randomUUID()}.wav")

            val result = withContext(Dispatchers.IO) {
                AudioDspProcessor.processWavOffline(
                    inputWav = File(clip.sourceFilePath),
                    outputWav = outFile,
                    operation = operation,
                    config = _effectConfig.value,
                    onProgress = { _processingProgress.value = it }
                )
            }

            if (result.isSuccess) {
                val processedFile = result.getOrThrow()
                val header = WavFileCodec.parseHeader(processedFile)
                val peaks = container.waveformGenerator.extractPeaks(processedFile, 180)
                if (header != null) {
                    mutateProject { current ->
                        current.copy(
                            tracks = current.tracks.map { t ->
                                t.copy(
                                    clips = t.clips.map { c ->
                                        if (c.id == clip.id) {
                                            c.copy(
                                                sourceFilePath = processedFile.absolutePath,
                                                trimStartMs = 0L,
                                                trimEndMs = header.durationMs,
                                                sourceDurationMs = header.durationMs,
                                                sampleRate = header.sampleRate,
                                                channels = header.channels,
                                                waveformPeaks = peaks
                                            )
                                        } else c
                                    }
                                )
                            }
                        )
                    }
                }
                if (operation == OfflineEffectOperation.BAKE_REALTIME_CHAIN) {
                    resetEffects()
                }
                refreshStorageStats()
                postMessage("${operation.label} applied successfully.")
            } else {
                postMessage("Effect failed: ${result.exceptionOrNull()?.message ?: "Unknown error"}")
            }
            _isProcessing.value = false
        }
    }

    // --- Recording ---

    fun startRecording() {
        container.multitrackPlayer.stop()
        val ok = container.recorderEngine.startRecording(settings.value.defaultSampleRate)
        if (!ok) postMessage("Unable to initialize microphone hardware.")
    }

    fun pauseRecording() = container.recorderEngine.pauseRecording()

    fun resumeRecording() = container.recorderEngine.resumeRecording()

    fun stopRecording() {
        val saved = container.recorderEngine.stopRecording()
        if (saved != null) {
            refreshRecordings()
            refreshStorageStats()
            postMessage("Saved recording \"${saved.name}\"")
        }
    }

    fun renameRecording(item: RecordingItem, newName: String) {
        val renamed = container.recorderEngine.renameRecording(item, newName)
        if (renamed != null) {
            refreshRecordings()
            postMessage("Renamed recording to \"${renamed.name}\"")
        } else {
            postMessage("Could not rename recording.")
        }
    }

    fun refreshRecordings() {
        _savedRecordings.value = container.recorderEngine.listSavedRecordings()
    }

    // --- Export ---

    fun updateExportConfig(transform: (ExportConfig) -> ExportConfig) {
        _exportConfig.value = transform(_exportConfig.value)
    }

    fun startExport(destinationSafUri: Uri? = null) {
        val proj = _activeProject.value
        if (proj == null || proj.totalDurationMs <= 0L) {
            postMessage("No audio on the timeline to export.")
            return
        }
        container.multitrackPlayer.stop()
        _isExporting.value = true
        _exportProgress.value = 0f
        _lastExportResult.value = null

        exportJob = viewModelScope.launch {
            val res = container.audioExporter.exportProject(
                project = proj,
                effectConfig = _effectConfig.value,
                exportConfig = _exportConfig.value,
                destinationSafUri = destinationSafUri,
                onProgress = { _exportProgress.value = it }
            )
            _lastExportResult.value = res
            _isExporting.value = false
            refreshStorageStats()
            postMessage(if (res.success) "Export completed and validated." else (res.errorMessage ?: "Export failed."))
        }
    }

    fun cancelExport() {
        container.audioExporter.cancelExport()
        exportJob?.cancel()
        _isExporting.value = false
        postMessage("Export cancelled.")
    }

    // --- Settings & Storage ---

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            container.settingsDataStore.updateSettings(transform)
        }
    }

    fun refreshStorageStats() {
        viewModelScope.launch(Dispatchers.IO) {
            _storageStats.value = StorageUtils.calculateStorageStats(getApplication())
        }
    }

    fun clearTemporaryCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freed = StorageUtils.clearTemporaryCache(getApplication())
            _storageStats.value = StorageUtils.calculateStorageStats(getApplication())
            withContext(Dispatchers.Main) {
                postMessage("Cleared ${com.audiostudio.pro.utils.AudioTimeUtils.formatFileSize(freed)} of temporary cache.")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.multitrackPlayer.release()
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(application, container) as T
        }
    }
}
