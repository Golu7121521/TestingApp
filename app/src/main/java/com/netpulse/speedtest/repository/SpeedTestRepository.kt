package com.netpulse.speedtest.repository

import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.database.SpeedTestDao
import com.netpulse.speedtest.database.toDomain
import com.netpulse.speedtest.database.toEntity
import com.netpulse.speedtest.network.NetworkMonitor
import com.netpulse.speedtest.network.NetworkSnapshot
import com.netpulse.speedtest.network.SpeedTestEngine
import com.netpulse.speedtest.network.SpeedTestEvent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SpeedTestRepository(
    private val dao: SpeedTestDao,
    private val engine: SpeedTestEngine,
    private val networkMonitor: NetworkMonitor
) {
    fun observeHistory(): Flow<List<SpeedTestResult>> {
        return dao.observeAllResults().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    fun observeNetwork(): Flow<NetworkSnapshot> = networkMonitor.observeNetwork()

    fun currentNetwork(): NetworkSnapshot = networkMonitor.currentSnapshot()

    fun runSpeedTest(networkType: String): Flow<SpeedTestEvent> {
        return engine.runTest(networkType)
    }

    fun mapTestError(throwable: Throwable): SpeedTestEvent.Failed {
        return engine.mapError(throwable)
    }

    suspend fun saveResult(result: SpeedTestResult): Long {
        return dao.insertResult(result.toEntity())
    }

    suspend fun getResultById(id: Long): SpeedTestResult? {
        return dao.getResultById(id)?.toDomain()
    }

    suspend fun getLatestResult(): SpeedTestResult? {
        return dao.getLatestResult()?.toDomain()
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }
}
