package com.audiostudio.pro.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.audiostudio.pro.BuildConfig
import com.audiostudio.pro.domain.model.ExportFormat
import com.audiostudio.pro.domain.model.StudioTheme
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.utils.AudioTimeUtils

@Composable
fun SettingsScreen(viewModel: MainViewModel) {
    val settings by viewModel.settings.collectAsState()
    val storage by viewModel.storageStats.collectAsState()
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageStats()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall)
        }

        // Theme Settings
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Studio Theme", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StudioTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = settings.theme == theme,
                                onClick = { viewModel.updateSettings { it.copy(theme = theme) } },
                                label = { Text(theme.displayName) }
                            )
                        }
                    }
                }
            }
        }

        // Default Export & Audio Quality
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Default Export & Audio Quality", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = settings.defaultExportFormat == fmt,
                                onClick = { viewModel.updateSettings { it.copy(defaultExportFormat = fmt) } },
                                label = { Text(fmt.extension.uppercase()) }
                            )
                        }
                    }
                    Text("Default Sample Rate", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(22050, 44100, 48000).forEach { sr ->
                            FilterChip(
                                selected = settings.defaultSampleRate == sr,
                                onClick = { viewModel.updateSettings { it.copy(defaultSampleRate = sr) } },
                                label = { Text("$sr Hz") }
                            )
                        }
                    }
                    Text("Default AAC Quality", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(128, 192, 256, 320).forEach { kbps ->
                            FilterChip(
                                selected = settings.defaultBitrateKbps == kbps,
                                onClick = { viewModel.updateSettings { it.copy(defaultBitrateKbps = kbps) } },
                                label = { Text("$kbps kbps") }
                            )
                        }
                    }
                }
            }
        }

        // Playback & Autosave
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Playback & Autosave", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Low-Latency Audio Buffer", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.lowLatencyPlayback,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(lowLatencyPlayback = v) } }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Project Autosave", modifier = Modifier.weight(1f))
                        Switch(
                            checked = settings.autosaveEnabled,
                            onCheckedChange = { v -> viewModel.updateSettings { it.copy(autosaveEnabled = v) } }
                        )
                    }
                    if (settings.autosaveEnabled) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60).forEach { sec ->
                                FilterChip(
                                    selected = settings.autosaveIntervalSeconds == sec,
                                    onClick = { viewModel.updateSettings { it.copy(autosaveIntervalSeconds = sec) } },
                                    label = { Text("Every ${sec}s") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Storage Information
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Storage Information", style = MaterialTheme.typography.titleMedium)
                    Text("Projects: ${AudioTimeUtils.formatFileSize(storage.projectsBytes)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Recordings: ${AudioTimeUtils.formatFileSize(storage.recordingsBytes)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Exports: ${AudioTimeUtils.formatFileSize(storage.exportsBytes)}", style = MaterialTheme.typography.bodyMedium)
                    Text("Temporary Cache: ${AudioTimeUtils.formatFileSize(storage.cacheBytes)}", style = MaterialTheme.typography.bodyMedium)
                    OutlinedButton(onClick = { viewModel.clearTemporaryCache() }) {
                        Text("Clear Temporary Cache")
                    }
                }
            }
        }

        // About, Privacy, Licenses
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("About Audio Studio Pro", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • ARM64-v8a",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Offline-first multitrack audio workstation built with Kotlin, Jetpack Compose, Material 3, Room, and native Android audio APIs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showPrivacyDialog = true }) { Text("Privacy Policy") }
                        TextButton(onClick = { showLicensesDialog = true }) { Text("Open-Source Licenses") }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    "Audio Studio Pro operates 100% locally on your device. No audio files, microphone recordings, project data, or personal information are collected, transmitted, or shared with external servers. No analytics or tracking SDKs are included."
                )
            },
            confirmButton = {
                Button(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            title = { Text("Open-Source Licenses") },
            text = {
                Text(
                    "This application uses open-source libraries licensed under the Apache License 2.0:\n\n" +
                        "• AndroidX Core, Lifecycle, Activity, Navigation, Room, DataStore\n" +
                        "• Jetpack Compose & Material 3\n" +
                        "• Kotlin Standard Library & Kotlinx Coroutines"
                )
            },
            confirmButton = {
                Button(onClick = { showLicensesDialog = false }) { Text("Close") }
            }
        )
    }
}
