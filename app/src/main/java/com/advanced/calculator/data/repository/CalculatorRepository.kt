package com.advanced.calculator.data.repository

import com.advanced.calculator.data.local.CalculationHistoryDao
import com.advanced.calculator.data.local.CalculationHistoryEntity
import kotlinx.coroutines.flow.Flow

class CalculatorRepository(
    private val historyDao: CalculationHistoryDao
) {
    val historyFlow: Flow<List<CalculationHistoryEntity>> = historyDao.getAllHistory()

    suspend fun addHistory(
        expression: String,
        result: String,
        rawResult: Double,
        angleMode: String
    ) {
        historyDao.insertHistory(
            CalculationHistoryEntity(
                expression = expression,
                result = result,
                rawResult = rawResult,
                angleMode = angleMode
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) {
        historyDao.deleteById(id)
    }

    suspend fun clearAllHistory() {
        historyDao.clearAll()
    }
}
