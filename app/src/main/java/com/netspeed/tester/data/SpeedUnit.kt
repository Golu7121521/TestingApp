package com.netspeed.tester.data

import java.util.Locale

/** All measurements are stored in bytes/second; units are for display only. */
enum class SpeedUnit(val label: String, val description: String, private val multiplier: Double) {
    MBPS("MB/s", "Default · megabytes/sec", 1.0 / 1_048_576.0),
    MBITS("Mbps", "1 MB/s = 8 Mbps", 8.0 / 1_048_576.0),
    KBPS("KB/s", "1 MB/s = 1024 KB/s", 1.0 / 1024.0),
    KBITS("Kbps", "1 MB/s = 8192 Kbps", 8.0 / 1024.0);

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
    SYSTEM("System"), LIGHT("Light"), DARK("Dark");

    companion object {
        fun fromName(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}
