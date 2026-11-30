@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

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
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class Host(
    val openExternal: (File) -> Unit,
    val install: (File) -> Unit,
    val share: (List<File>) -> Unit,
    val edit: (File) -> Unit
)

sealed interface Dlg {
    object NewFile : Dlg
    object NewFolder : Dlg
    object Delete : Dlg
    object ZipName : Dlg
    object Search : Dlg
    object Replace : Dlg
    object Rename : Dlg
    object GoTo : Dlg
    object Settings : Dlg
    data class Props(val files: List<File>) : Dlg
    data class FileMenu(val file: File) : Dlg
    data class Extract(val file: File) : Dlg
}

@Composable
fun ManagerScreen(vm: FileManagerViewModel, host: Host) {
    val c = LocalMt.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val snack = remember { SnackbarHostState() }
    var dlg by remember { mutableStateOf<Dlg?>(null) }
    var menu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var newMenu by remember { mutableStateOf(false) }

    val ap = vm.panes[vm.active]
    val other = vm.panes[1 - vm.active]
    val sel = ap.shown.filter { it.path in ap.selected }
    val selecting = sel.isNotEmpty()
    val single = sel.singleOrNull()

    LaunchedEffect(vm.message) { vm.message?.let { snack.showSnackbar(it); vm.message = null } }
    BackHandler {
        when {
            selecting -> ap.selected = emptySet()
            vm.up(ap, true) -> {}
            else -> (ctx as? Activity)?.finish()
        }
    }
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }

    val onFileClick: (PaneState, File) -> Unit = { p, f ->
        if (p.selected.isNotEmpty()) vm.toggle(p, f)
        else when (FileOps.kind(f)) {
            Kind.DIR -> vm.navigate(p, f)
            Kind.TEXT -> host.edit(f)
            Kind.IMAGE, Kind.VIDEO, Kind.AUDIO, Kind.PDF -> host.openExternal(f)
            else -> dlg = Dlg.FileMenu(f)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Dual File Manager", fontSize = 20.sp, modifier = Modifier.padding(20.dp))
                    fun go(f: File) { scope.launch { drawer.close() }; vm.navigate(ap, f) }
                    DrawerItem(Icons.Filled.PhoneAndroid, "Internal storage") { go(vm.root) }
                    val cards = remember {
                        File("/storage").listFiles()?.filter { it.name != "emulated" && it.name != "self" && it.canRead() } ?: emptyList()
                    }
                    cards.forEach { DrawerItem(Icons.Filled.SdCard, "SD card (${it.name})") { go(it) } }
                    listOf("Download", "DCIM", "Documents", "Pictures", "Music", "Movies", "Android").forEach { n ->
                        val f = File(vm.root, n)
                        if (f.isDirectory) DrawerItem(Icons.Filled.Folder, n) { go(f) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Bookmarks", fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
                    vm.bookmarks.forEach { path ->
                        NavigationDrawerItem(
                            label = { Text(File(path).name.ifEmpty { path }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            selected = false, onClick = { go(File(path)) },
                            icon = { Icon(Icons.Filled.Bookmark, null) },
                            badge = { IconButton(onClick = { vm.removeBookmark(path) }) { Icon(Icons.Filled.Close, "Remove") } },
                            modifier = Modifier.padding(horizontal = 12.dp))
                    }
                    DrawerItem(Icons.Filled.BookmarkAdd, "Bookmark current folder") { vm.addBookmark(ap.dir) }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    DrawerItem(Icons.Filled.Settings, "Settings") { scope.launch { drawer.close() }; dlg = Dlg.Settings }
                }
            }
        }
    ) {
        Scaffold(
            containerColor = c.bg,
            snackbarHost = { SnackbarHost(snack) },
            topBar = {
                val folders = if (selecting) sel.count { it.isDirectory } else ap.items.count { it.isDirectory }
                val files = if (selecting) sel.count { !it.isDirectory } else ap.items.count { !it.isDirectory }
                val disk = remember(ap.dir.path, ap.items) { FileOps.diskInfo(ap.dir) }
                MtTopBar(
                    title = when {
                        selecting -> "${sel.size} selected"
                        ap.results != null -> "Search results"
                        else -> ap.dir.path.trimEnd('/') + "/"
                    },
                    subtitle = if (selecting) "Folders: $folders  Files: $files"
                    else "Folders: $folders  Files: $files  Disk: $disk",
                    navIcon = if (selecting) Icons.Filled.Close else Icons.Filled.Menu,
                    onNav = { if (selecting) ap.selected = emptySet() else scope.launch { drawer.open() } },
                    onTitle = if (selecting) null else ({ dlg = Dlg.GoTo })
                ) {
                    if (selecting) {
                        IconButton(onClick = { vm.selectAll(ap) }) { Icon(Icons.Filled.SelectAll, "Select all") }
                    } else Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Menu") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Search") }, onClick = { menu = false; dlg = Dlg.Search })
                            DropdownMenuItem(text = { Text("Replace in files") }, onClick = { menu = false; dlg = Dlg.Replace })
                            DropdownMenuItem(text = { Text("Go to path") }, onClick = { menu = false; dlg = Dlg.GoTo })
                            DropdownMenuItem(text = { Text("Refresh") }, onClick = { menu = false; vm.refreshAll() })
                            HorizontalDivider()
                            SortMode.values().forEach { m ->
                                DropdownMenuItem(
                                    text = { Text("Sort by ${m.label}" + if (vm.sort == m) "  ✓" else "") },
                                    onClick = { menu = false; vm.chooseSort(m) })
                            }
                            DropdownMenuItem(
                                text = { Text(if (vm.sortAsc) "Order: Ascending" else "Order: Descending") },
                                onClick = { menu = false; vm.flipOrder() })
                            DropdownMenuItem(
                                text = { Text(if (vm.showHidden) "Hide hidden files" else "Show hidden files") },
                                onClick = { menu = false; vm.toggleHidden() })
                        }
                    }
                }
            },
            bottomBar = {
                AnimatedContent(
                    targetState = selecting,
                    transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut()) },
                    label = "bottom"
                ) { isSel ->
                    BottomBar {
                        if (isSel) {
                            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
                                Action(Icons.Filled.ContentCopy, "Copy") { vm.copySelected(ap, other) }
                                Action(Icons.Filled.DriveFileMove, "Move") { vm.moveSelected(ap, other) }
                                Action(Icons.Filled.Delete, "Delete") { dlg = Dlg.Delete }
                                Action(Icons.Filled.DriveFileRenameOutline, "Rename", single != null) { dlg = Dlg.Rename }
                                Action(Icons.Filled.Archive, "Zip") { dlg = Dlg.ZipName }
                                Box {
                                    Action(Icons.Filled.MoreVert, "More") { moreMenu = true }
                                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                                        DropdownMenuItem(text = { Text("Properties") }, onClick = { moreMenu = false; dlg = Dlg.Props(sel) })
                                        DropdownMenuItem(text = { Text("Share") }, onClick = { moreMenu = false; host.share(sel) })
                                        DropdownMenuItem(text = { Text("Invert selection") }, onClick = { moreMenu = false; vm.invert(ap) })
                                        if (single?.isDirectory == true)
                                            DropdownMenuItem(text = { Text("Add bookmark") }, onClick = { moreMenu = false; vm.addBookmark(single) })
                                    }
                                }
                            }
                        } else {
                            NavBtn(Icons.Filled.ChevronLeft, "Back", ap.canBack) { vm.back(ap) }
                            NavBtn(Icons.Filled.ChevronRight, "Forward", ap.canForward) { vm.forward(ap) }
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                IconButton(onClick = { newMenu = true }, modifier = Modifier.size(56.dp)) {
                                    Icon(Icons.Filled.Add, "New", tint = c.bottomIcon, modifier = Modifier.size(32.dp))
                                }
                                DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                                    DropdownMenuItem(text = { Text("New folder") }, onClick = { newMenu = false; dlg = Dlg.NewFolder })
                                    DropdownMenuItem(text = { Text("New file") }, onClick = { newMenu = false; dlg = Dlg.NewFile })
                                }
                            }
                            NavBtn(Icons.Filled.SwapHoriz, "Swap panes", true, onLong = { vm.syncOther() }) { vm.swapPanes() }
                            NavBtn(Icons.Filled.ArrowUpward, "Up", true) { vm.up(ap) }
                        }
                    }
                }
            }
        ) { pad ->
            Row(Modifier.padding(pad).fillMaxSize()) {
                PaneView(vm, 0, onFileClick)
                Box(Modifier.fillMaxHeight().width(1.dp).background(c.divider))
                PaneView(vm, 1, onFileClick)
            }
        }
    }

    // ---------- dialogs ----------
    when (val d = dlg) {
        null -> {}
        Dlg.NewFile -> TextInputDialog("New file", "File name", "", "Create", { dlg = null }) { dlg = null; vm.createFile(ap, it) }
        Dlg.NewFolder -> TextInputDialog("New folder", "Folder name", "", "Create", { dlg = null }) { dlg = null; vm.createFolder(ap, it) }
        Dlg.Rename -> if (single != null)
            TextInputDialog("Rename", "New name", single.name, "Rename", { dlg = null }) { dlg = null; vm.rename(single, it) }
        else dlg = null
        Dlg.ZipName -> TextInputDialog("Compress to ZIP", "Archive name", "archive.zip", "Create", { dlg = null }) { dlg = null; vm.zipSelected(ap, it) }
        Dlg.GoTo -> TextInputDialog("Go to path", "Path", ap.dir.path, "Go", { dlg = null }) { dlg = null; vm.goTo(ap, it) }
        Dlg.Search -> SearchDialog({ dlg = null }) { q, content -> dlg = null; vm.search(ap, q, content) }
        Dlg.Replace -> ReplaceDialog({ dlg = null }) { f, r, ic -> dlg = null; vm.replaceInFiles(ap, f, r, ic) }
        Dlg.Delete -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Delete") },
            text = { Text("Delete ${sel.size} item(s)? This cannot be undone.") },
            confirmButton = { TextButton(onClick = { dlg = null; vm.deleteSelected(ap) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
        Dlg.Settings -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Settings") },
            text = {
                Column {
                    Text("Theme", fontSize = 13.sp)
                    listOf("Light", "Dark", "System").forEachIndexed { i, n ->
                        Row(Modifier.fillMaxWidth().clickable { vm.chooseTheme(i) }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = vm.theme == i, onClick = { vm.chooseTheme(i) }); Text(n)
                        }
                    }
                    Row(Modifier.fillMaxWidth().clickable { vm.toggleHidden() }, verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = vm.showHidden, onCheckedChange = { vm.toggleHidden() })
                        Spacer(Modifier.width(12.dp)); Text("Show hidden files")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dlg = null }) { Text("Close") } })
        is Dlg.Props -> PropsDialog(d.files) { dlg = null }
        is Dlg.Extract -> AlertDialog(
            onDismissRequest = { dlg = null },
            title = { Text("Extract") },
            text = {
                Column {
                    MenuRow(Icons.Filled.Unarchive, "Extract to \"${d.file.nameWithoutExtension}/\"") { dlg = null; vm.extract(ap, d.file, 0, other) }
                    MenuRow(Icons.Filled.Unarchive, "Extract here") { dlg = null; vm.extract(ap, d.file, 1, other) }
                    MenuRow(Icons.Filled.SwapHoriz, "Extract to other pane") { dlg = null; vm.extract(ap, d.file, 2, other) }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
        is Dlg.FileMenu -> {
            val f = d.file
            val k = FileOps.kind(f)
            AlertDialog(
                onDismissRequest = { dlg = null },
                title = { Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column {
                        if (f.extension.equals("zip", true)) MenuRow(Icons.Filled.Unarchive, "Extract…") { dlg = Dlg.Extract(f) }
                        if (k == Kind.APK) MenuRow(Icons.Filled.Android, "Install") { dlg = null; host.install(f) }
                        MenuRow(Icons.Filled.OpenInNew, "Open with…") { dlg = null; host.openExternal(f) }
                        MenuRow(Icons.Filled.Description, "Edit as text") { dlg = null; host.edit(f) }
                        MenuRow(Icons.Filled.Share, "Share") { dlg = null; host.share(listOf(f)) }
                        MenuRow(Icons.Filled.Info, "Properties") { dlg = Dlg.Props(listOf(f)) }
                    }
                },
                confirmButton = {}, dismissButton = { TextButton(onClick = { dlg = null }) { Text("Cancel") } })
        }
    }

    vm.progress?.let { pr ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(pr.title) },
            text = {
                Column {
                    Text(pr.file, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
                    Spacer(Modifier.height(10.dp))
                    if (pr.fraction >= 0f) LinearProgressIndicator(progress = { pr.fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { vm.cancelOp() }) { Text("Cancel") } })
    }

    vm.conflict?.let { ask ->
        var all by remember(ask) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("File exists") },
            text = {
                Column(horizontalAlignment = Alignment.End) {
                    Text("\"${ask.name}\" already exists in the destination.", modifier = Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth().clickable { all = !all }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = all, onCheckedChange = { all = it }); Text("Apply to all")
                    }
                    TextButton(onClick = { ask.answer.complete(Pair(Conflict.OVERWRITE, all)) }) { Text("Overwrite") }
                    TextButton(onClick = { ask.answer.complete(Pair(Conflict.KEEP_BOTH, all)) }) { Text("Keep both") }
                    TextButton(onClick = { ask.answer.complete(Pair(Conflict.SKIP, all)) }) { Text("Skip") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { vm.cancelOp() }) { Text("Cancel operation") } })
    }
}

// ---------------- shared UI pieces ----------------

@Composable
internal fun MtTopBar(
    title: String, subtitle: String, navIcon: ImageVector, onNav: () -> Unit,
    onTitle: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}
) {
    val c = LocalMt.current
    Row(
        Modifier.fillMaxWidth().background(c.bar).height(68.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onNav) { Icon(navIcon, null, tint = c.onBar) }
        Column(
            Modifier.weight(1f).then(if (onTitle != null) Modifier.clickable(onClick = onTitle) else Modifier).padding(horizontal = 6.dp)
        ) {
            Text(title, color = c.onBar, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty())
                Text(subtitle, color = c.onBar.copy(alpha = 0.7f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        CompositionLocalProvider(LocalContentColor provides c.onBar) { actions() }
    }
}

@Composable
private fun BottomBar(content: @Composable RowScope.() -> Unit) {
    val c = LocalMt.current
    Surface(color = c.bottom, shadowElevation = 6.dp) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
private fun RowScope.NavBtn(icon: ImageVector, desc: String, enabled: Boolean, onLong: (() -> Unit)? = null, onClick: () -> Unit) {
    val c = LocalMt.current
    val a by animateFloatAsState(if (enabled) 1f else 0.3f, label = "nav")
    Box(
        Modifier.weight(1f).fillMaxHeight().alpha(a)
            .combinedClickable(enabled = enabled, onClick = onClick, onLongClick = onLong),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = c.bottomIcon, modifier = Modifier.size(30.dp)) }
}

@Composable
private fun Action(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalMt.current
    val a by animateFloatAsState(if (enabled) 1f else 0.3f, label = "act")
    Column(
        Modifier.width(74.dp).alpha(a).clip(RoundedCornerShape(12.dp)).clickable(enabled = enabled, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, label, tint = c.bottomIcon)
        Text(label, fontSize = 11.sp, color = c.bottomIcon, maxLines = 1)
    }
}

@Composable
private fun DrawerItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }, selected = false,
        onClick = onClick, icon = { Icon(icon, null) }, modifier = Modifier.padding(horizontal = 12.dp))
}

