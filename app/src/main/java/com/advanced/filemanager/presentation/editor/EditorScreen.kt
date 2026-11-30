@file:OptIn(ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.editor

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.advanced.filemanager.data.model.AppSettings
import com.advanced.filemanager.presentation.components.ConfirmDialog
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.NameDialog
import com.advanced.filemanager.presentation.components.appBarColors
import com.advanced.filemanager.filesystem.FileOps
import java.io.File

private class MatchHighlighter(
    val ranges: List<IntRange>,
    val current: Int,
    val other: Color,
    val cur: Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (ranges.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val b = AnnotatedString.Builder(text)
        val from = (current - 1500).coerceAtLeast(0)
        val to = (from + 3000).coerceAtMost(ranges.size)
        for (i in from until to) {
            val r = ranges[i]
            if (r.last < text.length) b.addStyle(SpanStyle(background = if (i == current) cur else other), r.first, r.last + 1)
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }
}

@Composable
fun EditorScreen(path: String, vm: EditorViewModel, settings: AppSettings, onBack: () -> Unit) {
    LaunchedEffect(path) { vm.load(File(path)) }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) {
        vm.message?.let { snackbar.showSnackbar(it); vm.message = null }
    }
    var menu by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    var overwrite by remember { mutableStateOf(false) }
    var saveAs by remember { mutableStateOf(false) }
    var saveAsConfirm by remember { mutableStateOf<File?>(null) }
    var rename by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val appDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val dark = vm.darkEditor ?: appDark
    val bg = if (dark) Color(0xFF1E1E1E) else Color.White
    val fg = if (dark) Color(0xFFD4D4D4) else Color(0xFF1B1B1B)

    BackHandler { if (vm.dirty) discard = true else onBack() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = {
                    IconButton(onClick = { if (vm.dirty) discard = true else onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = {
                    Text(
                        (if (vm.dirty) "\u25CF " else "") + (vm.file?.name ?: File(path).name),
                        maxLines = 1, style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    IconButton(onClick = { vm.undo() }, enabled = vm.undoCount > 0) { Icon(Icons.AutoMirrored.Filled.Undo, "Undo") }
                    IconButton(onClick = { vm.redo() }, enabled = vm.redoCount > 0) { Icon(Icons.AutoMirrored.Filled.Redo, "Redo") }
                    IconButton(onClick = { vm.findOpen = !vm.findOpen; vm.recompute() }) { Icon(Icons.Default.FindReplace, "Find and replace") }
                    IconButton(onClick = { if (settings.confirmOverwrite) overwrite = true else vm.save() }, enabled = vm.dirty && !vm.readOnly) {
                        Icon(Icons.Default.Save, "Save")
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Save As...") }, onClick = { menu = false; saveAs = true })
                            DropdownMenuItem(text = { Text("Rename file") }, onClick = { menu = false; rename = true })
                            DropdownMenuItem(text = { Text("Select all") }, onClick = { menu = false; vm.selectAll() })
                            DropdownMenuItem(text = { Text("Copy") }, onClick = {
                                menu = false
                                if (vm.value.selection.collapsed) vm.message = "Select some text first." else clipboard.setText(AnnotatedString(vm.selectedText()))
                            })
                            DropdownMenuItem(text = { Text("Cut") }, onClick = {
                                menu = false
                                if (vm.value.selection.collapsed) vm.message = "Select some text first."
                                else { clipboard.setText(AnnotatedString(vm.selectedText())); vm.deleteSelection() }
                            })
                            DropdownMenuItem(text = { Text("Paste") }, onClick = {
                                menu = false
                                clipboard.getText()?.text?.let { vm.insertAtSelection(it) }
                            })
                            DropdownMenuItem(text = { Text(if (vm.wrap) "Word wrap: on" else "Word wrap: off") }, onClick = { menu = false; vm.wrap = !vm.wrap })
                            DropdownMenuItem(text = { Text(if (vm.lineNumbers) "Line numbers: on" else "Line numbers: off") }, onClick = { menu = false; vm.lineNumbers = !vm.lineNumbers })
                            DropdownMenuItem(text = { Text(if (dark) "Switch to light editor theme" else "Switch to dark editor theme") }, onClick = { menu = false; vm.darkEditor = !dark })
                            DropdownMenuItem(text = { Text("Increase font size") }, onClick = { vm.fontSize = (vm.fontSize + 1f).coerceAtMost(32f) })
                            DropdownMenuItem(text = { Text("Decrease font size") }, onClick = { vm.fontSize = (vm.fontSize - 1f).coerceAtLeast(8f) })
                        }
                    }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            when {
                vm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                vm.error != null -> EmptyState(Icons.Default.Warning, "Cannot open file", vm.error)
                else -> {
                    if (vm.findOpen) FindBar(vm)
                    if (vm.readOnly) {
                        Text(
                            "Read-only preview (file is larger than 1 MB)",
                            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.errorContainer).padding(6.dp),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    EditorBody(vm, bg, fg)
                }
            }
        }
    }

    if (discard) ConfirmDialog(
        "Discard changes?", "You have unsaved changes. If you leave now they will be lost.", "Discard",
        onConfirm = onBack, onDismiss = { discard = false }
    )
    if (overwrite) ConfirmDialog(
        "Overwrite original file?", "\"${vm.file?.name ?: ""}\" will be replaced with your edited version.", "Overwrite",
        onConfirm = { vm.save() }, onDismiss = { overwrite = false }
    )
    if (saveAs) NameDialog(
        title = "Save As", initial = vm.file?.name ?: "", confirmText = "Save",
        validate = { FileOps.validateName(it) },
        onConfirm = { name ->
            saveAs = false
            val t = vm.saveAsTarget(name)
            if (t != null) { if (t.exists() && t != vm.file) saveAsConfirm = t else vm.save(t) }
        },
        onDismiss = { saveAs = false }
    )
    saveAsConfirm?.let { t ->
        ConfirmDialog(
            "Replace existing file?", "\"${t.name}\" already exists and will be overwritten.", "Replace",
            onConfirm = { vm.save(t) }, onDismiss = { saveAsConfirm = null }
        )
    }
    if (rename) NameDialog(
        title = "Rename file", initial = vm.file?.name ?: "", confirmText = "Rename",
        validate = { FileOps.validateName(it) },
        onConfirm = { name -> rename = false; vm.rename(name) },
        onDismiss = { rename = false }
    )
}

@Composable
private fun FindBar(vm: EditorViewModel) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).padding(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = vm.query,
                onValueChange = { vm.query = it; vm.recompute() },
                singleLine = true,
                placeholder = { Text("Find") },
                modifier = Modifier.weight(1f)
            )
            Text(
                if (vm.matches.isEmpty()) "0" else "${vm.matchIndex + 1}/${vm.matches.size}",
                Modifier.padding(horizontal = 6.dp), style = MaterialTheme.typography.labelMedium
            )
            IconButton(onClick = { vm.previous() }) { Icon(Icons.Default.KeyboardArrowUp, "Previous match") }
            IconButton(onClick = { vm.next() }) { Icon(Icons.Default.KeyboardArrowDown, "Next match") }
            IconButton(onClick = { vm.findOpen = false; vm.recompute() }) { Icon(Icons.Default.Close, "Close find") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = vm.opts.caseSensitive, onClick = { vm.opts = vm.opts.copy(caseSensitive = !vm.opts.caseSensitive); vm.recompute() }, label = { Text("Aa") })
            FilterChip(selected = vm.opts.wholeWord, onClick = { vm.opts = vm.opts.copy(wholeWord = !vm.opts.wholeWord); vm.recompute() }, label = { Text("Word") })
            FilterChip(selected = vm.opts.regex, onClick = { vm.opts = vm.opts.copy(regex = !vm.opts.regex); vm.recompute() }, label = { Text("Regex") })
            FilterChip(selected = vm.showReplace, onClick = { vm.showReplace = !vm.showReplace }, label = { Text("Replace") })
        }
        if (vm.regexError != null) Text(vm.regexError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        if (vm.showReplace) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = vm.replacement, onValueChange = { vm.replacement = it }, singleLine = true,
                    placeholder = { Text("Replace with") }, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { vm.replaceCurrent() }, enabled = vm.matches.isNotEmpty()) { Text("Replace") }
                TextButton(onClick = { vm.replaceAll() }, enabled = vm.matches.isNotEmpty()) { Text("All") }
            }
        }
    }
}

