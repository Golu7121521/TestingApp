package com.premiumnotes.app.utilities

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val dateTimeFormat = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.ENGLISH)
    private val dateOnlyFormat = SimpleDateFormat("MMM dd, yyyy", Locale.ENGLISH)
    private val timeOnlyFormat = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
    private val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)

    fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))
    fun formatDate(millis: Long): String = dateOnlyFormat.format(Date(millis))
    fun formatTime(millis: Long): String = timeOnlyFormat.format(Date(millis))
    fun toDayKey(millis: Long): String = dayKeyFormat.format(Date(millis))

    fun toDayKey(year: Int, monthZeroBased: Int, dayOfMonth: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
        return dayKeyFormat.format(cal.time)
    }

    fun isOverdue(triggerAtMillis: Long, isCompleted: Boolean, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return !isCompleted && triggerAtMillis < nowMillis
    }
}
