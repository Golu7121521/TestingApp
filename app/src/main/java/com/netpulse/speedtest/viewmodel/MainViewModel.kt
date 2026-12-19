package com.netpulse.speedtest.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netpulse.speedtest.data.SpeedTestPhase
import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.data.ThemeMode
import com.netpulse.speedtest.domain.RunSpeedTestUseCase
import com.netpulse.speedtest.network.NetworkSnapshot
import com.netpulse.speedtest.network.SpeedTestEvent
import com.netpulse.speedtest.repository.SettingsRepository
import com.netpulse.speedtest.repository.SpeedTestRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppScreen(val title: String) {
    HOME("NetPulse"),
    HISTORY("Test History"),
    DETAILS("Test Details"),
    SETTINGS("Settings"),
    ABOUT("About"),
    PRIVACY("Privacy Policy")
}

sealed class NetPulseDialogState(
    val title: String,
    val message: String,
    val primaryLabel: String,
    val secondaryLabel: String? = null
) {
    data object ClearHistoryConfirm : NetPulseDialogState(
        title = "Clear Test History?",
        message = "This will permanently delete all saved speed test records stored on this device.",
        primaryLabel = "Clear All",
        secondaryLabel = "Cancel"
    )

    class NetworkError(title: String, message: String) : NetPulseDialogState(
        title = title,
        message = message,
        primaryLabel = "OK"
    )

    class TestFailure(title: String, message: String) : NetPulseDialogState(
        title = title,
        message = message,
        primaryLabel = "Dismiss"
    )

    class Info(title: String, message: String) : NetPulseDialogState(
        title = title,
        message = message,
        primaryLabel = "Got It"
    )
}

data class SpeedTestUiState(
    val phase: SpeedTestPhase = SpeedTestPhase.IDLE,
    val isTesting: Boolean = false,
    val liveSpeedMbps: Double = 0.0,
    val overallProgress: Float = 0f,
    val livePingMs: Double? = null,
    val liveJitterMs: Double? = null,
    val liveDownloadMbps: Double? = null,
    val liveUploadMbps: Double? = null,
    val latestCompletedResult: SpeedTestResult? = null
)

