@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.advanced.filemanager.presentation.search

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.advanced.filemanager.data.model.FileCategory
import com.advanced.filemanager.data.model.toEntry
import com.advanced.filemanager.presentation.Route
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.FileIcon
import com.advanced.filemanager.presentation.components.appBarColors
import com.advanced.filemanager.utils.formatDate
import com.advanced.filemanager.utils.formatSize
import java.io.File

@Composable
fun SearchScreen(
    route: Route.Search,
    defaultRoot: File,
    onBack: () -> Unit,
    onOpen: (File) -> Unit,
    onShowInFolder: (File) -> Unit
) {
    val vm: SearchViewModel = viewModel(key = "search:${route.category}:${route.root}")
    LaunchedEffect(route) {
        vm.init("${route.category}:${route.root}", route.root?.let { File(it) } ?: defaultRoot, route.category)
    }
    var showFilters by remember { mutableStateOf(false) }
    var dateMenu by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = {
                    if (route.category != null) {
                        Text(route.category.label)
                    } else {
                        OutlinedTextField(
                            value = vm.query,
                            onValueChange = { vm.onQueryChange(it) },
                            placeholder = { Text("Search by name", color = Color.White.copy(alpha = 0.6f)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { vm.start() }),
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                                cursorColor = Color.White
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                actions = {
                    if (vm.query.isNotEmpty()) IconButton(onClick = { vm.onQueryChange("") }) { Icon(Icons.Default.Close, "Clear") }
                    IconButton(onClick = { vm.start() }) { Icon(Icons.Default.Search, "Search") }
                }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = !vm.allStorage, onClick = { vm.allStorage = false }, label = { Text("This folder") })
                FilterChip(selected = vm.allStorage, onClick = { vm.allStorage = true }, label = { Text("All storage") })
                FilterChip(selected = vm.caseSensitive, onClick = { vm.caseSensitive = !vm.caseSensitive }, label = { Text("Aa") })
                FilterChip(selected = vm.includeHidden, onClick = { vm.includeHidden = !vm.includeHidden }, label = { Text("Hidden") })
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showFilters = !showFilters }) { Text(if (showFilters) "Hide filters" else "More filters") }
                if (!vm.allStorage) Text(vm.rootLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showFilters) {
                Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = vm.extension, onValueChange = { vm.extension = it }, singleLine = true,
                        label = { Text("Extensions (e.g. txt, jpg)") }, modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = vm.minMb, onValueChange = { vm.minMb = it }, singleLine = true,
                            label = { Text("Min size (MB)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = vm.maxMb, onValueChange = { vm.maxMb = it }, singleLine = true,
                            label = { Text("Max size (MB)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Modified: ")
                        androidx.compose.foundation.layout.Box {
                            TextButton(onClick = { dateMenu = true }) { Text(vm.dateRange.label) }
                            DropdownMenu(expanded = dateMenu, onDismissRequest = { dateMenu = false }) {
                                DateRange.entries.forEach { r ->
                                    DropdownMenuItem(text = { Text(r.label) }, onClick = { vm.dateRange = r; dateMenu = false })
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = vm.category == null, onClick = { vm.category = null }, label = { Text("Any type") })
                        FileCategory.entries.forEach { c ->
                            FilterChip(selected = vm.category == c, onClick = { vm.category = c }, label = { Text(c.label) })
                        }
                    }
                }
            }
            if (vm.running) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Scanned ${vm.scanned} items - ${vm.results.size} found", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    TextButton(onClick = { vm.cancel() }) { Text("Cancel") }
                }
            } else if (vm.finished) {
                Text("Done: ${vm.results.size} result(s) from ${vm.scanned} scanned items", Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.labelMedium)
            }
            HorizontalDivider()
            if (vm.results.isEmpty() && !vm.running) {
                if (vm.finished) {
                    EmptyState(Icons.Default.Search, "No results", "Try different words or filters.")
                } else {
                    val hints = if (vm.query.isNotBlank()) vm.suggestions else vm.history
                    LazyColumn {
                        if (vm.query.isBlank() && hints.isNotEmpty()) {
                            item {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Search history", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { vm.clearHistory() }) { Text("Clear") }
                                }
                            }
                        }
                        items(hints) { h ->
                            Row(
                                Modifier.fillMaxWidth().clickable { vm.onQueryChange(h); vm.start() }.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.History, null, Modifier.padding(end = 12.dp))
                                Text(h)
                            }
                        }
                    }
                }
            } else {
                LazyColumn {
                    items(vm.results, key = { it.absolutePath }) { f ->
                        val e = f.toEntry()
                        Row(
                            Modifier.fillMaxWidth()
                                .combinedClickable(onClick = { onOpen(f) }, onLongClick = { onShowInFolder(f) })
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FileIcon(e, 36.dp)
                            Column(Modifier.padding(start = 10.dp)) {
                                Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(f.absoluteFile.parent ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    (if (e.isDirectory) "" else formatSize(e.size) + "  ") + formatDate(e.modified),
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
