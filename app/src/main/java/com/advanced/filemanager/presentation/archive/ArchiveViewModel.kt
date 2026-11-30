package com.advanced.filemanager.presentation.archive

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.advanced.filemanager.filesystem.ZipEngine
import com.advanced.filemanager.filesystem.ZipEntryInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

data class ArchiveRow(val name: String, val fullName: String, val isDir: Boolean, val size: Long, val modified: Long)

fun buildArchiveRows(entries: List<ZipEntryInfo>, prefix: String): List<ArchiveRow> {
    val map = LinkedHashMap<String, ArchiveRow>()
    for (e in entries) {
        if (!e.name.startsWith(prefix) || e.name == prefix) continue
        val rest = e.name.removePrefix(prefix)
        val slash = rest.indexOf('/')
        if (slash < 0) {
            map[rest] = ArchiveRow(rest, e.name, e.isDirectory, e.size, e.modified)
        } else {
            val d = rest.substring(0, slash)
            if (!map.containsKey(d)) map[d] = ArchiveRow(d, "$prefix$d/", true, 0L, e.modified)
        }
    }
    return map.values.sortedWith(compareBy<ArchiveRow> { !it.isDir }.thenBy { it.name.lowercase() })
}

class ArchiveViewModel(app: Application) : AndroidViewModel(app) {
    var entries by mutableStateOf<List<ZipEntryInfo>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var prefix by mutableStateOf("")
    var selected by mutableStateOf<Set<String>>(emptySet())
    private var loadedPath: String? = null

    fun load(path: String) {
        if (loadedPath == path) return
        loadedPath = path
        viewModelScope.launch {
            loading = true
            error = null
            try {
                entries = withContext(Dispatchers.IO) { ZipEngine.list(File(path)) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Cannot open this archive."
            } finally {
                loading = false
            }
        }
    }

    fun up() {
        if (prefix.isEmpty()) return
        val trimmed = prefix.removeSuffix("/")
        val i = trimmed.lastIndexOf('/')
        prefix = if (i < 0) "" else trimmed.substring(0, i + 1)
    }

    fun toggle(name: String) { selected = if (name in selected) selected - name else selected + name }
}
