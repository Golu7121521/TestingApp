package com.advanced.calculator.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "calculation_history")
data class CalculationHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val expression: String,
    val result: String,
    val rawResult: Double,
    val angleMode: String,
    val timestamp: Long = System.currentTimeMillis()
)
