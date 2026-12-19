package com.netspeed.tester.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netspeed.tester.AppContainer
import com.netspeed.tester.data.HistoryEntity
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.data.ThemeMode
import com.netspeed.tester.network.NetworkState
import com.netspeed.tester.network.SpeedTestException
import com.netspeed.tester.network.TestPhase
import com.netspeed.tester.network.describeError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VmFactory(private val c: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(c) as T
        modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(c) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(c) as T
        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
    }
}

enum class TestStatus { IDLE, RUNNING, COMPLETED, FAILED, CANCELLED }

data class HomeUiState(
    val status: TestStatus = TestStatus.IDLE,
    val phase: TestPhase = TestPhase.IDLE,
    val liveBps: Double = 0.0,
    val avgBps: Double = 0.0,
    val progress: Float = 0f,
    val downloadBps: Double? = null,
    val downloadPeakBps: Double? = null,
    val uploadBps: Double? = null,
    val uploadPeakBps: Double? = null,
    val downloadSamples: List<Float> = emptyList(),
    val uploadSamples: List<Float> = emptyList(),
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val durationMs: Long? = null,
    val server: String? = null,
    val timestamp: Long? = null,
    val networkType: String? = null,
    val error: String? = null
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    val unit: StateFlow<SpeedUnit> =
        c.settings.unit.stateIn(viewModelScope, SharingStarted.Eagerly, SpeedUnit.MBPS)
    val network: StateFlow<NetworkState> =
        c.network.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), c.network.snapshot())

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun startTest() {
        if (job?.isActive == true) return // prevent simultaneous tests
        val net = c.network.snapshot()
        if (!net.connected) {
            _state.value = HomeUiState(
                status = TestStatus.FAILED,
                error = "No network connection. Connect to Wi-Fi or mobile data and try again."
            )
            return
        }
        _state.value = HomeUiState(status = TestStatus.RUNNING, phase = TestPhase.PING, networkType = net.type)
        job = viewModelScope.launch {
            try {
                val r = c.engine.run { u ->
                    _state.update { s ->
                        val live = u.liveBps.toFloat()
                        s.copy(
                            phase = u.phase,
                            liveBps = u.liveBps,
                            avgBps = u.avgBps,
                            progress = u.progress,
                            pingMs = u.pingMs ?: s.pingMs,
                            jitterMs = u.jitterMs ?: s.jitterMs,
                            downloadBps = u.downloadBps ?: s.downloadBps,
                            downloadPeakBps = u.downloadPeakBps ?: s.downloadPeakBps,
                            uploadBps = u.uploadBps ?: s.uploadBps,
                            uploadPeakBps = u.uploadPeakBps ?: s.uploadPeakBps,
                            downloadSamples = if (u.phase == TestPhase.DOWNLOAD && live > 0f)
                                (s.downloadSamples + live).takeLast(90) else s.downloadSamples,
                            uploadSamples = if (u.phase == TestPhase.UPLOAD && live > 0f)
                                (s.uploadSamples + live).takeLast(90) else s.uploadSamples
                        )
                    }
                }
                val now = System.currentTimeMillis()
                _state.update {
                    it.copy(
                        status = TestStatus.COMPLETED, phase = TestPhase.DONE, liveBps = 0.0, progress = 1f,
                        downloadBps = r.downloadBps, downloadPeakBps = r.downloadPeakBps,
                        uploadBps = r.uploadBps, uploadPeakBps = r.uploadPeakBps,
                        pingMs = r.pingMs, jitterMs = r.jitterMs, durationMs = r.durationMs,
                        server = r.serverName, timestamp = now, error = null
                    )
                }
                c.history.add(
                    HistoryEntity(
                        downloadBps = r.downloadBps, downloadPeakBps = r.downloadPeakBps,
                        uploadBps = r.uploadBps, uploadPeakBps = r.uploadPeakBps,
                        pingMs = r.pingMs, jitterMs = r.jitterMs, unit = unit.value.name,
                        timestamp = now, networkType = net.type, server = r.serverName,
                        durationMs = r.durationMs
                    )
                )
            } catch (e: CancellationException) {
                _state.update { it.copy(status = TestStatus.CANCELLED, liveBps = 0.0) }
                throw e
            } catch (e: SpeedTestException) {
                _state.update { it.copy(status = TestStatus.FAILED, liveBps = 0.0, error = e.message) }
            } catch (e: Exception) {
                _state.update { it.copy(status = TestStatus.FAILED, liveBps = 0.0, error = describeError(e)) }
            }
        }
    }

    fun cancelTest() {
        job?.cancel()
    }
}

class HistoryViewModel(private val c: AppContainer) : ViewModel() {
    val unit: StateFlow<SpeedUnit> =
        c.settings.unit.stateIn(viewModelScope, SharingStarted.Eagerly, SpeedUnit.MBPS)
    val items: StateFlow<List<HistoryEntity>?> =
        c.history.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun clear() {
        viewModelScope.launch { c.history.clear() }
    }
}

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val unit: StateFlow<SpeedUnit> =
        c.settings.unit.stateIn(viewModelScope, SharingStarted.Eagerly, SpeedUnit.MBPS)
    val theme: StateFlow<ThemeMode> =
        c.settings.theme.stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    fun setUnit(u: SpeedUnit) { viewModelScope.launch { c.settings.setUnit(u) } }
    fun setTheme(m: ThemeMode) { viewModelScope.launch { c.settings.setTheme(m) } }
    fun clearHistory() { viewModelScope.launch { c.history.clear() } }
}
