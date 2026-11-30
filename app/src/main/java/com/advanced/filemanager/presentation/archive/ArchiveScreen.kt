@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.advanced.filemanager.presentation.archive

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.advanced.filemanager.filesystem.FileOps
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.components.ConfirmDialog
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.ExtractDialog
import com.advanced.filemanager.presentation.components.InfoDialog
import com.advanced.filemanager.presentation.components.NameDialog
import com.advanced.filemanager.presentation.components.appBarColors
import com.advanced.filemanager.utils.formatDate
import com.advanced.filemanager.utils.formatSize
import java.io.File

@Composable
fun ArchiveScreen(path: String, vm: MainViewModel, avm: ArchiveViewModel) {
    val file = remember(path) { File(path) }
    LaunchedEffect(path) { avm.load(path) }
    val rows = remember(avm.entries, avm.prefix) { buildArchiveRows(avm.entries, avm.prefix) }
    var menu by remember { mutableStateOf(false) }
    var showProps by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }
    var delete by remember { mutableStateOf(false) }
    var extract by remember { mutableStateOf<Set<String>?>(null) }
    var extractAll by remember { mutableStateOf(false) }

    BackHandler(enabled = avm.prefix.isNotEmpty()) { avm.up() }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text(file.name, maxLines = 1) },
                actions = {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Properties") }, onClick = { menu = false; showProps = true })
                            DropdownMenuItem(text = { Text("Rename archive") }, onClick = { menu = false; rename = true })
                            DropdownMenuItem(text = { Text("Delete archive") }, onClick = { menu = false; delete = true })
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { extract = avm.selected },
                        enabled = avm.selected.isNotEmpty(),
                        modifier = Modifier.weight(1f)
                    ) { Text("Extract selected (${avm.selected.size})") }
                    Button(onClick = { extractAll = true }, enabled = avm.entries.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Extract all") }
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when {
                avm.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                avm.error != null -> EmptyState(Icons.Default.Warning, "Cannot open archive", avm.error)
                else -> {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { avm.up() }, enabled = avm.prefix.isNotEmpty()) { Icon(Icons.Default.ArrowUpward, "Up") }
                        Text("/" + avm.prefix, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                    }
                    HorizontalDivider()
                    if (rows.isEmpty()) {
                        EmptyState(Icons.Default.Folder, "This archive is empty")
                    } else {
                        LazyColumn {
                            items(rows, key = { it.fullName }) { r ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable { if (r.isDir) avm.prefix = r.fullName else avm.toggle(r.fullName) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(checked = r.fullName in avm.selected, onCheckedChange = { avm.toggle(r.fullName) })
                                    Icon(if (r.isDir) Icons.Default.Folder else Icons.Default.Description, null, Modifier.padding(end = 8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(r.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            (if (r.isDir) "" else formatSize(r.size) + "  ") + (if (r.modified > 0) formatDate(r.modified) else ""),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                        )
                                    }
                                }
                                HorizontalDivider(thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (extractAll) ExtractDialog(file, vm.otherDir(vm.active.value), { dest -> extractAll = false; vm.extract(file, dest, null) }, { extractAll = false })
    extract?.let { sel ->
        ExtractDialog(file, vm.otherDir(vm.active.value), { dest -> extract = null; vm.extract(file, dest, sel) }, { extract = null })
    }
    if (rename) NameDialog("Rename archive", file.name, "Rename", { FileOps.validateName(it) }, { n -> rename = false; vm.renameFile(file, n) { vm.back() } }, { rename = false })
    if (delete) ConfirmDialog("Delete archive?", "\"${file.name}\" will be permanently deleted.", "Delete", { vm.delete(listOf(file)); vm.back() }, { delete = false })
    if (showProps) {
        val files = avm.entries.count { !it.isDirectory }
        val dirs = avm.entries.count { it.isDirectory }
        val unc = avm.entries.sumOf { maxOf(it.size, 0L) }
        val ratio = if (unc > 0) "${((1.0 - file.length().toDouble() / unc) * 100).toInt().coerceAtLeast(0)}% saved" else "-"
        InfoDialog(
            "Archive properties",
            listOf(
                "Name" to file.name, "Location" to (file.absoluteFile.parent ?: "/"),
                "Archive size" to formatSize(file.length()), "Uncompressed size" to formatSize(unc),
                "Entries" to "$files file(s), $dirs folder(s)", "Compression" to ratio, "Modified" to formatDate(file.lastModified())
            )
        ) { showProps = false }
    }
}
