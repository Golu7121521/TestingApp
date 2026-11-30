package com.advanced.filemanager.presentation.search

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.repository.SettingKeys
import com.advanced.filemanager.data.repository.SettingsRepository
import com.advanced.filemanager.filesystem.SearchCriteria
import com.advanced.filemanager.filesystem.SearchEngine
import com.advanced.filemanager.filesystem.Storage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class DateRange(val label: String, val millis: Long) {
    ANY("Any time", 0L),
    DAY("Last 24 hours", 86_400_000L),
    WEEK("Last 7 days", 7 * 86_400_000L),
    MONTH("Last 30 days", 30 * 86_400_000L),
    YEAR("Last year", 365 * 86_400_000L)
}

class SearchViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = SettingsRepository(app)

    var query by mutableStateOf("")
    var allStorage by mutableStateOf(false)
    var caseSensitive by mutableStateOf(false)
    var includeHidden by mutableStateOf(false)
    var extension by mutableStateOf("")
    var category by mutableStateOf<FileCategory?>(null)
    var minMb by mutableStateOf("")
    var maxMb by mutableStateOf("")
    var dateRange by mutableStateOf(DateRange.ANY)
    var running by mutableStateOf(false)
        private set
    var finished by mutableStateOf(false)
        private set
    var scanned by mutableIntStateOf(0)
        private set
    var suggestions by mutableStateOf<List<String>>(emptyList())
        private set
    var history by mutableStateOf<List<String>>(emptyList())
        private set
    val results = mutableStateListOf<File>()

    private var localRoot: File = Storage.primaryRoot()
    private var initKey: String? = null
    private var job: Job? = null
    private var suggestJob: Job? = null

    fun init(key: String, root: File, preset: FileCategory?) {
        if (initKey == key) return
        initKey = key
        localRoot = root
        category = preset
        if (preset != null) {
            allStorage = true
            start()
        }
        viewModelScope.launch { history = repo.searchHistory.first() }
    }

    val rootLabel: String get() = localRoot.absolutePath

    fun onQueryChange(q: String) {
        query = q
        suggestJob?.cancel()
        if (q.isBlank()) { suggestions = emptyList(); return }
        suggestJob = viewModelScope.launch {
            delay(120)
            val names = withContext(Dispatchers.IO) {
                localRoot.list()?.filter { it.contains(q, ignoreCase = true) && !it.startsWith(".") }?.sorted()?.take(5) ?: emptyList()
            }
            val hist = history.filter { it.contains(q, ignoreCase = true) && !it.equals(q, ignoreCase = true) }.take(4)
            suggestions = (hist + names).distinct().take(8)
        }
    }

    fun cancel() { job?.cancel() }

    fun clearHistory() {
        viewModelScope.launch { repo.clear(SettingKeys.SEARCH_HISTORY); history = emptyList() }
    }

    fun start() {
        job?.cancel()
        suggestions = emptyList()
        results.clear()
        scanned = 0
        val now = System.currentTimeMillis()
        val c = SearchCriteria(
            query = query.trim(),
            root = if (allStorage) Storage.primaryRoot() else localRoot,
            extensions = extension,
            category = category,
            caseSensitive = caseSensitive,
            includeHidden = includeHidden,
            minSize = minMb.toDoubleOrNull()?.let { (it * 1024 * 1024).toLong() },
            maxSize = maxMb.toDoubleOrNull()?.let { (it * 1024 * 1024).toLong() },
            modifiedAfter = if (dateRange == DateRange.ANY) null else now - dateRange.millis
        )
        if (!c.hasFilters) { finished = false; return }
        if (c.query.isNotEmpty()) {
            viewModelScope.launch { repo.addSearchHistory(c.query); history = repo.searchHistory.first() }
        }
        running = true
        finished = false
        job = viewModelScope.launch {
            val batch = ArrayList<File>()
            try {
                SearchEngine.search(c, { s, _ -> scanned = s }) { f ->
                    batch.add(f)
                    if (batch.size >= 25) {
                        results.addAll(batch)
                        batch.clear()
                    }
                }
            } finally {
                results.addAll(batch)
                running = false
                finished = true
            }
        }
    }
}
