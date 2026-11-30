@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.home

import android.os.Environment
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.filemanager.data.model.AppSettings
import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.model.FileEntry
import com.advanced.filemanager.data.model.FolderPlacement
import com.advanced.filemanager.data.model.SortOrder
import com.advanced.filemanager.data.model.TEXT_EXTENSIONS
import com.advanced.filemanager.data.model.ViewMode
import com.advanced.filemanager.data.model.ZIP_EXTENSIONS
import com.advanced.filemanager.data.repository.SettingKeys
import com.advanced.filemanager.filesystem.FileOps
import com.advanced.filemanager.filesystem.Storage
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.OpStatus
import com.advanced.filemanager.presentation.PanelState
import com.advanced.filemanager.presentation.Route
import com.advanced.filemanager.presentation.components.AboutDialog
import com.advanced.filemanager.presentation.components.ConfirmDialog
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.ExtractDialog
import com.advanced.filemanager.presentation.components.FileIcon
import com.advanced.filemanager.presentation.components.InfoDialog
import com.advanced.filemanager.presentation.components.MenuDialog
import com.advanced.filemanager.presentation.components.MenuItem
import com.advanced.filemanager.presentation.components.NameDialog
import com.advanced.filemanager.presentation.components.RadioRow
import com.advanced.filemanager.presentation.components.SectionLabel
import com.advanced.filemanager.presentation.components.appBarColors
import com.advanced.filemanager.utils.formatDate
import com.advanced.filemanager.utils.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface HomeDialog {
    data class NewItem(val folder: Boolean) : HomeDialog
    data class Rename(val entry: FileEntry) : HomeDialog
    data class Delete(val files: List<FileEntry>) : HomeDialog
    data class Properties(val entry: FileEntry) : HomeDialog
    data class ItemMenu(val panel: Int, val entry: FileEntry) : HomeDialog
    data class BulkMenu(val panel: Int) : HomeDialog
    data class Compress(val files: List<FileEntry>) : HomeDialog
    data class Extract(val entry: FileEntry) : HomeDialog
    data object SortView : HomeDialog
    data object About : HomeDialog
}

