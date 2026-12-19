package com.netspeed.tester.data

import java.util.Locale

/** All measurements are stored in bytes/second; units are for display only. */
enum class SpeedUnit(val label: String, val description: String, private val multiplier: Double) {
    MBPS("MB/s", "Megabytes per second (default)", 1.0 / 1_048_576.0),
    MBITS("Mbps", "Megabits per second (1 MB/s = 8 Mbps)", 8.0 / 1_048_576.0),
    KBPS("KB/s", "Kilobytes per second (1 MB/s = 1024 KB/s)", 1.0 / 1024.0),
    KBITS("Kbps", "Kilobits per second (1 MB/s = 8192 Kbps)", 8.0 / 1024.0);

    fun convert(bytesPerSecond: Double): Double = bytesPerSecond * multiplier

    fun format(bytesPerSecond: Double): String {
        val v = convert(bytesPerSecond)
        val pattern = when {
            v >= 1000 -> "%.0f"
            v >= 100 -> "%.1f"
            else -> "%.2f"
        }
        return String.format(Locale.US, pattern, v)
    }

    companion object {
        fun fromName(name: String?): SpeedUnit = entries.firstOrNull { it.name == name } ?: MBPS
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"), LIGHT("Light Mode"), DARK("Dark Mode");

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
