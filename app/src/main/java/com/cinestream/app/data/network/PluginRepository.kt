package com.cinestream.app.data.network

import com.cinestream.app.data.model.InstalledProviderManifest
import com.cinestream.app.data.model.ProviderManifest
import com.cinestream.app.data.model.ScraperPlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

class PluginRepository(
    private val cacheDir: File,
    private val client: OkHttpClient = NetworkClient.okHttpClient
) {
    private val scriptsDir: File
        get() = File(cacheDir, "plugins_scripts").apply { mkdirs() }

    suspend fun fetchProviderManifest(
        rawUrl: String,
        isDefault: Boolean = false
    ): InstalledProviderManifest = withContext(Dispatchers.IO) {
        val cleanUrl = rawUrl.trim()
        // Support direct single-file .js plugin URLs as well as manifest.json URLs
        if (cleanUrl.endsWith(".js", ignoreCase = true)) {
            val fileName = cleanUrl.substringAfterLast('/').ifBlank { "custom_plugin.js" }
            val pluginId = fileName.removeSuffix(".js").lowercase()
                .replace(Regex("[^a-z0-9_-]"), "_")
            val displayName = fileName.removeSuffix(".js")
                .replaceFirstChar { it.uppercaseChar() }
            val scraper = ScraperPlugin(
                id = pluginId,
                name = displayName,
                description = "Single-file JavaScript streaming provider",
                version = "1.0.0",
                author = "Custom",
                supportedTypes = listOf("movie", "tv", "anime"),
                filename = cleanUrl,
                enabled = true,
                formats = listOf("m3u8", "mp4")
            )
            return@withContext InstalledProviderManifest(
                manifestUrl = cleanUrl,
                name = displayName,
                version = "1.0.0",
                enabled = true,
                isDefault = isDefault,
                lastUpdatedMs = System.currentTimeMillis(),
                scrapers = listOf(scraper)
            )
        }

        val body = downloadText(cleanUrl)
        val parsed = NetworkClient.json.decodeFromString<ProviderManifest>(body)
        if (parsed.scrapers.isEmpty()) {
            error("Manifest at $cleanUrl contains no scrapers")
        }
        InstalledProviderManifest(
            manifestUrl = cleanUrl,
            name = parsed.name.ifBlank { "Community Providers" },
            version = parsed.version.ifBlank { "1.0.0" },
            enabled = true,
            isDefault = isDefault,
            lastUpdatedMs = System.currentTimeMillis(),
            scrapers = parsed.scrapers
        )
    }

    suspend fun getPluginScript(
        manifest: InstalledProviderManifest,
        scraper: ScraperPlugin,
        forceRefresh: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val scriptUrl = manifest.resolveScriptUrl(scraper.filename)
        val cacheKey = sha256(scriptUrl)
        val cacheFile = File(scriptsDir, "$cacheKey.js")
        val maxAgeMs = 6 * 60 * 60 * 1000L // 6 hours
        val isFresh = cacheFile.exists() &&
            cacheFile.length() > 0L &&
            (System.currentTimeMillis() - cacheFile.lastModified() < maxAgeMs)

        if (!forceRefresh && isFresh) {
            return@withContext cacheFile.readText()
        }

        val code = runCatching { downloadText(scriptUrl) }.getOrElse { err ->
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                return@withContext cacheFile.readText()
            }
            throw err
        }
        cacheFile.writeText(code)
        code
    }

    fun clearScriptCache(): Long {
        var cleared = 0L
        scriptsDir.listFiles()?.forEach { file ->
            cleared += file.length()
            file.delete()
        }
        return cleared
    }

    fun getScriptCacheSizeBytes(): Long {
        return scriptsDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    private fun downloadText(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", NetworkClient.CHROME_USER_AGENT)
            .header("Accept", "*/*")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("Failed to download $url (HTTP ${response.code})")
            }
            return response.body?.string() ?: ""
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
