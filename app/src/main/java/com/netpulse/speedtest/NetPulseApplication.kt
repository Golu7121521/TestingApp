package com.netpulse.speedtest

import android.app.Application
import com.netpulse.speedtest.database.NetPulseDatabase
import com.netpulse.speedtest.domain.RunSpeedTestUseCase
import com.netpulse.speedtest.network.NetworkMonitor
import com.netpulse.speedtest.network.SpeedTestEngine
import com.netpulse.speedtest.repository.SettingsRepository
import com.netpulse.speedtest.repository.SpeedTestRepository

class AppContainer(application: Application) {
    private val database: NetPulseDatabase = NetPulseDatabase.create(application)
    private val speedTestEngine: SpeedTestEngine = SpeedTestEngine()
    private val networkMonitor: NetworkMonitor = NetworkMonitor(application)

    val speedTestRepository: SpeedTestRepository = SpeedTestRepository(
        dao = database.speedTestDao(),
        engine = speedTestEngine,
        networkMonitor = networkMonitor
    )

    val settingsRepository: SettingsRepository = SettingsRepository(application)

    val runSpeedTestUseCase: RunSpeedTestUseCase = RunSpeedTestUseCase(speedTestRepository)
}

class NetPulseApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
