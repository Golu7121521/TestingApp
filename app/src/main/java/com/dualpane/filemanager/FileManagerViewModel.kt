package com.dualpane.filemanager

import android.os.Environment
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class PaneState(start: File) {
    var dir by mutableStateOf(start)
    var items by mutableStateOf(emptyList<File>())
    var selected by mutableStateOf(emptySet<String>())
    var results by mutableStateOf<List<File>?>(null)
    var query by mutableStateOf("")
    val shown: List<File> get() = results ?: items
}

class FileManagerViewModel : ViewModel() {
    val root: File = Environment.getExternalStorageDirectory()
    val panes = listOf(PaneState(root), PaneState(root))
    var active by mutableIntStateOf(0)
    var showHidden by mutableStateOf(false)
    var sort by mutableStateOf(SortMode.NAME)
    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf(false)
    var editing by mutableStateOf<File?>(null)

    fun refresh(p: PaneState) {
        viewModelScope.launch {
            val dir = p.dir
            val l = withContext(Dispatchers.IO) { FileOps.list(dir, showHidden, sort) }
            p.items = l
            if (p.results == null) {
                val paths = l.map { it.path }.toSet()
                p.selected = p.selected.filter { it in paths }.toSet()
            }
        }
    }

    fun refreshAll() { panes.forEach { refresh(it) } }

    fun navigate(p: PaneState, dir: File) {
        p.dir = dir; p.results = null; p.selected = emptySet(); refresh(p)
    }

    fun up(p: PaneState): Boolean {
        if (p.results != null) { p.results = null; p.selected = emptySet(); return true }
        if (p.dir.canonicalPath == root.canonicalPath) return false
        val parent = p.dir.parentFile ?: return false
        navigate(p, parent)
        return true
    }

    fun toggle(p: PaneState, f: File) {
        p.selected = if (f.path in p.selected) p.selected - f.path else p.selected + f.path
    }

    fun selectAll(p: PaneState) {
        val all = p.shown.map { it.path }.toSet()
        p.selected = if (p.selected.size == all.size) emptySet() else all
    }

    fun toggleHidden() { showHidden = !showHidden; refreshAll() }
    fun changeSort(m: SortMode) { sort = m; refreshAll() }

    private fun selectedFiles(p: PaneState) = p.shown.filter { it.path in p.selected }

    private fun validName(n: String): Boolean {
        val ok = n.isNotBlank() && !n.contains('/') && n != "." && n != ".."
        if (!ok) message = "Invalid name"
        return ok
    }

    private fun work(ok: String, block: () -> String?) {
        viewModelScope.launch {
            busy = true
            message = try { withContext(Dispatchers.IO) { block() } ?: ok }
            catch (e: Exception) { "Error: ${e.message ?: e.javaClass.simpleName}" }
            busy = false
            panes.forEach { p -> p.results = p.results?.filter { it.exists() }; p.selected = emptySet() }
            refreshAll()
        }
    }

    fun createFolder(p: PaneState, name: String) {
        if (!validName(name)) return
        val d = p.dir
        work("Folder created") {
            val f = File(d, name)
            if (f.exists()) error("Already exists")
            if (!f.mkdirs()) error("Could not create folder")
            null
        }
    }

    fun createFile(p: PaneState, name: String) {
        if (!validName(name)) return
        val d = p.dir
        work("File created") {
            val f = File(d, name)
            if (f.exists()) error("Already exists")
            if (!f.createNewFile()) error("Could not create file")
            null
        }
    }

    fun rename(p: PaneState, f: File, name: String) {
        if (!validName(name)) return
        work("Renamed") {
            val t = File(f.parentFile, name)
            if (t.exists()) error("A file with that name already exists")
            if (!f.renameTo(t)) error("Rename failed")
            null
        }
    }

    fun deleteSelected(p: PaneState) {
        val files = selectedFiles(p)
        if (files.isEmpty()) return
        work("Deleted ${files.size} item(s)") {
            files.forEach { if (!it.deleteRecursively()) error("Could not delete ${it.name}") }
            null
        }
    }

    fun copySelected(from: PaneState, to: PaneState) {
        val files = selectedFiles(from); val dst = to.dir
        if (files.isEmpty()) return
        work("Copied ${files.size} item(s) to other pane") { files.forEach { FileOps.copy(it, dst) }; null }
    }

    fun moveSelected(from: PaneState, to: PaneState) {
        val files = selectedFiles(from); val dst = to.dir
        if (files.isEmpty()) return
        work("Moved ${files.size} item(s) to other pane") { files.forEach { FileOps.move(it, dst) }; null }
    }

    fun zipSelected(p: PaneState, name: String) {
        if (!validName(name)) return
        val files = selectedFiles(p); val dir = p.dir
        val n = if (name.endsWith(".zip", true)) name else "$name.zip"
        work("Archive created: $n") { FileOps.zip(files, FileOps.uniqueFile(dir, n)); null }
    }

    fun unzip(p: PaneState, zip: File) {
        val dir = p.dir
        work("Extracted") {
            val n = FileOps.unzip(zip, FileOps.uniqueFile(dir, zip.nameWithoutExtension))
            "Extracted $n file(s)"
        }
    }

    fun search(p: PaneState, q: String) {
        val dir = p.dir
        viewModelScope.launch {
            busy = true
            try {
                val r = withContext(Dispatchers.IO) { FileOps.search(dir, q, showHidden) }
                p.results = r; p.query = q; p.selected = emptySet()
                message = "${r.size} result(s) found"
            } catch (e: Exception) { message = "Search failed: ${e.message}" }
            busy = false
        }
    }

    fun replaceInFiles(p: PaneState, find: String, repl: String, ignoreCase: Boolean) {
        val dir = p.dir
        work("Done") {
            val n = FileOps.replaceInFiles(dir, find, repl, ignoreCase)
            "Updated $n file(s)"
        }
    }
}
