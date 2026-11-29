package com.dualpane.filemanager

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

sealed interface Dlg {
    object NewFile : Dlg
    object NewFolder : Dlg
    object Delete : Dlg
    object ZipName : Dlg
    object Search : Dlg
    object Replace : Dlg
    object Rename : Dlg
    data class Unzip(val file: File) : Dlg
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ManagerScreen(vm: FileManagerViewModel, onOpenFile: (File) -> Unit) {
    val snack = remember { SnackbarHostState() }
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    var menu by remember { mutableStateOf(false) }
    var newMenu by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val ap = vm.panes[vm.active]
    val other = vm.panes[1 - vm.active]
    val sel = ap.shown.filter { it.path in ap.selected }
    val single = sel.singleOrNull()

    LaunchedEffect(vm.message) { vm.message?.let { snack.showSnackbar(it); vm.message = null } }
    BackHandler {
        when {
            ap.selected.isNotEmpty() -> ap.selected = emptySet()
            vm.up(ap) -> {}
            else -> (ctx as? Activity)?.finish()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Crossfade(sel.size, label = "title") { n -> Text(if (n == 0) "Dual File Manager" else "$n selected") } },
                actions = {
                    IconButton(onClick = { dlg = Dlg.Search }) { Icon(Icons.Filled.Search, "Search") }
                    IconButton(onClick = { dlg = Dlg.Replace }) { Icon(Icons.Filled.FindReplace, "Replace in files") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (vm.showHidden) "Hide hidden files" else "Show hidden files") },
                                onClick = { menu = false; vm.toggleHidden() })
                            SortMode.values().forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("Sort by ${m.label}" + if (vm.sort == m) "  ✓" else "") },
                                    onClick = { menu = false; vm.changeSort(m) })
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp)) {
                    Box {
                        Action(Icons.Filled.Add, "New", true) { newMenu = true }
                        DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                            DropdownMenuItem(text = { Text("New file") }, onClick = { newMenu = false; dlg = Dlg.NewFile })
                            DropdownMenuItem(text = { Text("New folder") }, onClick = { newMenu = false; dlg = Dlg.NewFolder })
                        }
                    }
                    Action(Icons.Filled.ContentCopy, "Copy", sel.isNotEmpty()) { vm.copySelected(ap, other) }
                    Action(Icons.Filled.DriveFileMove, "Move", sel.isNotEmpty()) { vm.moveSelected(ap, other) }
                    Action(Icons.Filled.Delete, "Delete", sel.isNotEmpty()) { dlg = Dlg.Delete }
                    Action(Icons.Filled.DriveFileRenameOutline, "Rename", single != null) { dlg = Dlg.Rename }
                    Action(Icons.Filled.Archive, "Zip", sel.isNotEmpty()) { dlg = Dlg.ZipName }
                    Action(Icons.Filled.Unarchive, "Unzip", single?.extension.equals("zip", true)) { single?.let { dlg = Dlg.Unzip(it) } }
                    Action(Icons.Filled.SelectAll, "Select all", ap.shown.isNotEmpty()) { vm.selectAll(ap) }
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            AnimatedVisibility(vm.busy) { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            Row(Modifier.fillMaxSize()) {
                val click: (PaneState, File) -> Unit = { p, f ->
                    if (p.selected.isNotEmpty()) vm.toggle(p, f)
                    else if (f.isDirectory) vm.navigate(p, f)
                    else if (f.extension.equals("zip", true)) dlg = Dlg.Unzip(f)
                    else onOpenFile(f)
                }
                Pane(vm, 0, click)
                Pane(vm, 1, click)
            }
        }
    }

    when (val d = dlg) {
        null -> {}
        Dlg.NewFile -> TextInputDialog("New file", "File name", "", "Create", { dlg = null }) { dlg = null; vm.createFile(ap, it) }
        Dlg.NewFolder -> TextInputDialog("New folder", "Folder name", "", "Create", { dlg = null }) { dlg = null; vm.createFolder(ap, it) }
        Dlg.Rename -> single?.let { f ->
            TextInputDialog("Rename", "New name", f.name, "Rename", { dlg = null }) { dlg = null; vm.rename(ap, f, it) }
        } ?: run { dlg = null }
        Dlg.ZipName -> TextInputDialog("Create ZIP", "Archive name", "archive.zip", "Create", { dlg = null }) { dlg = null; vm.zipSelected(ap, it) }
        Dlg.Search -> TextInputDialog("Search in this folder", "File or folder name", "", "Search", { dlg = null }) { dlg = null; vm.search(ap, it) }
        Dlg.Delete -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Delete") },
            text = { Text("Delete ${sel.size} item(s)? This cannot be undone.") },
            confirmButton = { TextButton(onClick = { dlg = null; vm.deleteSelected(ap) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
        is Dlg.Unzip -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Extract ZIP") },
            text = { Text("Extract \"${d.file.name}\" into a new folder here?") },
            confirmButton = { TextButton(onClick = { dlg = null; vm.unzip(ap, d.file) }) { Text("Extract") } },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
        Dlg.Replace -> ReplaceDialog({ dlg = null }) { f, r, ic -> dlg = null; vm.replaceInFiles(ap, f, r, ic) }
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val a by animateFloatAsState(if (enabled) 1f else 0.35f, label = "alpha")
    Column(
        Modifier.width(72.dp).alpha(a).clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label)
        Text(label, fontSize = 11.sp, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RowScope.Pane(vm: FileManagerViewModel, index: Int, onClickFile: (PaneState, File) -> Unit) {
    val p = vm.panes[index]
    val isActive = vm.active == index
    val border by animateColorAsState(
        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        tween(250), label = "border")
    val bw by animateDpAsState(if (isActive) 2.dp else 1.dp, label = "bw")
    val shape = RoundedCornerShape(14.dp)

    Column(
        Modifier.weight(1f).fillMaxHeight().padding(4.dp).clip(shape).border(bw, border, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.active = index }
    ) {
        Row(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isActive) 1f else 0.5f))
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.active = index; vm.up(p) }, modifier = Modifier.size(34.dp)) {
                Icon(if (p.results != null) Icons.Filled.Close else Icons.Filled.ArrowUpward, "Up", Modifier.size(18.dp))
            }
            Text(
                if (p.results != null) "Results: ${p.query}" else "Storage" + p.dir.path.removePrefix(vm.root.path),
                fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Crossfade(p.dir.path + "|" + (p.results != null), animationSpec = tween(220), label = "list") { _ ->
            val list = p.shown
            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), Alignment.Center) {
                    Text(if (p.results != null) "No results" else "Empty folder",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(list, key = { it.path }) { f ->
                        FileRow(
                            f, f.path in p.selected, if (p.results != null) f.parent?.removePrefix(vm.root.path) else null,
                            Modifier.animateItemPlacement(),
                            onClick = { vm.active = index; onClickFile(p, f) },
                            onLong = { vm.active = index; vm.toggle(p, f) })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileRow(f: File, selected: Boolean, parentInfo: String?, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val bg by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, label = "bg")
    val scale by animateFloatAsState(if (selected) 1.15f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "scale")
    val info = remember(f.path, f.lastModified()) {
        val d = FileOps.formatDate(f.lastModified())
        if (f.isDirectory) d else FileOps.formatSize(f.length()) + " · " + d
    }
    Row(
        modifier.fillMaxWidth().background(bg).combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(30.dp).scale(scale), Alignment.Center) {
            Crossfade(selected, label = "icon") { s ->
                if (s) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                else Icon(iconFor(f), null, tint = if (f.isDirectory) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(parentInfo?.ifEmpty { "/" } ?: info, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun iconFor(f: File): ImageVector {
    if (f.isDirectory) return Icons.Filled.Folder
    return when (f.extension.lowercase()) {
        "zip", "rar", "7z", "tar", "gz" -> Icons.Filled.FolderZip
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> Icons.Filled.Image
        "mp3", "wav", "ogg", "flac", "m4a" -> Icons.Filled.AudioFile
        "mp4", "mkv", "avi", "mov", "webm" -> Icons.Filled.VideoFile
        "txt", "md", "json", "xml", "html", "css", "js", "kt", "java", "py", "log", "csv", "yml", "yaml" -> Icons.Filled.Description
        "apk" -> Icons.Filled.Android
        "pdf" -> Icons.Filled.PictureAsPdf
        else -> Icons.Filled.InsertDriveFile
    }
}

@Composable
fun TextInputDialog(title: String, label: String, initial: String, confirm: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onOk(text.trim()) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun ReplaceDialog(onDismiss: () -> Unit, onOk: (String, String, Boolean) -> Unit) {
    var find by remember { mutableStateOf("") }
    var repl by remember { mutableStateOf("") }
    var ic by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Replace in files") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Applies to all text files in the current folder and its subfolders.", fontSize = 12.sp)
                OutlinedTextField(find, { find = it }, label = { Text("Find") }, singleLine = true)
                OutlinedTextField(repl, { repl = it }, label = { Text("Replace with") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(ic, { ic = it }); Text("Ignore case")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onOk(find, repl, ic) }, enabled = find.isNotEmpty()) { Text("Replace all") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}
