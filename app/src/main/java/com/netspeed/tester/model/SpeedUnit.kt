package com.netspeed.tester.model

import java.util.Locale

enum class SpeedUnit(val label: String) {
    MB_S("MB/s"),
    MBPS("Mbps"),
    KB_S("KB/s"),
    KBPS("Kbps");

    companion object {
        val DEFAULT = MB_S

        private const val BYTES_PER_MEGABYTE = 1_048_576.0 // 1024 * 1024

        fun fromName(name: String?): SpeedUnit {
            return entries.firstOrNull { it.name == name } ?: DEFAULT
        }

        /**
         * Converts internal base measurement (bytes per second) to the selected display unit.
         * Exact ratios:
         * 1 MB/s = 8 Mbps
         * 1 MB/s = 1024 KB/s
         * 1 MB/s = 8192 Kbps
         */
        fun convertFromBytesPerSec(bytesPerSecond: Double, unit: SpeedUnit): Double {
            if (bytesPerSecond <= 0.0 || bytesPerSecond.isNaN() || bytesPerSecond.isInfinite()) {
                return 0.0
            }
            val megabytesPerSec = bytesPerSecond / BYTES_PER_MEGABYTE
            return when (unit) {
                MB_S -> megabytesPerSec
                MBPS -> megabytesPerSec * 8.0
                KB_S -> megabytesPerSec * 1024.0
                KBPS -> megabytesPerSec * 8192.0
            }
        }

        fun formatSpeed(bytesPerSecond: Double, unit: SpeedUnit): String {
            val value = convertFromBytesPerSec(bytesPerSecond, unit)
            return when (unit) {
                MB_S, MBPS -> String.format(Locale.US, "%.2f", value)
                KB_S, KBPS -> String.format(Locale.US, "%.0f", value)
            }
        }
    }
}