@Composable
private fun MenuRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null); Spacer(Modifier.width(16.dp)); Text(text)
    }
}

// ---------------- pane ----------------

@Composable
private fun RowScope.PaneView(vm: FileManagerViewModel, index: Int, onFileClick: (PaneState, File) -> Unit) {
    val c = LocalMt.current
    val p = vm.panes[index]
    val active = vm.active == index
    val bg by animateColorAsState(if (active) c.bg else lerp(c.bg, Color.Black, 0.07f), tween(250), label = "pbg")
    val line by animateColorAsState(if (active) c.accent else Color.Transparent, tween(250), label = "pline")

    Column(
        Modifier.weight(1f).fillMaxHeight().background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { vm.activate(index) }
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(line))
        if (p.results != null) {
            Row(Modifier.fillMaxWidth().background(c.sel).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("\"${p.query}\" · ${p.results?.size ?: 0}", Modifier.weight(1f), color = c.text, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { vm.up(p) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Close, "Close results", Modifier.size(16.dp), tint = c.text) }
            }
        }
        Crossfade(
            targetState = p.dir.path + "|" + (p.results != null),
            modifier = Modifier.weight(1f).fillMaxWidth(), animationSpec = tween(200), label = "list"
        ) { _ ->
            val list = p.shown
            val hasUp = p.results == null && p.dir.parentFile != null
            LazyColumn(Modifier.fillMaxSize()) {
                if (hasUp) item(key = "..") {
                    FileRow(null, "..", false, "", Modifier.animateItemPlacement(),
                        onClick = { vm.activate(index); vm.up(p) }, onLong = {})
                }
                if (list.isEmpty()) item(key = "empty") {
                    Text("Empty", color = c.sub, modifier = Modifier.fillMaxWidth().padding(24.dp))
                }
                items(list, key = { it.path }) { f ->
                    val sub = remember(f.path, f.lastModified(), p.results != null) {
                        if (p.results != null) (f.parent ?: "").removePrefix(vm.root.path).ifEmpty { "/" }
                        else FileOps.formatShort(f.lastModified()) + if (f.isFile) "  " + FileOps.formatSize(f.length()) else ""
                    }
                    FileRow(f, f.name, f.path in p.selected, sub, Modifier.animateItemPlacement(),
                        onClick = { vm.activate(index); onFileClick(p, f) },
                        onLong = { vm.activate(index); vm.toggle(p, f) })
                }
            }
        }
    }
}

