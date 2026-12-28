package com.premiumott.app.addons

import android.net.Uri
import java.net.URLEncoder

object AddonUrlValidator {

    fun normalizeManifestUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null

        val converted = if (trimmed.startsWith("stremio://", ignoreCase = true)) {
            "https://" + trimmed.removePrefix("stremio://")
        } else {
            trimmed
        }

        val uri = runCatching { Uri.parse(converted) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.host.isNullOrBlank()) return null

        val cleaned = converted.trimEnd('/')
        return if (cleaned.endsWith("/manifest.json", ignoreCase = true)) {
            cleaned
        } else {
            "$cleaned/manifest.json"
        }
    }

    fun extractBaseUrl(manifestUrl: String): String {
        val trimmed = manifestUrl.trim().trimEnd('/')
        return if (trimmed.endsWith("/manifest.json", ignoreCase = true)) {
            trimmed.dropLast("/manifest.json".length)
        } else {
            trimmed
        }
    }

    fun encodePathSegment(value: String): String {
        return URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    }
}
