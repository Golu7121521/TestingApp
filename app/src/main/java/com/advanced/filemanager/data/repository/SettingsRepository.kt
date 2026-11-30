package com.advanced.filemanager.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.advanced.filemanager.data.model.AppSettings
import com.advanced.filemanager.data.model.FolderPlacement
import com.advanced.filemanager.data.model.SortOrder
import com.advanced.filemanager.data.model.ThemeMode
import com.advanced.filemanager.data.model.ViewMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object SettingKeys {
    val THEME = stringPreferencesKey("theme")
    val START_DIR = stringPreferencesKey("start_dir")
    val DEFAULT_PANEL = intPreferencesKey("default_panel")
    val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
    val SHOW_EXT = booleanPreferencesKey("show_ext")
    val SORT = stringPreferencesKey("sort")
    val FOLDERS = stringPreferencesKey("folders")
    val VIEW = stringPreferencesKey("view")
    val CONFIRM_DELETE = booleanPreferencesKey("confirm_delete")
    val CONFIRM_OVERWRITE = booleanPreferencesKey("confirm_overwrite")
    val HAPTIC = booleanPreferencesKey("haptic")
    val FONT_SCALE = floatPreferencesKey("font_scale")
    val FAVORITES = stringPreferencesKey("favorites")
    val RECENT_FILES = stringPreferencesKey("recent_files")
    val RECENT_FOLDERS = stringPreferencesKey("recent_folders")
    val SEARCH_HISTORY = stringPreferencesKey("search_history")
}

private inline fun <reified E : Enum<E>> enumOr(v: String?, d: E): E =
    enumValues<E>().firstOrNull { it.name == v } ?: d

private fun Preferences.list(key: Preferences.Key<String>): List<String> =
    this[key]?.split('\n')?.filter { it.isNotEmpty() } ?: emptyList()

class SettingsRepository(private val context: Context) {
    private val store get() = context.dataStore

    val settings: Flow<AppSettings> = store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            theme = enumOr(p[SettingKeys.THEME], d.theme),
            startDir = p[SettingKeys.START_DIR] ?: d.startDir,
            defaultPanel = p[SettingKeys.DEFAULT_PANEL] ?: d.defaultPanel,
            showHidden = p[SettingKeys.SHOW_HIDDEN] ?: d.showHidden,
            showExt = p[SettingKeys.SHOW_EXT] ?: d.showExt,
            sort = enumOr(p[SettingKeys.SORT], d.sort),
            folders = enumOr(p[SettingKeys.FOLDERS], d.folders),
            view = enumOr(p[SettingKeys.VIEW], d.view),
            confirmDelete = p[SettingKeys.CONFIRM_DELETE] ?: d.confirmDelete,
            confirmOverwrite = p[SettingKeys.CONFIRM_OVERWRITE] ?: d.confirmOverwrite,
            haptic = p[SettingKeys.HAPTIC] ?: d.haptic,
            fontScale = p[SettingKeys.FONT_SCALE] ?: d.fontScale
        )
    }

    val favorites: Flow<List<String>> = store.data.map { it.list(SettingKeys.FAVORITES) }
    val recentFiles: Flow<List<String>> = store.data.map { it.list(SettingKeys.RECENT_FILES) }
    val recentFolders: Flow<List<String>> = store.data.map { it.list(SettingKeys.RECENT_FOLDERS) }
    val searchHistory: Flow<List<String>> = store.data.map { it.list(SettingKeys.SEARCH_HISTORY) }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    private suspend fun push(key: Preferences.Key<String>, value: String, max: Int) {
        store.edit { p ->
            val l = p.list(key).toMutableList()
            l.remove(value)
            l.add(0, value)
            p[key] = l.take(max).joinToString("\n")
        }
    }

    suspend fun clear(key: Preferences.Key<String>) {
        store.edit { it[key] = "" }
    }

    suspend fun addRecentFile(path: String) = push(SettingKeys.RECENT_FILES, path, 50)
    suspend fun addRecentFolder(path: String) = push(SettingKeys.RECENT_FOLDERS, path, 30)
    suspend fun addSearchHistory(q: String) = push(SettingKeys.SEARCH_HISTORY, q, 20)

    suspend fun toggleFavorite(path: String) {
        store.edit { p ->
            val l = p.list(SettingKeys.FAVORITES).toMutableList()
            if (!l.remove(path)) l.add(path)
            p[SettingKeys.FAVORITES] = l.joinToString("\n")
        }
    }
}
