package com.advanced.filemanager.presentation.editor

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.advanced.filemanager.filesystem.FileOps
import com.advanced.filemanager.filesystem.FileOpsException
import com.advanced.filemanager.filesystem.LoadedText
import com.advanced.filemanager.filesystem.TextIO
import com.advanced.filemanager.filesystem.TextSearch
import com.advanced.filemanager.filesystem.TextSearchOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.regex.PatternSyntaxException
import kotlin.coroutines.cancellation.CancellationException

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    var file by mutableStateOf<File?>(null)
        private set
    var value by mutableStateOf(TextFieldValue(""))
        private set
    var loading by mutableStateOf(true)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var readOnly by mutableStateOf(false)
        private set
    var dirty by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)

    var wrap by mutableStateOf(true)
    var lineNumbers by mutableStateOf(true)
    var darkEditor by mutableStateOf<Boolean?>(null)
    var fontSize by mutableFloatStateOf(14f)

    var findOpen by mutableStateOf(false)
    var showReplace by mutableStateOf(false)
    var query by mutableStateOf("")
    var replacement by mutableStateOf("")
    var opts by mutableStateOf(TextSearchOptions())
    var matches by mutableStateOf<List<IntRange>>(emptyList())
        private set
    var matchIndex by mutableIntStateOf(-1)
        private set
    var regexError by mutableStateOf<String?>(null)
        private set
    var jumpTick by mutableIntStateOf(0)
        private set
    var undoCount by mutableIntStateOf(0)
        private set
    var redoCount by mutableIntStateOf(0)
        private set

    private var meta: LoadedText? = null
    private var original = ""
    private var loadedPath: String? = null
    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()
    private var lastPush = 0L

    fun load(f: File) {
        if (loadedPath == f.absolutePath) return
        loadedPath = f.absolutePath
        viewModelScope.launch {
            loading = true
            error = null
            try {
                val r = withContext(Dispatchers.IO) {
                    if (!f.exists()) throw FileOpsException("File not found.")
                    if (TextIO.isBinary(f)) throw FileOpsException("This looks like a binary file. The editor does not modify binary files.")
                    TextIO.load(f)
                }
                meta = r
                original = r.text
                file = f
                readOnly = r.truncated
                value = TextFieldValue(r.text)
                dirty = false
                if (r.truncated) message = "File is larger than 1 MB. Showing the first part in read-only mode."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Cannot open this file."
            } finally {
                loading = false
            }
        }
    }

    private fun pushUndo(v: TextFieldValue) {
        undoStack.addLast(v)
        val limit = if (v.text.length > 200_000) 10 else 100
        while (undoStack.size > limit) undoStack.removeFirst()
        lastPush = System.currentTimeMillis()
        undoCount = undoStack.size
    }

    fun onChange(nv: TextFieldValue) {
        if (readOnly) {
            value = value.copy(selection = nv.selection)
            return
        }
        if (nv.text != value.text) {
            if (System.currentTimeMillis() - lastPush > 700 || undoStack.isEmpty()) pushUndo(value)
            redoStack.clear()
            redoCount = 0
            value = nv
            dirty = nv.text != original
            if (findOpen) recompute()
        } else {
            value = nv
        }
    }

    private fun setText(newText: String, cursor: Int) {
        pushUndo(value)
        redoStack.clear()
        redoCount = 0
        value = TextFieldValue(newText, TextRange(cursor.coerceIn(0, newText.length)))
        dirty = newText != original
    }

    private fun sync() {
        dirty = value.text != original
        undoCount = undoStack.size
        redoCount = redoStack.size
        recompute()
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(value)
        value = prev
        sync()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(value)
        value = next
        sync()
    }

    fun selectAll() { value = value.copy(selection = TextRange(0, value.text.length)) }

    fun insertAtSelection(text: String) {
        if (readOnly) return
        val s = value.selection
        val t = value.text
        setText(t.substring(0, s.min) + text + t.substring(s.max), s.min + text.length)
        if (findOpen) recompute()
    }

    fun deleteSelection() {
        if (readOnly) return
        val s = value.selection
        if (s.collapsed) return
        val t = value.text
        setText(t.substring(0, s.min) + t.substring(s.max), s.min)
        if (findOpen) recompute()
    }

    fun selectedText(): String = value.text.substring(value.selection.min, value.selection.max)

    // ----- find & replace -----
    fun recompute() {
        if (!findOpen || query.isEmpty()) {
            matches = emptyList(); matchIndex = -1; regexError = null
            return
        }
        try {
            matches = TextSearch.findAll(value.text, query, opts).take(100_000)
            regexError = null
            val cursor = value.selection.min
            val idx = matches.indexOfFirst { it.first >= cursor }
            matchIndex = if (matches.isEmpty()) -1 else if (idx < 0) 0 else idx
        } catch (e: PatternSyntaxException) {
            matches = emptyList(); matchIndex = -1
            regexError = e.description ?: "Invalid regular expression"
        }
    }

    private fun selectCurrent() {
        val r = matches.getOrNull(matchIndex) ?: return
        value = value.copy(selection = TextRange(r.first, r.last + 1))
        jumpTick++
    }

    fun next() {
        if (matches.isEmpty()) return
        matchIndex = (matchIndex + 1) % matches.size
        selectCurrent()
    }

    fun previous() {
        if (matches.isEmpty()) return
        matchIndex = if (matchIndex <= 0) matches.size - 1 else matchIndex - 1
        selectCurrent()
    }

    fun replaceCurrent() {
        if (readOnly) { message = "This file is read-only."; return }
        val r = matches.getOrNull(matchIndex) ?: return
        try {
            val newText = TextSearch.replaceAt(value.text, r, query, replacement, opts) ?: return
            val cursor = r.first + (newText.length - value.text.length + (r.last - r.first + 1))
            setText(newText, cursor)
            recompute()
            if (matches.isNotEmpty()) selectCurrent()
        } catch (e: PatternSyntaxException) {
            regexError = e.description
        }
    }

    fun replaceAll() {
        if (readOnly) { message = "This file is read-only."; return }
        try {
            val (t, n) = TextSearch.replaceAll(value.text, query, replacement, opts)
            if (n == 0) { message = "No matches found."; return }
            setText(t, 0)
            recompute()
            message = "Replaced $n occurrence(s)."
        } catch (e: PatternSyntaxException) {
            regexError = e.description
        }
    }

    // ----- file actions -----
    fun save(target: File? = null) {
        val f = target ?: file ?: return
        val m = meta ?: return
        if (readOnly) { message = "This file is read-only (too large to edit)."; return }
        val text = value.text
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { TextIO.save(f, text, m.charset, m.hasBom, m.crlf) }
                file = f
                loadedPath = f.absolutePath
                original = text
                dirty = value.text != original
                message = "Saved \"${f.name}\"."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Save failed."
            }
        }
    }

    fun saveAsTarget(name: String): File? {
        val err = FileOps.validateName(name)
        if (err != null) { message = err; return null }
        val parent = file?.absoluteFile?.parentFile ?: return null
        return File(parent, name)
    }

    fun rename(newName: String) {
        val f = file ?: return
        viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.IO) { FileOps.rename(f, newName) }
                file = r
                loadedPath = r.absolutePath
                message = "Renamed to \"${r.name}\"."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Rename failed."
            }
        }
    }
}
