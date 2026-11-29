package com.dualpane.filemanager

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class Highlight(val q: String, val ic: Boolean, val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (q.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val s = text.text
        val out = buildAnnotatedString {
            append(s)
            var i = s.indexOf(q, 0, ic)
            while (i >= 0) {
                addStyle(SpanStyle(background = color), i, i + q.length)
                i = s.indexOf(q, i + q.length, ic)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(file: File, onClose: () -> Unit, onMessage: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var original by remember { mutableStateOf<String?>(null) }
    var tv by remember { mutableStateOf(TextFieldValue("")) }
    var showFind by remember { mutableStateOf(false) }
    var find by remember { mutableStateOf("") }
    var repl by remember { mutableStateOf("") }
    var ignoreCase by remember { mutableStateOf(true) }
    var confirmExit by remember { mutableStateOf(false) }

    LaunchedEffect(file) {
        try {
            val t = withContext(Dispatchers.IO) { file.readText() }
            original = t; tv = TextFieldValue(t)
        } catch (e: Exception) { onMessage("Cannot read this file"); onClose() }
    }
    val loaded = original != null
    val dirty = loaded && tv.text != original
    val matches = remember(tv.text, find, ignoreCase, showFind) {
        if (showFind && find.isNotEmpty()) countOf(tv.text, find, ignoreCase) else 0
    }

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
        if (i >= 0) {
            tv = tv.copy(selection = TextRange(i, i + find.length))
            try { focus.requestFocus() } catch (_: Exception) {}
        } else onMessage("Not found")
    }

    fun replaceOne() {
        val a = tv.selection.min; val b = tv.selection.max
        if (find.isNotEmpty() && b > a && tv.text.substring(a, b).equals(find, ignoreCase)) {
            tv = TextFieldValue(tv.text.replaceRange(a, b, repl), TextRange(a + repl.length))
        }
        findNext()
    }

    fun replaceAll() {
        if (find.isEmpty()) return
        val n = matches
        tv = TextFieldValue(tv.text.replace(find, repl, ignoreCase))
        onMessage("$n replaced")
    }

    BackHandler { if (dirty) confirmExit = true else onClose() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(file.name + if (dirty) " •" else "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = { if (dirty) confirmExit = true else onClose() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showFind = !showFind }) { Icon(Icons.Filled.FindReplace, "Find and replace") }
                    IconButton(onClick = { save() }, enabled = dirty) { Icon(Icons.Filled.Save, "Save") }
                })
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            AnimatedVisibility(showFind, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(find, { find = it }, Modifier.weight(1f), label = { Text("Find") }, singleLine = true)
                        OutlinedTextField(repl, { repl = it }, Modifier.weight(1f), label = { Text("Replace with") }, singleLine = true)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                        Text("$matches match(es)", fontSize = 12.sp)
                        Spacer(Modifier.width(8.dp))
                        FilterChip(selected = !ignoreCase, onClick = { ignoreCase = !ignoreCase }, label = { Text("Match case") })
                        TextButton(onClick = { findNext() }) { Text("Next") }
                        TextButton(onClick = { replaceOne() }) { Text("Replace") }
                        TextButton(onClick = { replaceAll() }) { Text("Replace all") }
                    }
                }
            }
            if (!loaded) LinearProgressIndicator(Modifier.fillMaxWidth())
            else TextField(
                value = tv, onValueChange = { tv = it },
                modifier = Modifier.fillMaxSize().focusRequester(focus),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                visualTransformation = Highlight(
                    if (showFind) find else "", ignoreCase, MaterialTheme.colorScheme.tertiaryContainer),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
        }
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
