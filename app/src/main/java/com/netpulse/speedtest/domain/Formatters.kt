package com.netpulse.speedtest.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    fun formatSpeed(mbps: Double?): String {
        if (mbps == null || mbps.isNaN() || mbps.isInfinite()) return "--"
        return when {
            mbps >= 100.0 -> String.format(Locale.US, "%.1f", mbps)
            mbps >= 10.0 -> String.format(Locale.US, "%.2f", mbps)
            else -> String.format(Locale.US, "%.2f", mbps)
        }
    }

    fun formatLatency(ms: Double?): String {
        if (ms == null || ms.isNaN() || ms.isInfinite()) return "--"
        return if (ms >= 100.0) {
            String.format(Locale.US, "%.0f", ms)
        } else {
            String.format(Locale.US, "%.1f", ms)
        }
    }

    fun formatDateTime(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US)
        return formatter.format(Date(timestampMillis))
    }

    fun formatShortDate(timestampMillis: Long): String {
        val formatter = SimpleDateFormat("MMM dd, HH:mm", Locale.US)
        return formatter.format(Date(timestampMillis))
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val mb = bytes / 1_000_000.0
        return String.format(Locale.US, "%.2f MB", mb)
    }

    fun speedQualityLabel(downloadMbps: Double?): String {
        val speed = downloadMbps ?: return "Unrated"
        return when {
            speed >= 150.0 -> "Ultra Fast"
            speed >= 50.0 -> "Fast"
            speed >= 20.0 -> "Good"
            speed >= 5.0 -> "Moderate"
            else -> "Slow"
        }
    }
}
