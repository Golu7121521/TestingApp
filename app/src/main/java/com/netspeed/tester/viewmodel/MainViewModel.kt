package com.netspeed.tester.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.netspeed.tester.data.local.SpeedTestDatabase
import com.netspeed.tester.data.local.SpeedTestResultEntity
import com.netspeed.tester.data.preferences.UserPreferencesRepository
import com.netspeed.tester.data.repository.SpeedTestRepository
import com.netspeed.tester.engine.NetworkMonitor
import com.netspeed.tester.engine.SpeedTestEngine
import com.netspeed.tester.model.NetworkStatus
import com.netspeed.tester.model.SpeedTestUiState
import com.netspeed.tester.model.SpeedUnit
import com.netspeed.tester.model.TestPhase
import com.netspeed.tester.model.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = UserPreferencesRepository(application)
    private val database = SpeedTestDatabase.getInstance(application)
    private val historyRepository = SpeedTestRepository(database.speedTestDao())
    private val networkMonitor = NetworkMonitor(application)
    private val speedTestEngine = SpeedTestEngine()

    val speedUnit: StateFlow<SpeedUnit> = preferencesRepository.speedUnitFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SpeedUnit.DEFAULT)

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val networkStatus: StateFlow<NetworkStatus> = networkMonitor.observeNetworkStatus()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NetworkStatus())

    val historyList: StateFlow<List<SpeedTestResultEntity>> = historyRepository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _uiState = MutableStateFlow(SpeedTestUiState())
    val uiState: StateFlow<SpeedTestUiState> = _uiState.asStateFlow()

    private var activeTestJob: Job? = null

    fun setSpeedUnit(unit: SpeedUnit) {
        viewModelScope.launch {
            preferencesRepository.setSpeedUnit(unit)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyRepository.clearHistory()
        }
    }

    fun startSpeedTest() {
        if (activeTestJob?.isActive == true) return

        val currentNet = networkStatus.value
        if (!currentNet.isConnected || !currentNet.hasInternet) {
            _uiState.update {
                it.copy(
                    phase = TestPhase.ERROR,
                    progress = 0f,
                    currentLiveBytesPerSec = 0.0,
                    liveSamplesBytesPerSec = emptyList(),
                    errorMessage = "No internet connection available. Check Wi-Fi or Mobile Data and retry."
                )
            }
            return
        }

        val startTimeMillis = System.currentTimeMillis()
        val capturedNetworkType = currentNet.connectionType

        activeTestJob = viewModelScope.launch {
            _uiState.update {
                SpeedTestUiState(
                    phase = TestPhase.PING,
                    progress = 0.02f,
                    serverName = speedTestEngine.config.serverName,
                    lastTestNetworkType = capturedNetworkType,
                    liveSamplesBytesPerSec = emptyList(),
                    errorMessage = null
                )
            }

            try {
                // 1. HTTP Latency & Jitter (0% -> 15%)
                val pingResult = speedTestEngine.measureHttpLatency { sampleProgress, latestPing ->
                    _uiState.update {
                        it.copy(
                            phase = TestPhase.PING,
                            pingMs = latestPing,
                            progress = (sampleProgress * 0.15f).coerceIn(0f, 0.15f)
                        )
                    }
                }

                _uiState.update {
                    it.copy(
                        pingMs = pingResult.averagePingMs,
                        jitterMs = pingResult.jitterMs,
                        phase = TestPhase.DOWNLOAD,
                        progress = 0.15f,
                        liveSamplesBytesPerSec = emptyList()
                    )
                }

                // 2. Download Speed (15% -> 60%)
                val downloadBps = speedTestEngine.measureDownloadSpeed { liveBps, dlProgress ->
                    _uiState.update { state ->
                        state.copy(
                            phase = TestPhase.DOWNLOAD,
                            currentLiveBytesPerSec = liveBps,
                            downloadBytesPerSec = liveBps,
                            liveSamplesBytesPerSec = (state.liveSamplesBytesPerSec + liveBps).takeLast(32),
                            progress = 0.15f + (dlProgress * 0.45f)
                        )
                    }
                }

                _uiState.update {
                    it.copy(
                        downloadBytesPerSec = downloadBps,
                        currentLiveBytesPerSec = 0.0,
                        phase = TestPhase.UPLOAD,
                        progress = 0.60f,
                        liveSamplesBytesPerSec = emptyList()
                    )
                }

                // 3. Upload Speed (60% -> 100%)
                val uploadBps = speedTestEngine.measureUploadSpeed { liveBps, ulProgress ->
                    _uiState.update { state ->
                        state.copy(
                            phase = TestPhase.UPLOAD,
                            currentLiveBytesPerSec = liveBps,
                            uploadBytesPerSec = liveBps,
                            liveSamplesBytesPerSec = (state.liveSamplesBytesPerSec + liveBps).takeLast(32),
                            progress = 0.60f + (ulProgress * 0.40f)
                        )
                    }
                }

                val endTimeMillis = System.currentTimeMillis()
                val durationMs = (endTimeMillis - startTimeMillis).coerceAtLeast(1L)

                _uiState.update {
                    it.copy(
                        phase = TestPhase.COMPLETED,
                        progress = 1f,
                        currentLiveBytesPerSec = downloadBps,
                        downloadBytesPerSec = downloadBps,
                        uploadBytesPerSec = uploadBps,
                        pingMs = pingResult.averagePingMs,
                        jitterMs = pingResult.jitterMs,
                        testDurationMs = durationMs,
                        lastTestTimestamp = endTimeMillis,
                        lastTestNetworkType = capturedNetworkType,
                        errorMessage = null
                    )
                }

                historyRepository.saveResult(
                    SpeedTestResultEntity(
                        downloadBytesPerSec = downloadBps,
                        uploadBytesPerSec = uploadBps,
                        pingMs = pingResult.averagePingMs,
                        jitterMs = pingResult.jitterMs,
                        selectedUnit = speedUnit.value.label,
                        timestampMillis = endTimeMillis,
                        networkType = capturedNetworkType,
                        serverName = speedTestEngine.config.serverName,
                        durationMs = durationMs
                    )
                )
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        phase = TestPhase.IDLE,
                        progress = 0f,
                        currentLiveBytesPerSec = 0.0,
                        liveSamplesBytesPerSec = emptyList(),
                        errorMessage = null
                    )
                }
            } catch (e: IOException) {
                _uiState.update {
                    it.copy(
                        phase = TestPhase.ERROR,
                        progress = 0f,
                        currentLiveBytesPerSec = 0.0,
                        errorMessage = "Network error: ${e.message ?: "Connection interrupted or server unreachable."}"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        phase = TestPhase.ERROR,
                        progress = 0f,
                        currentLiveBytesPerSec = 0.0,
                        errorMessage = "Speed test failed: ${e.message ?: "Unexpected error."}"
                    )
                }
            }
        }
    }

    fun cancelSpeedTest() {
        speedTestEngine.cancelActiveRequests()
        activeTestJob?.cancel()
        activeTestJob = null
        _uiState.update {
            it.copy(
                phase = TestPhase.IDLE,
                progress = 0f,
                currentLiveBytesPerSec = 0.0,
                liveSamplesBytesPerSec = emptyList(),
                errorMessage = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        speedTestEngine.cancelActiveRequests()
    }
}
