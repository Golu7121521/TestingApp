package com.cineverse.movies.data.remote

import com.cineverse.movies.BuildConfig
import java.util.Locale

object TmdbConfig {
    private val imageBase: String = BuildConfig.TMDB_IMAGE_BASE_URL

    fun posterUrl(path: String?, size: String = "w500"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${imageBase}$size$it" }

    fun backdropUrl(path: String?, size: String = "w1280"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${imageBase}$size$it" }

    fun profileUrl(path: String?, size: String = "w300"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${imageBase}$size$it" }

    fun stillUrl(path: String?, size: String = "w500"): String? =
        path?.takeIf { it.isNotBlank() }?.let { "${imageBase}$size$it" }

    fun formatRating(rating: Double): String =
        if (rating <= 0.0) "NR" else String.format(Locale.US, "%.1f", rating)

    fun formatRuntime(minutes: Int?): String {
        if (minutes == null || minutes <= 0) return "N/A"
        val hrs = minutes / 60
        val mins = minutes % 60
        return when {
            hrs > 0 && mins > 0 -> "${hrs}h ${mins}m"
            hrs > 0 -> "${hrs}h"
            else -> "${mins}m"
        }
    }

    fun formatLanguage(code: String?): String {
        if (code.isNullOrBlank()) return "Unknown"
        val locale = Locale.forLanguageTag(code)
        val display = locale.getDisplayLanguage(Locale.ENGLISH)
        return display.ifBlank { code.uppercase(Locale.US) }
    }
}
