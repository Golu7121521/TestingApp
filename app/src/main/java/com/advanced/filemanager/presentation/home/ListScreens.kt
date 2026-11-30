@file:OptIn(ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.filemanager.data.model.toEntry
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.components.EmptyState
import com.advanced.filemanager.presentation.components.FileIcon
import com.advanced.filemanager.presentation.components.SectionLabel
import com.advanced.filemanager.presentation.components.appBarColors
import java.io.File

@Composable
private fun PathRow(path: String, onClick: () -> Unit) {
    val f = File(path)
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        FileIcon(f.toEntry(), 32.dp)
        Column(Modifier.padding(start = 12.dp)) {
            Text(f.name.ifEmpty { path }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(path, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
    HorizontalDivider(thickness = 0.5.dp)
}

@Composable
fun RecentsScreen(vm: MainViewModel) {
    val files by vm.recentFiles.collectAsStateWithLifecycle()
    val folders by vm.recentFolders.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Recent files") },
                actions = { TextButton(onClick = { vm.clearRecents() }) { Text("Clear history", color = Color.White) } }
            )
        }
    ) { pad ->
        if (files.isEmpty() && folders.isEmpty()) {
            EmptyState(Icons.Default.History, "No recent items", "Files and folders you open will appear here.", Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.padding(pad)) {
                if (files.isNotEmpty()) item { Column(Modifier.padding(horizontal = 16.dp)) { SectionLabel("Recently opened files") } }
                items(files) { p ->
                    PathRow(p) {
                        val f = File(p)
                        if (f.exists()) vm.openFile(f) else vm.event("This file no longer exists.")
                    }
                }
                if (folders.isNotEmpty()) item { Column(Modifier.padding(horizontal = 16.dp)) { SectionLabel("Recently accessed folders") } }
                items(folders) { p ->
                    PathRow(p) {
                        val f = File(p)
                        if (f.isDirectory) { vm.navigate(vm.active.value, f); vm.back() } else vm.event("This folder no longer exists.")
                    }
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(vm: MainViewModel) {
    val favs by vm.favorites.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Favorites") }
            )
        }
    ) { pad ->
        if (favs.isEmpty()) {
            EmptyState(Icons.Default.Star, "No favorites yet", "Open a folder's menu and choose \"Add to favorites\".", Modifier.padding(pad))
        } else {
            LazyColumn(Modifier.padding(pad)) {
                items(favs) { p ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            PathRow(p) {
                                val f = File(p)
                                if (f.isDirectory) { vm.navigate(vm.active.value, f); vm.back() } else vm.event("This folder no longer exists.")
                            }
                        }
                        TextButton(onClick = { vm.toggleFavorite(File(p)) }) { Text("Remove") }
                    }
                }
            }
        }
    }
}
