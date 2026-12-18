package com.speedpulse.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Checks GitHub for a newer release. It only tells the user; it never downloads or installs anything.
 */
object UpdateChecker {

    data class Update(val version: String, val url: String)

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    suspend fun check(currentVersion: String): Update? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(AppLinks.LATEST_RELEASE_API)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                val latest = json.optString("tag_name").removePrefix("v")
                val url = json.optString("html_url", AppLinks.RELEASES_PAGE)
                if (latest.isNotBlank() && isNewer(latest, currentVersion)) Update(latest, url) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Compares dotted versions numerically, e.g. "2.2.58" > "2.2.57". */
    fun isNewer(latest: String, current: String): Boolean {
        val a = latest.split('.').map { it.toIntOrNull() ?: 0 }
        val b = current.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