class MainViewModel(
    private val repository: SpeedTestRepository,
    private val settingsRepository: SettingsRepository,
    private val runSpeedTestUseCase: RunSpeedTestUseCase
) : ViewModel() {

    private val _currentScreen = MutableStateFlow(AppScreen.HOME)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _isDrawerOpen = MutableStateFlow(false)
    val isDrawerOpen: StateFlow<Boolean> = _isDrawerOpen.asStateFlow()

    private val _speedTestState = MutableStateFlow(SpeedTestUiState())
    val speedTestState: StateFlow<SpeedTestUiState> = _speedTestState.asStateFlow()

    private val _selectedTest = MutableStateFlow<SpeedTestResult?>(null)
    val selectedTest: StateFlow<SpeedTestResult?> = _selectedTest.asStateFlow()

    private val _dialogState = MutableStateFlow<NetPulseDialogState?>(null)
    val dialogState: StateFlow<NetPulseDialogState?> = _dialogState.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = settingsRepository.themeMode

    val history: StateFlow<List<SpeedTestResult>> = repository.observeHistory()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val networkSnapshot: StateFlow<NetworkSnapshot> = repository.observeNetwork()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = repository.currentNetwork()
        )

    private var activeTestJob: Job? = null

    init {
        viewModelScope.launch {
            val latest = repository.getLatestResult()
            if (latest != null) {
                _selectedTest.value = latest
                _speedTestState.update { state ->
                    if (state.latestCompletedResult == null) {
                        state.copy(latestCompletedResult = latest)
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun openDrawer() {
        _isDrawerOpen.value = true
    }

    fun closeDrawer() {
        _isDrawerOpen.value = false
    }

    fun navigateTo(screen: AppScreen) {
        _isDrawerOpen.value = false
        if (screen == AppScreen.DETAILS && _selectedTest.value == null) {
            _selectedTest.value = history.value.firstOrNull()
        }
        _currentScreen.value = screen
    }

    fun openTestDetails(result: SpeedTestResult) {
        _selectedTest.value = result
        _isDrawerOpen.value = false
        _currentScreen.value = AppScreen.DETAILS
    }

    fun handleBackPress(): Boolean {
        if (_isDrawerOpen.value) {
            _isDrawerOpen.value = false
            return true
        }
        if (_currentScreen.value != AppScreen.HOME) {
            _currentScreen.value = AppScreen.HOME
            return true
        }
        return false
    }

    fun startSpeedTest() {
        if (_speedTestState.value.isTesting) return

        activeTestJob?.cancel()
        activeTestJob = viewModelScope.launch {
            _speedTestState.update {
                it.copy(
                    phase = SpeedTestPhase.PING,
                    isTesting = true,
                    liveSpeedMbps = 0.0,
                    overallProgress = 0.02f,
                    livePingMs = null,
                    liveJitterMs = null,
                    liveDownloadMbps = null,
                    liveUploadMbps = null
                )
            }

            runSpeedTestUseCase().collect { event ->
                when (event) {
                    is SpeedTestEvent.Progress -> {
                        _speedTestState.update {
                            it.copy(
                                phase = event.phase,
                                isTesting = event.phase != SpeedTestPhase.COMPLETED,
                                liveSpeedMbps = event.liveSpeedMbps,
                                overallProgress = event.overallProgress,
                                livePingMs = event.pingMs ?: it.livePingMs,
                                liveJitterMs = event.jitterMs ?: it.liveJitterMs,
                                liveDownloadMbps = event.downloadMbps ?: it.liveDownloadMbps,
                                liveUploadMbps = event.uploadMbps ?: it.liveUploadMbps
                            )
                        }
                    }

                    is SpeedTestEvent.Completed -> {
                        _selectedTest.value = event.result
                        _speedTestState.update {
                            it.copy(
                                phase = SpeedTestPhase.COMPLETED,
                                isTesting = false,
                                liveSpeedMbps = event.result.downloadMbps ?: 0.0,
                                overallProgress = 1f,
                                livePingMs = event.result.pingMs,
                                liveJitterMs = event.result.jitterMs,
                                liveDownloadMbps = event.result.downloadMbps,
                                liveUploadMbps = event.result.uploadMbps,
                                latestCompletedResult = event.result
                            )
                        }
                    }

                    is SpeedTestEvent.Failed -> {
                        _speedTestState.update {
                            it.copy(
                                phase = SpeedTestPhase.ERROR,
                                isTesting = false,
                                liveSpeedMbps = 0.0,
                                overallProgress = 0f
                            )
                        }
                        _dialogState.value = if (event.isNetworkError) {
                            NetPulseDialogState.NetworkError(event.title, event.message)
                        } else {
                            NetPulseDialogState.TestFailure(event.title, event.message)
                        }
                    }
                }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        settingsRepository.setThemeMode(mode)
    }

    fun requestClearHistory() {
        if (history.value.isEmpty()) {
            _dialogState.value = NetPulseDialogState.Info(
                title = "History is Empty",
                message = "There are no saved speed test results to clear."
            )
        } else {
            _dialogState.value = NetPulseDialogState.ClearHistoryConfirm
        }
    }

    fun dismissDialog() {
        _dialogState.value = null
    }

    fun confirmDialog() {
        val current = _dialogState.value
        _dialogState.value = null
        if (current is NetPulseDialogState.ClearHistoryConfirm) {
            viewModelScope.launch {
                repository.clearHistory()
                _selectedTest.value = null
                _speedTestState.update { it.copy(latestCompletedResult = null) }
            }
        }
    }

    override fun onCleared() {
        activeTestJob?.cancel()
        super.onCleared()
    }
}

class MainViewModelFactory(
    private val repository: SpeedTestRepository,
    private val settingsRepository: SettingsRepository,
    private val runSpeedTestUseCase: RunSpeedTestUseCase
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, settingsRepository, runSpeedTestUseCase) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
