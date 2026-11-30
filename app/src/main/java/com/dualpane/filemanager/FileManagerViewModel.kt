package com.dualpane.filemanager

import android.app.Application
import android.content.Context
import android.os.Environment
import android.os.SystemClock
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.coroutines.CoroutineContext

enum class Conflict { OVERWRITE, KEEP_BOTH, SKIP }
class ConflictAsk(val name: String, val answer: CompletableDeferred<Pair<Conflict, Boolean>>)
data class Progress(val title: String, val file: String = "", val fraction: Float = -1f)
class OpCtl(val report: (String, Float) -> Unit, val job: CoroutineContext) {
    fun tick(name: String) { job.ensureActive(); report(name, -1f) }
}

class PaneState(start: File) {
    var dir by mutableStateOf(start)
    var items by mutableStateOf(emptyList<File>())
    var selected by mutableStateOf(emptySet<String>())
    var results by mutableStateOf<List<File>?>(null)
    var query by mutableStateOf("")
    val history = mutableListOf(start.path)
    var hIndex by mutableIntStateOf(0)
    val shown: List<File> get() = results ?: items
    val canBack: Boolean get() = hIndex > 0
    val canForward: Boolean get() = hIndex < history.size - 1
}

class FileManagerViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("fm", Context.MODE_PRIVATE)

    val root: File = Environment.getExternalStorageDirectory()
    val panes = listOf(PaneState(root), PaneState(root))
    var active by mutableIntStateOf(0)

    var theme by mutableIntStateOf(prefs.getInt("theme", 0)); private set
    var showHidden by mutableStateOf(prefs.getBoolean("hidden", false)); private set
    var sort by mutableStateOf(SortMode.values()[prefs.getInt("sort", 0).coerceIn(0, 3)]); private set
    var sortAsc by mutableStateOf(prefs.getBoolean("asc", true)); private set
    var bookmarks by mutableStateOf(prefs.getStringSet("bm", emptySet())!!.toList().sorted()); private set

    var message by mutableStateOf<String?>(null)
    var progress by mutableStateOf<Progress?>(null)
    var conflict by mutableStateOf<ConflictAsk?>(null)
    var editing by mutableStateOf<File?>(null)
    private var opJob: Job? = null

    // ---------- settings ----------
    fun chooseTheme(i: Int) { theme = i; prefs.edit().putInt("theme", i).apply() }
    fun toggleHidden() { showHidden = !showHidden; prefs.edit().putBoolean("hidden", showHidden).apply(); refreshAll() }
    fun chooseSort(m: SortMode) { sort = m; prefs.edit().putInt("sort", m.ordinal).apply(); refreshAll() }
    fun flipOrder() { sortAsc = !sortAsc; prefs.edit().putBoolean("asc", sortAsc).apply(); refreshAll() }
    fun addBookmark(f: File) {
        bookmarks = (bookmarks + f.path).distinct().sorted()
        prefs.edit().putStringSet("bm", bookmarks.toSet()).apply(); message = "Bookmark added"
    }
    fun removeBookmark(path: String) {
        bookmarks = bookmarks - path
        prefs.edit().putStringSet("bm", bookmarks.toSet()).apply()
    }

    // ---------- navigation ----------
    fun activate(i: Int) {
        if (i != active) { panes[active].selected = emptySet(); active = i }
    }

    fun refresh(p: PaneState) {
        viewModelScope.launch {
            val dir = p.dir
            val l = withContext(Dispatchers.IO) { FileOps.list(dir, showHidden, sort, sortAsc) }
            p.items = l
            if (p.results == null) {
                val paths = l.map { it.path }.toSet()
                p.selected = p.selected.filter { it in paths }.toSet()
            }
        }
    }

    fun refreshAll() { panes.forEach { refresh(it) } }

    fun navigate(p: PaneState, dir: File, record: Boolean = true) {
        if (record && dir.path != p.dir.path) {
            while (p.history.size > p.hIndex + 1) p.history.removeAt(p.history.size - 1)
            p.history.add(dir.path)
            p.hIndex = p.history.size - 1
        }
        p.dir = dir; p.results = null; p.selected = emptySet(); refresh(p)
    }

    fun back(p: PaneState) { if (p.canBack) { p.hIndex--; navigate(p, File(p.history[p.hIndex]), false) } }
    fun forward(p: PaneState) { if (p.canForward) { p.hIndex++; navigate(p, File(p.history[p.hIndex]), false) } }

    fun up(p: PaneState, limitRoot: Boolean = false): Boolean {
        if (p.results != null) { p.results = null; p.selected = emptySet(); return true }
        if (limitRoot && p.dir.canonicalPath == root.canonicalPath) return false
        val parent = p.dir.parentFile ?: return false
        navigate(p, parent)
        return true
    }

    fun goTo(p: PaneState, path: String) {
        val f = File(path)
        if (f.isDirectory) navigate(p, f) else message = "Folder not found"
    }

    fun swapPanes() {
        val a = panes[0].dir; val b = panes[1].dir
        navigate(panes[0], b); navigate(panes[1], a)
    }

    fun syncOther() { navigate(panes[1 - active], panes[active].dir) }

    // ---------- selection ----------
    fun selectedFiles(p: PaneState) = p.shown.filter { it.path in p.selected }
    fun toggle(p: PaneState, f: File) {
        p.selected = if (f.path in p.selected) p.selected - f.path else p.selected + f.path
    }
    fun selectAll(p: PaneState) {
        val all = p.shown.map { it.path }.toSet()
        p.selected = if (p.selected.size == all.size) emptySet() else all
    }
    fun invert(p: PaneState) { val all = p.shown.map { it.path }.toSet(); p.selected = all - p.selected }

    // ---------- operations ----------
    private fun validName(n: String): Boolean {
        val ok = n.isNotBlank() && !n.contains('/') && n != "." && n != ".."
        if (!ok) message = "Invalid name"
        return ok
    }

    private fun quick(ok: String, block: () -> Unit) {
        viewModelScope.launch {
            message = try { withContext(Dispatchers.IO) { block() }; ok }
            catch (e: Exception) { "Error: ${e.message ?: e.javaClass.simpleName}" }
            panes.forEach { it.selected = emptySet() }
            refreshAll()
        }
    }

    private fun longOp(title: String, block: suspend (OpCtl) -> String) {
        opJob = viewModelScope.launch {
            progress = Progress(title)
            var last = 0L
            val report: (String, Float) -> Unit = { n, f ->
                val now = SystemClock.uptimeMillis()
                if (now - last > 80) { last = now; progress = Progress(title, n, f) }
            }
            message = try {
                withContext(Dispatchers.IO) { block(OpCtl(report, currentCoroutineContext())) }
            } catch (e: CancellationException) { "Cancelled" }
            catch (e: Exception) { "Error: ${e.message ?: e.javaClass.simpleName}" }
            progress = null
            panes.forEach { p -> p.results = p.results?.filter { it.exists() }; p.selected = emptySet() }
            refreshAll()
        }
    }

    fun cancelOp() { opJob?.cancel() }

    fun createFolder(p: PaneState, name: String) {
        if (!validName(name)) return
        val d = p.dir
        quick("Folder created") {
            val f = File(d, name)
            if (f.exists()) error("Already exists")
            if (!f.mkdirs()) error("Could not create folder")
        }
    }

    fun createFile(p: PaneState, name: String) {
        if (!validName(name)) return
        val d = p.dir
        quick("File created") {
            val f = File(d, name)
            if (f.exists()) error("Already exists")
            if (!f.createNewFile()) error("Could not create file")
        }
    }

    fun rename(f: File, name: String) {
        if (!validName(name)) return
        quick("Renamed") {
            val t = File(f.parentFile, name)
            if (t.exists()) error("A file with that name already exists")
            if (!f.renameTo(t)) error("Rename failed")
        }
    }

    fun deleteSelected(p: PaneState) {
        val files = selectedFiles(p)
        if (files.isEmpty()) return
        longOp("Deleting") { ctl ->
            files.forEach { ctl.tick(it.name); if (!it.deleteRecursively()) error("Could not delete ${it.name}") }
            "Deleted ${files.size} item(s)"
        }
    }

    fun copySelected(from: PaneState, to: PaneState) {
        val files = selectedFiles(from); val dst = to.dir
        if (files.isNotEmpty()) longOp("Copying") { ctl -> transfer(files, dst, false, ctl) }
    }

    fun moveSelected(from: PaneState, to: PaneState) {
        val files = selectedFiles(from); val dst = to.dir
        if (files.isNotEmpty()) longOp("Moving") { ctl -> transfer(files, dst, true, ctl) }
    }

    private suspend fun askConflict(name: String): Pair<Conflict, Boolean> {
        val d = CompletableDeferred<Pair<Conflict, Boolean>>()
        conflict = ConflictAsk(name, d)
        try { return d.await() } finally { conflict = null }
    }

    private suspend fun transfer(files: List<File>, dst: File, move: Boolean, ctl: OpCtl): String {
        val total = files.sumOf { FileOps.sizeOf(it) }.coerceAtLeast(1L)
        var done = 0L; var skipped = 0; var count = 0
        var all: Conflict? = null

        suspend fun handle(src: File, dir: File) {
            ctl.job.ensureActive()
            if (src.isDirectory && FileOps.isInside(dir, src)) error("Cannot put a folder inside itself")
            if (move && src.parentFile?.canonicalPath == dir.canonicalPath) { skipped++; return }
            var target = File(dir, src.name)
            if (target.exists() && target.canonicalPath == src.canonicalPath) target = FileOps.uniqueFile(dir, src.name)
            if (target.exists()) {
                val choice: Conflict = all ?: run {
                    val (c, applyAll) = askConflict(src.name)
                    if (applyAll) all = c
                    c
                }
                when (choice) {
                    Conflict.SKIP -> { skipped++; return }
                    Conflict.KEEP_BOTH -> target = FileOps.uniqueFile(dir, src.name)
                    Conflict.OVERWRITE -> if (!(src.isDirectory && target.isDirectory)) target.deleteRecursively()
                }
            }
            if (move && !target.exists() && src.renameTo(target)) {
                done += FileOps.sizeOf(target); count++
                ctl.report(src.name, done.toFloat() / total)
                return
            }
            if (src.isDirectory) {
                target.mkdirs()
                src.listFiles().orEmpty().forEach { handle(it, target) }
                if (move) src.delete()
            } else {
                FileInputStream(src).use { i ->
                    FileOutputStream(target).use { o ->
                        val buf = ByteArray(131072)
                        while (true) {
                            ctl.job.ensureActive()
                            val n = i.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n)
                            done += n
                            ctl.report(src.name, done.toFloat() / total)
                        }
                    }
                }
                target.setLastModified(src.lastModified())
                if (move) src.delete()
                count++
            }
        }

        files.forEach { handle(it, dst) }
        return (if (move) "Moved" else "Copied") + " $count file(s)" + if (skipped > 0) ", skipped $skipped" else ""
    }

    fun zipSelected(p: PaneState, name: String) {
        if (!validName(name)) return
        val files = selectedFiles(p); val dir = p.dir
        val n = if (name.endsWith(".zip", true)) name else "$name.zip"
        longOp("Compressing") { ctl ->
            FileOps.zip(files, FileOps.uniqueFile(dir, n), ctl::tick)
            "Archive created: $n"
        }
    }

    /** mode 0 = into new folder here, 1 = here, 2 = new folder in other pane */
    fun extract(p: PaneState, zip: File, mode: Int, other: PaneState) {
        val dest = when (mode) {
            0 -> FileOps.uniqueFile(p.dir, zip.nameWithoutExtension)
            1 -> p.dir
            else -> FileOps.uniqueFile(other.dir, zip.nameWithoutExtension)
        }
        longOp("Extracting") { ctl -> "Extracted " + FileOps.unzip(zip, dest, ctl::tick) + " file(s)" }
    }

    fun search(p: PaneState, q: String, content: Boolean) {
        val dir = p.dir
        longOp("Searching") { ctl ->
            val r = FileOps.search(dir, q, showHidden, content, ctl::tick)
            p.results = r; p.query = q; p.selected = emptySet()
            "${r.size} result(s) found"
        }
    }

    fun replaceInFiles(p: PaneState, find: String, repl: String, ic: Boolean) {
        val dir = p.dir
        longOp("Replacing") { ctl -> "Updated " + FileOps.replaceInFiles(dir, find, repl, ic, ctl::tick) + " file(s)" }
    }
}
