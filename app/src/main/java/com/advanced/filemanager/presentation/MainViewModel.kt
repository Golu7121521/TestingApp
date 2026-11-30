package com.advanced.filemanager.presentation

import android.app.Application
import android.net.Uri
import android.os.Environment
import androidx.compose.runtime.mutableStateListOf
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.advanced.filemanager.data.model.AppSettings
import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.model.FileEntry
import com.advanced.filemanager.data.model.TEXT_EXTENSIONS
import com.advanced.filemanager.data.model.VIEWER_EXTENSIONS
import com.advanced.filemanager.data.model.ZIP_EXTENSIONS
import com.advanced.filemanager.data.model.fileExtension
import com.advanced.filemanager.data.repository.FileRepository
import com.advanced.filemanager.data.repository.SettingKeys
import com.advanced.filemanager.data.repository.SettingsRepository
import com.advanced.filemanager.filesystem.ConflictAction
import com.advanced.filemanager.filesystem.ConflictDecision
import com.advanced.filemanager.filesystem.ConflictResolver
import com.advanced.filemanager.filesystem.FileOps
import com.advanced.filemanager.filesystem.ProgressCallback
import com.advanced.filemanager.filesystem.SafExport
import com.advanced.filemanager.filesystem.Storage
import com.advanced.filemanager.filesystem.ZipEngine
import com.advanced.filemanager.utils.openExternally
import com.advanced.filemanager.utils.shareFiles
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.cancellation.CancellationException

sealed interface Route {
    data object Home : Route
    data object Settings : Route
    data object Operations : Route
    data object Recents : Route
    data object Favorites : Route
    data class Search(val category: FileCategory? = null, val root: String? = null) : Route
    data class Editor(val path: String) : Route
    data class Viewer(val path: String) : Route
    data class Archive(val path: String) : Route
}

data class PanelState(
    val dir: File,
    val entries: List<FileEntry> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selected: Set<String> = emptySet(),
    val back: List<File> = emptyList(),
    val forward: List<File> = emptyList()
)

enum class OpStatus { QUEUED, RUNNING, DONE, FAILED, CANCELLED }
data class OpItem(
    val id: Int,
    val title: String,
    val status: OpStatus = OpStatus.QUEUED,
    val progress: Float = 0f,
    val detail: String = "",
    val error: String? = null
)