@Composable
fun HomeScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    val panels by vm.panels.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val ops by vm.ops.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var dialog by remember { mutableStateOf<HomeDialog?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var newMenuOpen by remember { mutableStateOf(false) }
    var selMenuOpen by remember { mutableStateOf(false) }

    val cur = panels[active]
    val selectedEntries = cur.entries.filter { it.path in cur.selected }
    val storageText = remember(cur.dir, cur.entries) {
        Storage.stats(cur.dir)?.let { "${formatSize(it.free)} free of ${formatSize(it.total)}" } ?: ""
    }

    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.exportToTree(selectedEntries.map { it.file }, uri)
    }

    BackHandler(enabled = cur.selected.isNotEmpty() || drawer.isOpen || cur.back.isNotEmpty()) {
        when {
            cur.selected.isNotEmpty() -> vm.clearSelection(active)
            drawer.isOpen -> scope.launch { drawer.close() }
            else -> vm.goBack(active)
        }
    }

    fun requestDelete(list: List<FileEntry>) {
        if (settings.confirmDelete) dialog = HomeDialog.Delete(list) else vm.delete(list.map { it.file })
    }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            HomeDrawer(
                vm = vm,
                active = active,
                settings = settings,
                onClose = { scope.launch { drawer.close() } },
                onAbout = { dialog = HomeDialog.About }
            )
        }
    ) {
        Scaffold(
            topBar = {
                if (cur.selected.isEmpty()) {
                    TopAppBar(
                        colors = appBarColors(),
                        navigationIcon = {
                            IconButton(onClick = { scope.launch { drawer.open() } }) { Icon(Icons.Default.Menu, "Open navigation drawer") }
                        },
                        title = {
                            Column {
                                Text(cur.dir.absolutePath, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                if (storageText.isNotEmpty()) {
                                    Text(storageText, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                                }
                            }
                        },
                        actions = {
                            IconButton(onClick = { vm.navigateTo(Route.Search(root = cur.dir.absolutePath)) }) { Icon(Icons.Default.Search, "Search") }
                            Box {
                                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "More options") }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Refresh") }, onClick = { menuOpen = false; vm.refresh(active) })
                                    DropdownMenuItem(text = { Text("Select all") }, onClick = { menuOpen = false; vm.selectAll(active) })
                                    DropdownMenuItem(text = { Text("Deselect all") }, onClick = { menuOpen = false; vm.clearSelection(active) })
                                    DropdownMenuItem(text = { Text("Invert selection") }, onClick = { menuOpen = false; vm.invertSelection(active) })
                                    DropdownMenuItem(text = { Text("Sort and view...") }, onClick = { menuOpen = false; dialog = HomeDialog.SortView })
                                    DropdownMenuItem(
                                        text = { Text("Show hidden files") },
                                        trailingIcon = { if (settings.showHidden) Icon(Icons.Default.Check, null) },
                                        onClick = { menuOpen = false; vm.setSetting(SettingKeys.SHOW_HIDDEN, !settings.showHidden) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Show file extensions") },
                                        trailingIcon = { if (settings.showExt) Icon(Icons.Default.Check, null) },
                                        onClick = { menuOpen = false; vm.setSetting(SettingKeys.SHOW_EXT, !settings.showExt) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (cur.dir.absolutePath in favorites) "Remove folder from favorites" else "Add folder to favorites") },
                                        onClick = { menuOpen = false; vm.toggleFavorite(cur.dir) }
                                    )
                                    DropdownMenuItem(text = { Text("File operations") }, onClick = { menuOpen = false; vm.navigateTo(Route.Operations) })
                                    DropdownMenuItem(text = { Text("Settings") }, onClick = { menuOpen = false; vm.navigateTo(Route.Settings) })
                                }
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        colors = appBarColors(),
                        navigationIcon = { IconButton(onClick = { vm.clearSelection(active) }) { Icon(Icons.Default.Close, "Clear selection") } },
                        title = { Text("${cur.selected.size} selected") },
                        actions = {
                            IconButton(onClick = { vm.copyOrMove(active, selectedEntries.map { it.file }, false) }) { Icon(Icons.Default.ContentCopy, "Copy to other panel") }
                            IconButton(onClick = { vm.copyOrMove(active, selectedEntries.map { it.file }, true) }) { Icon(Icons.Default.ContentCut, "Move to other panel") }
                            IconButton(onClick = { requestDelete(selectedEntries) }) { Icon(Icons.Default.Delete, "Delete") }
                            IconButton(onClick = { vm.share(selectedEntries.map { it.file }) }) { Icon(Icons.Default.Share, "Share") }
                            Box {
                                IconButton(onClick = { selMenuOpen = true }) { Icon(Icons.Default.MoreVert, "More actions") }
                                DropdownMenu(expanded = selMenuOpen, onDismissRequest = { selMenuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Select all") }, onClick = { selMenuOpen = false; vm.selectAll(active) })
                                    DropdownMenuItem(text = { Text("Invert selection") }, onClick = { selMenuOpen = false; vm.invertSelection(active) })
                                    DropdownMenuItem(text = { Text("Compress to ZIP") }, onClick = { selMenuOpen = false; dialog = HomeDialog.Compress(selectedEntries) })
                                    DropdownMenuItem(text = { Text("Save copy to folder (SAF)") }, onClick = { selMenuOpen = false; safLauncher.launch(null) })
                                }
                            }
                        }
                    )
                }
            },
            bottomBar = {
                Surface(tonalElevation = 3.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.navigationBarsPadding().fillMaxWidth().height(56.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ToolbarButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", cur.back.isNotEmpty()) { vm.goBack(active) }
                        ToolbarButton(Icons.AutoMirrored.Filled.ArrowForward, "Forward", cur.forward.isNotEmpty()) { vm.goForward(active) }
                        Box(Modifier.weight(1f)) {
                            Row(Modifier.fillMaxWidth()) { ToolbarButton(Icons.Default.CreateNewFolder, "New", true) { newMenuOpen = true } }
                            DropdownMenu(expanded = newMenuOpen, onDismissRequest = { newMenuOpen = false }) {
                                DropdownMenuItem(text = { Text("New file") }, onClick = { newMenuOpen = false; dialog = HomeDialog.NewItem(false) })
                                DropdownMenuItem(text = { Text("New folder") }, onClick = { newMenuOpen = false; dialog = HomeDialog.NewItem(true) })
                            }
                        }
                        ToolbarButton(Icons.Default.SwapHoriz, "Swap", true) { vm.swapPanels() }
                        ToolbarButton(Icons.Default.ArrowUpward, "Parent", true) { vm.goParent(active) }
                    }
                }
            }
        ) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                val running = ops.firstOrNull { it.status == OpStatus.RUNNING }
                if (running != null) {
                    Column(Modifier.fillMaxWidth().clickable { vm.navigateTo(Route.Operations) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(running.title, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (running.progress >= 0f) LinearProgressIndicator(progress = { running.progress }, modifier = Modifier.fillMaxWidth())
                        else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    for (i in 0..1) {
                        FilePanel(
                            state = panels[i],
                            isActive = active == i,
                            settings = settings,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            onActivate = { vm.setActive(i) },
                            onClick = { e ->
                                vm.setActive(i)
                                when {
                                    panels[i].selected.isNotEmpty() -> vm.toggleSelect(i, e.path)
                                    e.isDirectory -> vm.navigate(i, e.file)
                                    else -> vm.openFile(e.file)
                                }
                            },
                            onLongClick = { e ->
                                if (settings.haptic) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.setActive(i)
                                dialog = if (panels[i].selected.isNotEmpty() && e.path in panels[i].selected) {
                                    HomeDialog.BulkMenu(i)
                                } else {
                                    HomeDialog.ItemMenu(i, e)
                                }
                            }
                        )
                        if (i == 0) VerticalDivider()
                    }
                }
            }
        }
    }

    // ---------- dialogs ----------
    when (val d = dialog) {
        null -> {}
        is HomeDialog.NewItem -> NameDialog(
            title = if (d.folder) "New folder" else "New file",
            initial = "",
            confirmText = "Create",
            validate = { FileOps.validateName(it) },
            onConfirm = { name ->
                dialog = null
                if (d.folder) vm.createFolder(active, name) else vm.createFile(active, name)
            },
            onDismiss = { dialog = null }
        )
        is HomeDialog.Rename -> NameDialog(
            title = "Rename",
            initial = d.entry.name,
            confirmText = "Rename",
            validate = { FileOps.validateName(it) },
            onConfirm = { name -> dialog = null; vm.renameFile(d.entry.file, name) },
            onDismiss = { dialog = null }
        )
        is HomeDialog.Delete -> ConfirmDialog(
            title = "Delete permanently?",
            text = "${d.files.size} item(s) will be permanently deleted. This cannot be undone.",
            confirmText = "Delete",
            onConfirm = { vm.delete(d.files.map { it.file }) },
            onDismiss = { dialog = null }
        )
        is HomeDialog.Properties -> PropertiesDialog(d.entry) { dialog = null }
        is HomeDialog.Compress -> NameDialog(
            title = "Compress to ZIP",
            initial = if (d.files.size == 1) d.files[0].file.nameWithoutExtension + ".zip" else "Archive.zip",
            confirmText = "Compress",
            validate = { FileOps.validateName(it) },
            onConfirm = { name -> dialog = null; vm.compress(active, d.files.map { it.file }, name) },
            onDismiss = { dialog = null }
        )
        is HomeDialog.Extract -> ExtractDialog(
            archive = d.entry.file,
            otherDir = vm.otherDir(active),
            onExtract = { dest -> dialog = null; vm.extract(d.entry.file, dest, null) },
            onDismiss = { dialog = null }
        )
        HomeDialog.SortView -> SortViewDialog(vm, settings) { dialog = null }
        HomeDialog.About -> AboutDialog(appVersion(ctx)) { dialog = null }
        is HomeDialog.ItemMenu -> {
            val e = d.entry
            val p = d.panel
            val isFav = e.path in favorites
            val items = buildList {
                add(MenuItem("Open") { if (e.isDirectory) vm.navigate(p, e.file) else vm.openFile(e.file) })
                if (!e.isDirectory) add(MenuItem("Open with...") { vm.openFile(e.file, chooser = true) })
                if (!e.isDirectory && e.ext in TEXT_EXTENSIONS) add(MenuItem("Edit") { vm.openInEditor(e.file) })
                add(MenuItem("Copy to other panel") { vm.copyOrMove(p, listOf(e.file), false) })
                add(MenuItem("Move to other panel") { vm.copyOrMove(p, listOf(e.file), true) })
                add(MenuItem("Rename") { dialog = HomeDialog.Rename(e) })
                add(MenuItem("Delete") { requestDelete(listOf(e)) })
                add(MenuItem("Share") { vm.share(listOf(e.file)) })
                add(MenuItem("Compress") { dialog = HomeDialog.Compress(listOf(e)) })
                if (e.ext in ZIP_EXTENSIONS) {
                    add(MenuItem("Browse archive") { vm.openFile(e.file) })
                    add(MenuItem("Extract...") { dialog = HomeDialog.Extract(e) })
                }
                if (e.isDirectory) add(MenuItem(if (isFav) "Remove from favorites" else "Add to favorites") { vm.toggleFavorite(e.file) })
                add(MenuItem("Select") { vm.toggleSelect(p, e.path) })
                add(MenuItem("Properties") { dialog = HomeDialog.Properties(e) })
            }
            MenuDialog(e.name, items) { dialog = null }
        }
        is HomeDialog.BulkMenu -> {
            val p = d.panel
            val sel = panels[p].entries.filter { it.path in panels[p].selected }
            val items = listOf(
                MenuItem("Copy to other panel") { vm.copyOrMove(p, sel.map { it.file }, false) },
                MenuItem("Move to other panel") { vm.copyOrMove(p, sel.map { it.file }, true) },
                MenuItem("Delete") { requestDelete(sel) },
                MenuItem("Share") { vm.share(sel.map { it.file }) },
                MenuItem("Compress to ZIP") { dialog = HomeDialog.Compress(sel) },
                MenuItem("Save copy to folder (SAF)") { safLauncher.launch(null) },
                MenuItem("Select all") { vm.selectAll(p) },
                MenuItem("Invert selection") { vm.invertSelection(p) },
                MenuItem("Deselect all") { vm.clearSelection(p) }
            )
            MenuDialog("${sel.size} selected", items) { dialog = null }
        }
    }
}

@Composable
private fun RowScope.ToolbarButton(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxHeight().clickable(enabled = enabled, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
        Icon(icon, label, tint = tint)
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

private fun appVersion(ctx: android.content.Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0"
} catch (e: Exception) {
    "1.0"
}

@Composable
private fun FilePanel(
    state: PanelState,
    isActive: Boolean,
    settings: AppSettings,
    modifier: Modifier,
    onActivate: () -> Unit,
    onClick: (FileEntry) -> Unit,
    onLongClick: (FileEntry) -> Unit
) {
    val border = if (isActive) MaterialTheme.colorScheme.primary else Color.Transparent
    Column(modifier.border(2.dp, border).clickable(onClick = onActivate)) {
        Text(
            state.dir.absolutePath,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth()
                .background(if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.error != null -> EmptyState(Icons.Default.Warning, "Cannot open folder", state.error)
                state.loading && state.entries.isEmpty() -> LinearProgressIndicator(Modifier.fillMaxWidth())
                state.entries.isEmpty() -> EmptyState(Icons.Default.Folder, "This folder is empty")
                settings.view == ViewMode.GRID -> {
                    LazyVerticalGrid(columns = GridCells.Adaptive(84.dp), modifier = Modifier.fillMaxSize()) {
                        items(state.entries, key = { it.path }) { e ->
                            val sel = e.path in state.selected
                            Column(
                                Modifier.fillMaxWidth()
                                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .combinedClickable(onClick = { onClick(e) }, onLongClick = { onLongClick(e) })
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                FileIcon(e, 48.dp)
                                Text(displayName(e, settings.showExt), maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
                else -> {
                    val compact = settings.view == ViewMode.COMPACT
                    val listState = remember(state.dir.path) { LazyListState() }
                    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                        items(state.entries, key = { it.path }) { e ->
                            val sel = e.path in state.selected
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .combinedClickable(onClick = { onClick(e) }, onLongClick = { onLongClick(e) })
                                    .padding(horizontal = 6.dp, vertical = if (compact) 3.dp else 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FileIcon(e, if (compact) 22.dp else 32.dp)
                                Column(Modifier.weight(1f).padding(start = 6.dp)) {
                                    Text(displayName(e, settings.showExt), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = if (compact) 12.sp else 13.sp)
                                    if (!compact) {
                                        Text(
                                            if (e.isDirectory) formatDate(e.modified) else "${formatSize(e.size)}  ${formatDate(e.modified)}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                        }
                    }
                }
            }
            if (state.loading && state.entries.isNotEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
        }
    }
}

private fun displayName(e: FileEntry, showExt: Boolean): String =
    if (showExt || e.isDirectory || e.ext.isEmpty()) e.name else e.name.substringBeforeLast('.')

@Composable
private fun HomeDrawer(vm: MainViewModel, active: Int, settings: AppSettings, onClose: () -> Unit, onAbout: () -> Unit) {
    val ctx = LocalContext.current
    val volumes = remember { Storage.volumes(ctx) }
    val stats = remember { Storage.stats(Storage.primaryRoot()) }
    @Composable
    fun item(icon: ImageVector, label: String, action: () -> Unit) {
        NavigationDrawerItem(
            icon = { Icon(icon, null) },
            label = { Text(label) },
            selected = false,
            onClick = { onClose(); action() },
            modifier = Modifier.padding(horizontal = 8.dp)
        )
    }
    ModalDrawerSheet {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Column(Modifier.fillMaxWidth().background(Color(0xFF1F2933)).padding(16.dp)) {
                Text("Advanced File Manager", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (stats != null) {
                    Text(
                        "Total ${formatSize(stats.total)}  |  Used ${formatSize(stats.used)}  |  Free ${formatSize(stats.free)}",
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                    LinearProgressIndicator(progress = { stats.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                }
            }
            val start = File(settings.startDir).takeIf { settings.startDir.isNotBlank() && it.isDirectory } ?: Storage.primaryRoot()
            item(Icons.Default.Home, "Home") { vm.navigate(active, start) }
            item(Icons.Default.Storage, "Internal storage") { vm.navigate(active, Storage.primaryRoot()) }
            volumes.drop(1).forEach { v -> item(Icons.Default.Storage, v.label) { vm.navigate(active, v.root) } }
            item(Icons.Default.Folder, "Downloads") { vm.navigate(active, Storage.publicDir(Environment.DIRECTORY_DOWNLOADS)) }
            item(Icons.Default.Folder, "DCIM") { vm.navigate(active, Storage.publicDir(Environment.DIRECTORY_DCIM)) }
            item(Icons.Default.Folder, "Pictures") { vm.navigate(active, Storage.publicDir(Environment.DIRECTORY_PICTURES)) }
            item(Icons.Default.Folder, "Movies") { vm.navigate(active, Storage.publicDir(Environment.DIRECTORY_MOVIES)) }
            item(Icons.Default.Folder, "Music") { vm.navigate(active, Storage.publicDir(Environment.DIRECTORY_MUSIC)) }
            item(Icons.Default.Folder, "Documents") { vm.navigate(active, Storage.publicDir(Environment.DIRECTORY_DOCUMENTS)) }
            item(Icons.Default.Folder, "Android/media") { vm.navigate(active, Storage.androidMedia()) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            item(Icons.Default.History, "Recent files") { vm.navigateTo(Route.Recents) }
            FileCategory.entries.forEach { c ->
                item(Icons.Default.Description, c.label) { vm.navigateTo(Route.Search(category = c)) }
            }
            item(Icons.Default.Star, "Favorites") { vm.navigateTo(Route.Favorites) }
            HorizontalDivider(Modifier.padding(vertical = 6.dp))
            item(Icons.Default.Settings, "Settings") { vm.navigateTo(Route.Settings) }
            item(Icons.Default.Info, "About") { onAbout() }
        }
    }
}

@Composable
private fun PropertiesDialog(entry: FileEntry, onDismiss: () -> Unit) {
    var size by remember { mutableStateOf<Long?>(null) }
    var counts by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(entry.path) {
        val r = withContext(Dispatchers.IO) {
            val s = FileOps.sizeOf(entry.file)
            val c = if (entry.isDirectory) FileOps.countChildren(entry.file) else null
            s to c
        }
        size = r.first
        counts = r.second
    }
    val rows = buildList {
        add("Name" to entry.name)
        add("Location" to (entry.file.absoluteFile.parent ?: "/"))
        add("Type" to if (entry.isDirectory) "Folder" else if (entry.ext.isEmpty()) "File" else "${entry.ext.uppercase()} file")
        add("Size" to (size?.let { "${formatSize(it)} ($it bytes)" } ?: "Calculating..."))
        if (entry.isDirectory) add("Contains" to (counts?.let { "${it.first} file(s), ${it.second} folder(s)" } ?: "Calculating..."))
        add("Modified" to formatDate(entry.modified))
        add("Permissions" to buildString {
            append(if (entry.file.canRead()) "Readable" else "Not readable")
            append(", ")
            append(if (entry.file.canWrite()) "Writable" else "Read-only")
        })
        add("Hidden" to if (entry.hidden) "Yes" else "No")
    }
    InfoDialog(if (entry.isDirectory) "Folder properties" else "File properties", rows, onDismiss)
}

@Composable
private fun SortViewDialog(vm: MainViewModel, s: AppSettings, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sort and view") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SectionLabel("Sort by")
                SortOrder.entries.forEach { o -> RadioRow(o.label, s.sort == o) { vm.setSetting(SettingKeys.SORT, o.name) } }
                SectionLabel("Folders")
                FolderPlacement.entries.forEach { o -> RadioRow(o.label, s.folders == o) { vm.setSetting(SettingKeys.FOLDERS, o.name) } }
                SectionLabel("Display mode")
                ViewMode.entries.forEach { o -> RadioRow(o.label, s.view == o) { vm.setSetting(SettingKeys.VIEW, o.name) } }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}
