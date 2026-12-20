package com.netspeed.tester.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.netspeed.tester.AppContainer
import com.netspeed.tester.data.AppSettings
import com.netspeed.tester.data.HistoryEntity
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.data.ThemeMode
import com.netspeed.tester.network.NetworkState
import com.netspeed.tester.network.SpeedTestException
import com.netspeed.tester.network.TestMode
import com.netspeed.tester.network.TestParams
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
    val livePeakBps: Double = 0.0,
    val progress: Float = 0f,
    val downloadBps: Double? = null,
    val downloadPeakBps: Double? = null,
    val uploadBps: Double? = null,
    val uploadPeakBps: Double? = null,
    val downloadBytes: Long = 0L,
    val uploadBytes: Long = 0L,
    val downloadSamples: List<Float> = emptyList(),
    val uploadSamples: List<Float> = emptyList(),
    val pingMs: Double? = null,
    val jitterMs: Double? = null,
    val durationMs: Long? = null,
    val server: String? = null,
    val timestamp: Long? = null,
    val networkType: String? = null,
    val error: String? = null,
    val note: String? = null
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val network: StateFlow<NetworkState> =
        c.network.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), c.network.snapshot())

    private val _mode = MutableStateFlow(TestMode.FULL)
    val mode: StateFlow<TestMode> = _mode.asStateFlow()

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun setServer(id: String) {
        if (job?.isActive == true) return
        viewModelScope.launch { c.settings.setServer(id) }
    }

    fun setMode(m: TestMode) {
        if (job?.isActive == true) return
        _mode.value = m
    }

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
        val s = settings.value
        val params = TestParams(_mode.value, s.durationSec * 1000L, s.connections, s.serverId)
        _state.value = HomeUiState(status = TestStatus.RUNNING, phase = TestPhase.PING, networkType = net.type)
        job = viewModelScope.launch {
            try {
                val r = c.engine.run(params) { u ->
                    _state.update { st ->
                        val live = u.liveBps.toFloat()
                        st.copy(
                            phase = u.phase,
                            liveBps = u.liveBps,
                            avgBps = u.avgBps,
                            livePeakBps = if (u.phase != st.phase) u.liveBps else maxOf(st.livePeakBps, u.liveBps),
                            progress = u.progress,
                            note = u.note,
                            server = u.serverName ?: st.server,
                            pingMs = u.pingMs ?: st.pingMs,
                            jitterMs = u.jitterMs ?: st.jitterMs,
                            downloadBps = u.downloadBps ?: st.downloadBps,
                            downloadPeakBps = u.downloadPeakBps ?: st.downloadPeakBps,
                            uploadBps = u.uploadBps ?: st.uploadBps,
                            uploadPeakBps = u.uploadPeakBps ?: st.uploadPeakBps,
                            downloadSamples = if (u.phase == TestPhase.DOWNLOAD && live > 0f)
                                (st.downloadSamples + live).takeLast(90) else st.downloadSamples,
                            uploadSamples = if (u.phase == TestPhase.UPLOAD && live > 0f)
                                (st.uploadSamples + live).takeLast(90) else st.uploadSamples
                        )
                    }
                }
                val now = System.currentTimeMillis()
                _state.update {
                    it.copy(
                        status = TestStatus.COMPLETED, phase = TestPhase.DONE, liveBps = 0.0, progress = 1f,
                        downloadBps = r.downloadBps, downloadPeakBps = r.downloadPeakBps,
                        uploadBps = r.uploadBps, uploadPeakBps = r.uploadPeakBps,
                        downloadBytes = r.downloadBytes, uploadBytes = r.uploadBytes,
                        pingMs = r.pingMs, jitterMs = r.jitterMs, durationMs = r.durationMs,
                        server = r.serverName, timestamp = now, error = null
                    )
                }
                c.history.add(
                    HistoryEntity(
                        downloadBps = r.downloadBps, downloadPeakBps = r.downloadPeakBps,
                        uploadBps = r.uploadBps, uploadPeakBps = r.uploadPeakBps,
                        pingMs = r.pingMs, jitterMs = r.jitterMs,
                        downloadBytes = r.downloadBytes, uploadBytes = r.uploadBytes,
                        mode = params.mode.name, unit = s.unit.name,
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
    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val items: StateFlow<List<HistoryEntity>?> =
        c.history.items.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun delete(id: Long) { viewModelScope.launch { c.history.delete(id) } }
    fun clear() { viewModelScope.launch { c.history.clear() } }
}

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun setUnit(u: SpeedUnit) { viewModelScope.launch { c.settings.setUnit(u) } }
    fun setTheme(m: ThemeMode) { viewModelScope.launch { c.settings.setTheme(m) } }
    fun setDuration(sec: Int) { viewModelScope.launch { c.settings.setDuration(sec) } }
    fun setConnections(n: Int) { viewModelScope.launch { c.settings.setConnections(n) } }
    fun setServer(id: String) { viewModelScope.launch { c.settings.setServer(id) } }
    fun setOnboardingDone(v: Boolean) { viewModelScope.launch { c.settings.setOnboardingDone(v) } }
    fun setKeepScreenOn(v: Boolean) { viewModelScope.launch { c.settings.setKeepScreenOn(v) } }
    fun setWarnMobile(v: Boolean) { viewModelScope.launch { c.settings.setWarnMobile(v) } }
    fun setHaptic(v: Boolean) { viewModelScope.launch { c.settings.setHaptic(v) } }
    fun clearHistory() { viewModelScope.launch { c.history.clear() } }
}