class ConflictRequest(val path: String, val deferred: CompletableDeferred<ConflictDecision>)
private class QueuedOp(val id: Int, val block: suspend (ProgressCallback) -> String)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = SettingsRepository(app)
    private val files = FileRepository()

    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val favorites: StateFlow<List<String>> = repo.favorites.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recentFiles: StateFlow<List<String>> = repo.recentFiles.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val recentFolders: StateFlow<List<String>> = repo.recentFolders.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val stack = mutableStateListOf<Route>(Route.Home)

    private val root = Storage.primaryRoot()
    private val _panels = MutableStateFlow(listOf(PanelState(root), PanelState(root)))
    val panels: StateFlow<List<PanelState>> = _panels.asStateFlow()
    private val _active = MutableStateFlow(0)
    val active: StateFlow<Int> = _active.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val conflict = MutableStateFlow<ConflictRequest?>(null)

    private val _ops = MutableStateFlow<List<OpItem>>(emptyList())
    val ops: StateFlow<List<OpItem>> = _ops.asStateFlow()
    private val queue = Channel<QueuedOp>(Channel.UNLIMITED)
    private var nextId = 1
    private var runningId = -1
    private var runningJob: Job? = null
    private val loadJobs = arrayOfNulls<Job>(2)
    private var initialized = false

    private val resolver: ConflictResolver = { target ->
        if (!settings.value.confirmOverwrite) {
            ConflictDecision(ConflictAction.OVERWRITE, true)
        } else {
            val d = CompletableDeferred<ConflictDecision>()
            conflict.value = ConflictRequest(target.absolutePath, d)
            try {
                d.await()
            } finally {
                conflict.value = null
            }
        }
    }

    init {
        viewModelScope.launch {
            val s = repo.settings.first()
            val start = File(s.startDir).takeIf { s.startDir.isNotBlank() && it.isDirectory } ?: root
            val downloads = Storage.publicDir(Environment.DIRECTORY_DOWNLOADS).takeIf { it.isDirectory } ?: start
            _active.value = s.defaultPanel.coerceIn(0, 1)
            _panels.value = listOf(PanelState(start), PanelState(downloads))
            initialized = true
            refreshAll()
        }
        viewModelScope.launch {
            repo.settings.map { Triple(it.showHidden, it.sort, it.folders) }.distinctUntilChanged().collect {
                if (initialized) refreshAll()
            }
        }
        viewModelScope.launch {
            for (q in queue) {
                if (_ops.value.firstOrNull { it.id == q.id }?.status == OpStatus.CANCELLED) continue
                runOp(q)
            }
        }
    }

    // ---------- navigation between screens ----------
    fun navigateTo(r: Route) { stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun event(msg: String) { _events.tryEmit(msg) }

    // ---------- panels ----------
    private fun updatePanel(i: Int, f: (PanelState) -> PanelState) {
        _panels.update { l -> l.mapIndexed { idx, p -> if (idx == i) f(p) else p } }
    }

    fun setActive(i: Int) {
        if (_active.value != i) {
            _active.value = i
            updatePanel(1 - i) { it.copy(selected = emptySet()) }
        }
    }

    fun refreshAll() { refresh(0); refresh(1) }

    fun refresh(i: Int) {
        loadJobs[i]?.cancel()
        val dir = _panels.value[i].dir
        updatePanel(i) { it.copy(loading = true, error = null) }
        loadJobs[i] = viewModelScope.launch {
            val s = settings.value
            val r = withContext(Dispatchers.IO) { files.list(dir, s.showHidden, s.sort, s.folders) }
            updatePanel(i) { p ->
                r.fold(
                    onSuccess = { list ->
                        val paths = list.map { e -> e.path }.toSet()
                        p.copy(entries = list, loading = false, error = null, selected = p.selected.filter { x -> x in paths }.toSet())
                    },
                    onFailure = { e -> p.copy(entries = emptyList(), loading = false, error = e.message ?: "Cannot open this folder.") }
                )
            }
        }
    }

    fun navigate(panel: Int, dir: File, record: Boolean = true) {
        val cur = _panels.value[panel]
        if (record && cur.dir == dir) { refresh(panel); return }
        updatePanel(panel) {
            it.copy(
                dir = dir,
                back = if (record) it.back + it.dir else it.back,
                forward = if (record) emptyList() else it.forward,
                selected = emptySet()
            )
        }
        refresh(panel)
        if (record) viewModelScope.launch { repo.addRecentFolder(dir.absolutePath) }
    }

    fun goBack(panel: Int) {
        val prev = _panels.value[panel].back.lastOrNull() ?: return
        updatePanel(panel) { it.copy(dir = prev, back = it.back.dropLast(1), forward = it.forward + it.dir, selected = emptySet()) }
        refresh(panel)
    }

    fun goForward(panel: Int) {
        val next = _panels.value[panel].forward.lastOrNull() ?: return
        updatePanel(panel) { it.copy(dir = next, forward = it.forward.dropLast(1), back = it.back + it.dir, selected = emptySet()) }
        refresh(panel)
    }

    fun goParent(panel: Int) {
        val parent = _panels.value[panel].dir.parentFile
        if (parent == null || !parent.canRead()) event("You are already at the top of the accessible storage.") else navigate(panel, parent)
    }

    fun swapPanels() { _panels.update { listOf(it[1], it[0]) } }
    fun otherDir(panel: Int): File = _panels.value[1 - panel].dir

    fun toggleSelect(panel: Int, path: String) =
        updatePanel(panel) { it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path) }
    fun selectAll(panel: Int) = updatePanel(panel) { it.copy(selected = it.entries.map { e -> e.path }.toSet()) }
    fun clearSelection(panel: Int) = updatePanel(panel) { it.copy(selected = emptySet()) }
    fun invertSelection(panel: Int) =
        updatePanel(panel) { p -> p.copy(selected = p.entries.map { e -> e.path }.filter { it !in p.selected }.toSet()) }

    // ---------- settings ----------
    fun <T> setSetting(key: Preferences.Key<T>, value: T) { viewModelScope.launch { repo.set(key, value) } }
    fun clearRecents() { viewModelScope.launch { repo.clear(SettingKeys.RECENT_FILES); repo.clear(SettingKeys.RECENT_FOLDERS) } }
    fun toggleFavorite(dir: File) { viewModelScope.launch { repo.toggleFavorite(dir.absolutePath) } }

    // ---------- opening ----------
    fun openFile(file: File, chooser: Boolean = false) {
        viewModelScope.launch { repo.addRecentFile(file.absolutePath) }
        val ext = fileExtension(file.name)
        when {
            chooser -> openExternal(file, true)
            ext in ZIP_EXTENSIONS -> stack.add(Route.Archive(file.absolutePath))
            ext in VIEWER_EXTENSIONS -> stack.add(Route.Viewer(file.absolutePath))
            ext in TEXT_EXTENSIONS -> stack.add(Route.Editor(file.absolutePath))
            else -> openExternal(file, false)
        }
    }

    fun openInEditor(file: File) { stack.add(Route.Editor(file.absolutePath)) }
    fun openExternal(file: File, chooser: Boolean) {
        openExternally(getApplication(), file, chooser)?.let { event(it) }
    }
    fun share(list: List<File>) { shareFiles(getApplication(), list)?.let { event(it) } }

    // ---------- quick operations ----------
    private fun quick(success: String?, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                success?.let { event(it) }
                refreshAll()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                event(e.message ?: "Operation failed.")
            }
        }
    }

    fun createFile(panel: Int, name: String) {
        val dir = _panels.value[panel].dir
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.IO) { FileOps.createFile(dir, name) }
                refreshAll()
                event("Created \"${f.name}\".")
                if (fileExtension(f.name) in TEXT_EXTENSIONS) openInEditor(f)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                event(e.message ?: "Could not create file.")
            }
        }
    }

    fun createFolder(panel: Int, name: String) {
        val dir = _panels.value[panel].dir
        quick("Created folder \"$name\".") { FileOps.createFolder(dir, name) }
    }

    fun renameFile(file: File, newName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { FileOps.rename(file, newName) }
                event("Renamed to \"$newName\".")
                refreshAll()
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                event(e.message ?: "Rename failed.")
            }
        }
    }

    // ---------- queued operations ----------
    fun enqueue(title: String, block: suspend (ProgressCallback) -> String) {
        val id = nextId++
        _ops.update { it + OpItem(id, title) }
        queue.trySend(QueuedOp(id, block))
    }

    private fun setOp(id: Int, f: (OpItem) -> OpItem) {
        _ops.update { l -> l.map { if (it.id == id) f(it) else it } }
    }

    private suspend fun runOp(q: QueuedOp) = coroutineScope {
        val title = _ops.value.firstOrNull { it.id == q.id }?.title ?: "Operation"
        runningId = q.id
        setOp(q.id) { it.copy(status = OpStatus.RUNNING) }
        runningJob = launch {
            try {
                val msg = q.block { d, t, c ->
                    setOp(q.id) { it.copy(progress = if (t > 0) (d.toFloat() / t).coerceIn(0f, 1f) else -1f, detail = c) }
                }
                setOp(q.id) { it.copy(status = OpStatus.DONE, progress = 1f, detail = msg) }
                event(msg)
            } catch (e: CancellationException) {
                setOp(q.id) { it.copy(status = OpStatus.CANCELLED, detail = "Cancelled") }
                event("$title cancelled.")
            } catch (e: Exception) {
                val m = e.message ?: e.javaClass.simpleName
                setOp(q.id) { it.copy(status = OpStatus.FAILED, error = m, detail = m) }
                event("$title failed: $m")
            }
        }
        runningJob?.join()
        runningJob = null
        runningId = -1
        refreshAll()
    }

    fun cancelOp(id: Int) {
        if (id == runningId) runningJob?.cancel()
        else setOp(id) { if (it.status == OpStatus.QUEUED) it.copy(status = OpStatus.CANCELLED, detail = "Cancelled") else it }
    }

    fun clearFinishedOps() {
        _ops.update { l -> l.filter { it.status == OpStatus.QUEUED || it.status == OpStatus.RUNNING } }
    }

    fun copyOrMove(panel: Int, sources: List<File>, move: Boolean) {
        val dest = otherDir(panel)
        val n = sources.size
        enqueue("${if (move) "Move" else "Copy"} $n item(s)") { progress ->
            FileOps.transfer(sources, dest, move, resolver, progress)
            "${if (move) "Moved" else "Copied"} $n item(s) to \"${dest.name}\"."
        }
        clearSelection(panel)
    }

    fun delete(list: List<File>) {
        val n = list.size
        enqueue("Delete $n item(s)") { progress ->
            FileOps.delete(list, progress)
            "Deleted $n item(s)."
        }
        clearSelection(0); clearSelection(1)
    }

    fun compress(panel: Int, list: List<File>, name: String) {
        val dir = _panels.value[panel].dir
        val fileName = if (name.endsWith(".zip", true)) name else "$name.zip"
        enqueue("Compress to $fileName") { progress ->
            val dest = FileOps.uniqueFile(dir, fileName)
            ZipEngine.create(list, dest, progress)
            "Created archive \"${dest.name}\"."
        }
        clearSelection(panel)
    }

    fun extract(zip: File, destDir: File, selected: Set<String>?) {
        enqueue("Extract ${zip.name}") { progress ->
            val r = ZipEngine.extract(zip, destDir, selected, resolver, progress)
            buildString {
                append("Extracted ${r.extracted} file(s) to \"${destDir.name}\".")
                if (r.skipped > 0) append(" Skipped ${r.skipped}.")
                if (r.blocked > 0) append(" Blocked ${r.blocked} unsafe entries.")
            }
        }
    }

    fun exportToTree(list: List<File>, uri: Uri) {
        if (list.isEmpty()) return
        enqueue("Save copy to chosen folder") { progress ->
            SafExport.copyToTree(getApplication(), uri, list, progress)
            "Saved ${list.size} item(s) to the chosen folder."
        }
    }
}
