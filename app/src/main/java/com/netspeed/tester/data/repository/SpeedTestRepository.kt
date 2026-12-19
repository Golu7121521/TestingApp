package com.netspeed.tester.data.repository

import com.netspeed.tester.data.local.SpeedTestDao
import com.netspeed.tester.data.local.SpeedTestResultEntity
import kotlinx.coroutines.flow.Flow

class SpeedTestRepository(private val dao: SpeedTestDao) {

    val historyFlow: Flow<List<SpeedTestResultEntity>> = dao.getAllResults()

    suspend fun saveResult(result: SpeedTestResultEntity) {
        dao.insertResult(result)
    }

    suspend fun clearHistory() {
        dao.clearAll()
    }
}
