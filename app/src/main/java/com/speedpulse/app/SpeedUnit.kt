package com.speedpulse.app

import android.content.Context

/**
 * Display unit for download/upload speeds.
 * All measurements are stored in Mbps internally; this only changes how they are shown.
 */
enum class SpeedUnit(val label: String) {
    MBS("MB/s"),    // megabytes per second (default)
    MBPS("Mbps");   // megabits per second

    fun convert(mbps: Double): Double = if (this == MBS) mbps / 8.0 else mbps

    fun fmt(mbps: Double): String = String.format("%.1f", convert(mbps))

    fun toggled(): SpeedUnit = if (this == MBS) MBPS else MBS

    fun save(context: Context) {
        prefs(context).edit().putString(KEY, name).apply()
    }

    companion object {
        private const val PREFS = "speedpulse_settings"
        private const val KEY = "speed_unit"

        fun load(context: Context): SpeedUnit {
            val saved = prefs(context).getString(KEY, MBS.name)
            return values().firstOrNull { it.name == saved } ?: MBS
        }

        private fun prefs(context: Context) =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
