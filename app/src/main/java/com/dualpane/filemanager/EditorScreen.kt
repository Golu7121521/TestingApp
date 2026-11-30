@file:OptIn(ExperimentalMaterial3Api::class)

package com.dualpane.filemanager

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private object Syntax {
    private val kw = "fun|val|var|class|object|interface|import|package|return|if|else|when|for|while|do|break|continue|try|catch|" +
        "finally|throw|new|null|true|false|this|super|private|public|protected|static|final|void|int|long|float|double|boolean|" +
        "def|self|None|True|False|from|as|in|is|not|and|or|lambda|function|const|let|async|await|export|default|switch|case|" +
        "enum|struct|impl|fn|pub|use|mod|match|mut|echo|fi|then|done|elif|extends|implements|override|abstract|string|char|" +
        "byte|short|include|define|namespace|using|typeof|instanceof|with|yield|pass|raise|except|del|global|assert"
    private val re = Regex(
        """(/\*[\s\S]*?\*/)|(<!--[\s\S]*?-->)|(//[^\n]*)|(#[^\n]*)|("(?:\\.|[^"\\\n])*")|('(?:\\.|[^'\\\n])*')|(\b\d+(?:\.\d+)?\b)|(\b(?:$kw)\b)"""
    )
    private val plain = setOf("txt", "md", "log", "csv", "srt", "lrc", "")
    private val hashExt = setOf("py", "sh", "yml", "yaml", "properties", "conf", "ini", "toml", "rb", "env", "gitignore", "cfg")

    fun apply(b: AnnotatedString.Builder, s: String, ext: String, c: MtColors) {
        if (ext in plain) return
        for (m in re.findAll(s)) {
            val g = m.groups
            val color: Color? = when {
                g[1] != null || g[2] != null || g[3] != null -> c.cComment
                g[4] != null -> if (ext in hashExt) c.cComment else null
                g[5] != null || g[6] != null -> c.cString
                g[7] != null -> c.cNumber
                else -> c.cKeyword
            }
            if (color != null) b.addStyle(SpanStyle(color = color), m.range.first, m.range.last + 1)
        }
    }
}

private class CodeTransform(
    val ext: String, val q: String, val ic: Boolean, val c: MtColors, val matchBg: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val s = text.text
        val out = buildAnnotatedString {
            append(s)
            if (s.length < 100_000) Syntax.apply(this, s, ext, c)
            if (q.isNotEmpty()) {
                var i = s.indexOf(q, 0, ic)
                while (i >= 0) { addStyle(SpanStyle(background = matchBg), i, i + q.length); i = s.indexOf(q, i + q.length, ic) }
            }
        }
        return TransformedText(out, OffsetMapping.Identity)
    }
}

private fun countOf(text: String, q: String, ic: Boolean): Int {
    var n = 0; var i = text.indexOf(q, 0, ic)
    while (i >= 0) { n++; i = text.indexOf(q, i + q.length, ic) }
    return n
}

