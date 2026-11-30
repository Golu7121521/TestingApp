@file:OptIn(ExperimentalMaterial3Api::class)

package com.advanced.filemanager.presentation.settings

import android.content.Context
import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.filemanager.data.model.FolderPlacement
import com.advanced.filemanager.data.model.SortOrder
import com.advanced.filemanager.data.model.ThemeMode
import com.advanced.filemanager.data.model.ViewMode
import com.advanced.filemanager.data.repository.SettingKeys
import com.advanced.filemanager.filesystem.Storage
import com.advanced.filemanager.presentation.MainViewModel
import com.advanced.filemanager.presentation.components.AboutDialog
import com.advanced.filemanager.presentation.components.RadioRow
import com.advanced.filemanager.presentation.components.SectionLabel
import com.advanced.filemanager.presentation.components.appBarColors
import java.io.File

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var choice by remember { mutableStateOf<String?>(null) }
    var about by remember { mutableStateOf(false) }
    var customDir by remember { mutableStateOf(false) }
    val version = remember { appVersion(ctx) }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = appBarColors(),
                navigationIcon = { IconButton(onClick = { vm.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Settings") }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Column(Modifier.padding(horizontal = 16.dp)) { SectionLabel("Appearance") }
            ChoiceRow("Theme", s.theme.label) { choice = "theme" }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Font size: ${(s.fontScale * 100).toInt()}%")
                Slider(value = s.fontScale, onValueChange = { vm.setSetting(SettingKeys.FONT_SCALE, (it * 20).toInt() / 20f) }, valueRange = 0.8f..1.4f)
            }
            Column(Modifier.padding(horizontal = 16.dp)) { SectionLabel("Browsing") }
            ChoiceRow("Default opening directory", if (s.startDir.isBlank()) "Internal storage" else s.startDir) { choice = "start" }
            ChoiceRow("Default panel", if (s.defaultPanel == 0) "Left" else "Right") { choice = "panel" }
            ChoiceRow("Default sorting", s.sort.label) { choice = "sort" }
            ChoiceRow("Folder placement", s.folders.label) { choice = "folders" }
            ChoiceRow("Default view mode", s.view.label) { choice = "view" }
            SwitchRow("Show hidden files", s.showHidden) { vm.setSetting(SettingKeys.SHOW_HIDDEN, it) }
            SwitchRow("Show file extensions", s.showExt) { vm.setSetting(SettingKeys.SHOW_EXT, it) }
            Column(Modifier.padding(horizontal = 16.dp)) { SectionLabel("Safety and feedback") }
            SwitchRow("Confirm before deletion", s.confirmDelete) { vm.setSetting(SettingKeys.CONFIRM_DELETE, it) }
            SwitchRow("Confirm before overwriting", s.confirmOverwrite) { vm.setSetting(SettingKeys.CONFIRM_OVERWRITE, it) }
            SwitchRow("Haptic feedback", s.haptic) { vm.setSetting(SettingKeys.HAPTIC, it) }
            Column(Modifier.padding(horizontal = 16.dp)) { SectionLabel("About") }
            ChoiceRow("About application", "Advanced File Manager") { about = true }
            ChoiceRow("App version", version) {}
        }
    }

    if (about) AboutDialog(version) { about = false }

    choice?.let { c ->
        AlertDialog(
            onDismissRequest = { choice = null },
            title = { Text("Choose") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when (c) {
                        "theme" -> ThemeMode.entries.forEach { o -> RadioRow(o.label, s.theme == o) { vm.setSetting(SettingKeys.THEME, o.name); choice = null } }
                        "sort" -> SortOrder.entries.forEach { o -> RadioRow(o.label, s.sort == o) { vm.setSetting(SettingKeys.SORT, o.name); choice = null } }
                        "folders" -> FolderPlacement.entries.forEach { o -> RadioRow(o.label, s.folders == o) { vm.setSetting(SettingKeys.FOLDERS, o.name); choice = null } }
                        "view" -> ViewMode.entries.forEach { o -> RadioRow(o.label, s.view == o) { vm.setSetting(SettingKeys.VIEW, o.name); choice = null } }
                        "panel" -> {
                            RadioRow("Left", s.defaultPanel == 0) { vm.setSetting(SettingKeys.DEFAULT_PANEL, 0); choice = null }
                            RadioRow("Right", s.defaultPanel == 1) { vm.setSetting(SettingKeys.DEFAULT_PANEL, 1); choice = null }
                        }
                        "start" -> {
                            val opts = listOf(
                                "Internal storage" to Storage.primaryRoot(),
                                "Downloads" to Storage.publicDir(Environment.DIRECTORY_DOWNLOADS),
                                "Documents" to Storage.publicDir(Environment.DIRECTORY_DOCUMENTS),
                                "DCIM" to Storage.publicDir(Environment.DIRECTORY_DCIM),
                                "Pictures" to Storage.publicDir(Environment.DIRECTORY_PICTURES)
                            )
                            opts.forEach { (label, dir) ->
                                RadioRow(label, s.startDir == dir.absolutePath || (s.startDir.isBlank() && label == "Internal storage")) {
                                    vm.setSetting(SettingKeys.START_DIR, dir.absolutePath); choice = null
                                }
                            }
                            TextButton(onClick = { choice = null; customDir = true }) { Text("Custom path...") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choice = null }) { Text("Close") } }
        )
    }

    if (customDir) {
        var path by remember { mutableStateOf(s.startDir) }
        val valid = File(path.trim()).isDirectory
        AlertDialog(
            onDismissRequest = { customDir = false },
            title = { Text("Default opening directory") },
            text = {
                OutlinedTextField(
                    value = path, onValueChange = { path = it }, isError = !valid,
                    supportingText = { if (!valid) Text("This folder does not exist.") }
                )
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = { vm.setSetting(SettingKeys.START_DIR, File(path.trim()).absolutePath); customDir = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { customDir = false }) { Text("Cancel") } }
        )
    }
}

private fun appVersion(ctx: Context): String = try {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "1.0.0"
} catch (e: Exception) {
    "1.0.0"
}

@Composable
private fun ChoiceRow(title: String, value: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider(thickness = 0.5.dp)
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
    HorizontalDivider(thickness = 0.5.dp)
}
