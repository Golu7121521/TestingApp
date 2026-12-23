package com.streambox.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import java.io.IOException

private val Context.dataStore by preferencesDataStore("streambox")

@Serializable
data class Progress(
    val videoKey: String,
    val media: Media,
    val label: String,
    val url: String,
    val positionMs: Long,
    val durationMs: Long,
    val subtitles: List<Subtitle> = emptyList()
)

@Serializable
data class UserData(
    val apiKey: String = "",
    val watchlist: List<Media> = emptyList(),
    val favorites: List<Media> = emptyList(),
    val addons: List<Addon> = emptyList(),
    val history: List<Progress> = emptyList()
)

class Store(private val context: Context) {
    private val key = stringPreferencesKey("user_data")

    val data: Flow<UserData> = context.dataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { decode(it[key]) }

    private fun decode(text: String?): UserData = if (text == null) UserData() else try {
        Network.json.decodeFromString(UserData.serializer(), text)
    } catch (e: Exception) {
        UserData()
    }

    private suspend fun update(change: (UserData) -> UserData) {
        context.dataStore.edit { prefs ->
            prefs[key] = Network.json.encodeToString(UserData.serializer(), change(decode(prefs[key])))
        }
    }

    private fun List<Media>.toggle(media: Media) =
        if (any { it.key == media.key }) filterNot { it.key == media.key } else listOf(media) + this

    suspend fun setApiKey(value: String) = update { it.copy(apiKey = value.trim()) }
    suspend fun toggleWatchlist(media: Media) = update { it.copy(watchlist = it.watchlist.toggle(media)) }
    suspend fun toggleFavorite(media: Media) = update { it.copy(favorites = it.favorites.toggle(media)) }

    suspend fun installAddon(addon: Addon) = update { data ->
        data.copy(addons = data.addons.filterNot { it.url == addon.url || it.manifest.id == addon.manifest.id } + addon)
    }

    suspend fun removeAddon(url: String) = update { data -> data.copy(addons = data.addons.filterNot { it.url == url }) }

    suspend fun setAddonEnabled(url: String, enabled: Boolean) = update { data ->
        data.copy(addons = data.addons.map { if (it.url == url) it.copy(enabled = enabled) else it })
    }

    suspend fun progressFor(videoKey: String): Progress? = data.first().history.firstOrNull { it.videoKey == videoKey }

    /** Keeps unfinished videos for "Continue watching" and drops the finished ones. */
    suspend fun saveProgress(progress: Progress) = update { data ->
        val others = data.history.filterNot { it.videoKey == progress.videoKey }
        val finished = progress.durationMs > 0 && progress.positionMs > progress.durationMs * 0.95
        val keep = !finished && progress.positionMs > 10_000
        data.copy(history = if (keep) (listOf(progress) + others).take(30) else others)
    }

    suspend fun clearHistory() = update { it.copy(history = emptyList()) }
}