@Composable
private fun FileRow(f: File?, name: String, selected: Boolean, sub: String, modifier: Modifier, onClick: () -> Unit, onLong: () -> Unit) {
    val c = LocalMt.current
    val bg by animateColorAsState(if (selected) c.sel else Color.Transparent, label = "rowbg")
    Row(
        modifier.fillMaxWidth().background(bg).combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FileIcon(f, selected)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, fontSize = 16.sp, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(sub, fontSize = 12.sp, color = c.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FileIcon(f: File?, selected: Boolean, size: Dp = 44.dp) {
    val c = LocalMt.current
    val ctx = LocalContext.current
    val kind = remember(f?.path) { if (f == null) Kind.DIR else FileOps.kind(f) }
    val bmp by produceState<ImageBitmap?>(null, f?.path, f?.lastModified()) {
        value = if (f != null && (kind == Kind.IMAGE || kind == Kind.APK))
            withContext(Dispatchers.IO) { if (kind == Kind.IMAGE) Thumbs.image(f) else Thumbs.apk(ctx, f) }
        else null
    }
    val base = when (kind) {
        Kind.DIR -> c.iconBg
        Kind.ARCHIVE -> Color(0xFFEF6C00)
        Kind.TEXT -> Color(0xFF455A64)
        Kind.AUDIO -> Color(0xFF6A1B9A)
        Kind.VIDEO -> Color(0xFFC62828)
        Kind.PDF -> Color(0xFFB71C1C)
        Kind.APK -> Color(0xFF2E7D32)
        Kind.IMAGE -> Color(0xFF00838F)
        Kind.OTHER -> Color(0xFF616161)
    }
    val bg by animateColorAsState(if (selected) c.accent else base, label = "ibg")
    val scale by animateFloatAsState(if (selected) 1.1f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "iscale")
    Box(Modifier.size(size).scale(scale).clip(RoundedCornerShape(10.dp)).background(bg), Alignment.Center) {
        val b = bmp
        if (selected) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(26.dp))
        else if (b != null) Image(b, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(
            when (kind) {
                Kind.DIR -> Icons.Filled.Folder
                Kind.ARCHIVE -> Icons.Filled.FolderZip
                Kind.TEXT -> Icons.Filled.Description
                Kind.AUDIO -> Icons.Filled.AudioFile
                Kind.VIDEO -> Icons.Filled.VideoFile
                Kind.PDF -> Icons.Filled.PictureAsPdf
                Kind.APK -> Icons.Filled.Android
                Kind.IMAGE -> Icons.Filled.Image
                Kind.OTHER -> Icons.Filled.InsertDriveFile
            }, null, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}

// ---------------- dialogs ----------------

@Composable
fun TextInputDialog(title: String, label: String, initial: String, confirm: String, onDismiss: () -> Unit, onOk: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }) },
        confirmButton = { TextButton(onClick = { onOk(text.trim()) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun SearchDialog(onDismiss: () -> Unit, onOk: (String, Boolean) -> Unit) {
    var q by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search in this folder") },
        text = {
            Column {
                OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Name or text") }, singleLine = true)
                Row(Modifier.fillMaxWidth().clickable { content = !content }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = content, onCheckedChange = { content = it }); Text("Also search inside text files")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onOk(q.trim(), content) }, enabled = q.isNotBlank()) { Text("Search") } },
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
                OutlinedTextField(value = find, onValueChange = { find = it }, label = { Text("Find") }, singleLine = true)
                OutlinedTextField(value = repl, onValueChange = { repl = it }, label = { Text("Replace with") }, singleLine = true)
                Row(Modifier.clickable { ic = !ic }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = ic, onCheckedChange = { ic = it }); Text("Ignore case")
                }
            }
        },
        confirmButton = { TextButton(onClick = { onOk(find, repl, ic) }, enabled = find.isNotEmpty()) { Text("Replace all") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun PropsDialog(files: List<File>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val text by produceState("Calculating…", files) { value = withContext(Dispatchers.IO) { FileOps.describe(files, ctx) } }
    var hashes by remember { mutableStateOf("") }
    val single = files.singleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Properties") },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { SelectionContainer { Text(text + hashes, fontSize = 13.sp) } } },
        confirmButton = {
            Row {
                if (single != null && single.isFile) TextButton(onClick = {
                    hashes = "\n\nCalculating hashes…"
                    scope.launch {
                        hashes = "\n\n" + withContext(Dispatchers.IO) {
                            try { "MD5: " + FileOps.hash(single, "MD5") + "\nSHA-256: " + FileOps.hash(single, "SHA-256") }
                            catch (e: Exception) { "Hash failed" }
                        }
                    }
                }) { Text("Hashes") }
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        })
}