@Composable
private fun EditorBody(vm: EditorViewModel, bg: Color, fg: Color) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize().background(bg)) {
        val vScroll = rememberScrollState()
        val hScroll = rememberScrollState()
        var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
        val text = vm.value.text
        val starts = remember(text) {
            val l = ArrayList<Int>()
            l.add(0)
            for (i in text.indices) if (text[i] == '\n') l.add(i + 1)
            l.toIntArray()
        }
        val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = vm.fontSize.sp, color = fg, lineHeight = (vm.fontSize * 1.4f).sp)
        val digits = starts.size.toString().length
        val gutterW = if (vm.lineNumbers) with(density) { (digits * vm.fontSize.sp.toPx() * 0.62f + 14.dp.toPx()).toDp() } else 0.dp
        val viewportPx = with(density) { maxHeight.toPx() }
        val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textAlign = Paint.Align.RIGHT } }
        val highlighter = MatchHighlighter(vm.matches, vm.matchIndex, Color(0x66FFD54F), Color(0xAAFF9800))
        val boxMaxWidth = maxWidth
        val boxMaxHeight = maxHeight

        LaunchedEffect(vm.jumpTick) {
            val lay = layout ?: return@LaunchedEffect
            if (vm.jumpTick == 0) return@LaunchedEffect
            val offset = vm.value.selection.min.coerceIn(0, text.length)
            val line = lay.getLineForOffset(offset)
            vScroll.animateScrollTo((lay.getLineTop(line) - viewportPx / 3f).toInt().coerceAtLeast(0))
        }

        Row(
            Modifier.fillMaxWidth().verticalScroll(vScroll).heightIn(min = maxHeight).padding(vertical = 8.dp)
        ) {
            if (vm.lineNumbers) {
                val lay = layout
                val h = with(density) { (lay?.size?.height ?: 0).toDp() }
                val numColor = fg.copy(alpha = 0.45f).toArgb()
                Canvas(Modifier.width(gutterW).height(h.coerceAtLeast(1.dp))) {
                    val l = layout ?: return@Canvas
                    paint.color = numColor
                    paint.textSize = vm.fontSize.sp.toPx()
                    val top = vScroll.value.toFloat() - 40f
                    val bottom = vScroll.value + viewportPx + 40f
                    val first = l.getLineForVerticalPosition(top.coerceAtLeast(0f))
                    val last = l.getLineForVerticalPosition(bottom.coerceAtMost(l.size.height.toFloat()))
                    drawIntoCanvas { c ->
                        for (i in first..last) {
                            val ls = l.getLineStart(i)
                            if (ls == 0 || (ls <= text.length && text[ls - 1] == '\n')) {
                                val n = java.util.Arrays.binarySearch(starts, ls)
                                if (n >= 0) c.nativeCanvas.drawText((n + 1).toString(), size.width - 8.dp.toPx(), l.getLineBaseline(i), paint)
                            }
                        }
                    }
                }
            }
            Box(Modifier.weight(1f).then(if (vm.wrap) Modifier else Modifier.horizontalScroll(hScroll))) {
                BasicTextField(
                    value = vm.value,
                    onValueChange = { vm.onChange(it) },
                    readOnly = vm.readOnly,
                    textStyle = style,
                    cursorBrush = SolidColor(fg),
                    visualTransformation = highlighter,
                    onTextLayout = { layout = it },
                    modifier = (if (vm.wrap) Modifier.fillMaxWidth() else Modifier.widthIn(min = boxMaxWidth - gutterW))
                        .heightIn(min = boxMaxHeight)
                        .padding(horizontal = 6.dp)
                )
            }
        }
    }
}