@Composable
fun EditorScreen(file: File, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val c = LocalMt.current
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var original by remember { mutableStateOf<String?>(null) }
    var tv by remember { mutableStateOf(TextFieldValue("")) }
    val undo = remember { ArrayDeque<TextFieldValue>() }
    val redo = remember { ArrayDeque<TextFieldValue>() }
    var stackVer by remember { mutableIntStateOf(0) }
    var lastPush by remember { mutableLongStateOf(0L) }
    var showFind by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var repl by remember { mutableStateOf("") }
    var ignoreCase by remember { mutableStateOf(true) }
    var confirmExit by remember { mutableStateOf(false) }
    var showGoto by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    LaunchedEffect(file) {
        try {
            val t = withContext(Dispatchers.IO) { file.readText() }
            original = t; tv = TextFieldValue(t)
        } catch (e: Exception) { onMessage("Cannot read this file"); onClose() }
    }
    val loaded = original != null
    val dirty = loaded && tv.text != original
    val canUndo = stackVer.let { undo.isNotEmpty() }
    val canRedo = stackVer.let { redo.isNotEmpty() }
    val matches = remember(tv.text, find, ignoreCase, showFind) {
        if (showFind && find.isNotEmpty()) countOf(tv.text, find, ignoreCase) else 0
    }

    fun focusEditor() { try { focus.requestFocus() } catch (_: Exception) {} }

    fun edit(n: TextFieldValue) {
        if (n.text != tv.text) {
            val now = SystemClock.uptimeMillis()
            if (undo.isEmpty() || now - lastPush > 700) {
                undo.addLast(tv)
                if (undo.size > 200) undo.removeFirst()
            }
            lastPush = now; redo.clear(); stackVer++
        }
        tv = n
    }

    fun doUndo() { if (undo.isNotEmpty()) { redo.addLast(tv); tv = undo.removeLast(); stackVer++ } }
    fun doRedo() { if (redo.isNotEmpty()) { undo.addLast(tv); tv = redo.removeLast(); stackVer++ } }

    fun save(after: () -> Unit = {}) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { file.writeText(tv.text) }
                original = tv.text; onMessage("Saved"); after()
            } catch (e: Exception) { onMessage("Save failed: ${e.message}") }
        }
    }

    fun findNext() {
        if (find.isEmpty()) return
        val t = tv.text
        var i = t.indexOf(find, tv.selection.max, ignoreCase)
        if (i < 0) i = t.indexOf(find, 0, ignoreCase)
        if (i >= 0) { tv = tv.copy(selection = TextRange(i, i + find.length)); focusEditor() } else onMessage("Not found")
    }

    fun replaceOne() {
        val a = tv.selection.min; val b = tv.selection.max
        if (find.isNotEmpty() && b > a && tv.text.substring(a, b).equals(find, ignoreCase)) {
            edit(TextFieldValue(tv.text.replaceRange(a, b, repl), TextRange(a + repl.length)))
        }
        findNext()
    }

    fun replaceAll() {
        if (find.isEmpty()) return
        val n = matches
        edit(TextFieldValue(tv.text.replace(find, repl, ignoreCase)))
        onMessage("$n replaced")
    }

    fun insert(s: String) {
        val a = tv.selection.min; val b = tv.selection.max
        edit(TextFieldValue(tv.text.replaceRange(a, b, s), TextRange(a + s.length)))
        focusEditor()
    }

    fun gotoLine(n: Int) {
        val t = tv.text
        var off = 0; var line = 1
        while (line < n) { val i = t.indexOf('\n', off); if (i < 0) break; off = i + 1; line++ }
        tv = tv.copy(selection = TextRange(off)); focusEditor()
    }

    BackHandler { if (dirty) confirmExit = true else onClose() }

    Column(Modifier.fillMaxSize().background(c.editorBg).imePadding()) {
        MtTopBar(
            title = file.name + if (dirty) " •" else "",
            subtitle = file.parent ?: "",
            navIcon = Icons.AutoMirrored.Filled.ArrowBack,
            onNav = { if (dirty) confirmExit = true else onClose() }
        ) {
            IconButton(onClick = { doUndo() }, enabled = canUndo) { Icon(Icons.Filled.Undo, "Undo") }
            IconButton(onClick = { doRedo() }, enabled = canRedo) { Icon(Icons.Filled.Redo, "Redo") }
            IconButton(onClick = { showFind = !showFind }) { Icon(Icons.Filled.FindReplace, "Find and replace") }
            IconButton(onClick = { save() }, enabled = dirty) { Icon(Icons.Filled.Save, "Save") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Go to line") }, onClick = { menu = false; showGoto = true })
                    DropdownMenuItem(text = { Text("Select all") }, onClick = { menu = false; tv = tv.copy(selection = TextRange(0, tv.text.length)); focusEditor() })
                }
            }
        }

        AnimatedVisibility(showFind, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(Modifier.background(c.bg).padding(horizontal = 8.dp, vertical = 4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(find, { find = it }, Modifier.weight(1f), label = { Text("Find") }, singleLine = true)
                    OutlinedTextField(repl, { repl = it }, Modifier.weight(1f), label = { Text("Replace with") }, singleLine = true)
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                    Text("$matches match(es)", fontSize = 12.sp, color = c.text)
                    Row(Modifier.clickable { ignoreCase = !ignoreCase }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = !ignoreCase, onCheckedChange = { ignoreCase = !it }); Text("Match case", fontSize = 12.sp, color = c.text)
                    }
                    TextButton(onClick = { findNext() }) { Text("Next") }
                    TextButton(onClick = { replaceOne() }) { Text("Replace") }
                    TextButton(onClick = { replaceAll() }) { Text("Replace all") }
                }
            }
        }

        if (!loaded) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        else {
            val mono = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, lineHeight = 19.sp, color = c.text)
            val lines = remember(tv.text) { tv.text.count { it == '\n' } + 1 }
            val gutter = remember(lines) { (1..lines).joinToString("\n") }
            Row(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(
                    gutter, style = mono.copy(color = c.sub, textAlign = TextAlign.End),
                    modifier = Modifier.background(c.gutterBg).defaultMinSize(minHeight = 400.dp).padding(horizontal = 8.dp))
                Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    BasicTextField(
                        value = tv, onValueChange = { edit(it) }, textStyle = mono, softWrap = false,
                        cursorBrush = SolidColor(c.accent),
                        visualTransformation = CodeTransform(
                            file.extension.lowercase(), if (showFind) find else "", ignoreCase, c, c.sel),
                        modifier = Modifier.defaultMinSize(minWidth = 300.dp, minHeight = 400.dp)
                            .focusRequester(focus).padding(horizontal = 8.dp))
                }
            }
        }

        Row(Modifier.fillMaxWidth().background(c.bottom).horizontalScroll(rememberScrollState())) {
            listOf("Tab" to "    ", "(" to "(", ")" to ")", "{" to "{", "}" to "}", "[" to "[", "]" to "]", "<" to "<", ">" to ">",
                "\"" to "\"", "'" to "'", ";" to ";", "=" to "=", "/" to "/", "\\" to "\\", "*" to "*", "+" to "+", "-" to "-",
                "_" to "_", ":" to ":", "#" to "#", "$" to "$", "&" to "&", "|" to "|", "!" to "!", "?" to "?").forEach { (label, ins) ->
                Box(Modifier.defaultMinSize(minWidth = 40.dp).clickable { insert(ins) }.padding(horizontal = 10.dp, vertical = 10.dp), Alignment.Center) {
                    Text(label, color = c.bottomIcon, fontFamily = FontFamily.Monospace, fontSize = 15.sp)
                }
            }
        }
    }

    if (showGoto) TextInputDialog("Go to line", "Line number", "", "Go", { showGoto = false }) {
        showGoto = false; it.toIntOrNull()?.let { n -> gotoLine(n) }
    }

    if (confirmExit) AlertDialog(
        onDismissRequest = { confirmExit = false },
        title = { Text("Unsaved changes") },
        text = { Text("Save changes before closing?") },
        confirmButton = { TextButton(onClick = { confirmExit = false; save { onClose() } }) { Text("Save") } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmExit = false }) { Text("Cancel") }
                TextButton(onClick = { confirmExit = false; onClose() }) { Text("Discard") }
            }
        })
}
