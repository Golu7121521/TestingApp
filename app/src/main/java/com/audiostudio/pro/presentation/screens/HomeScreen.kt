package com.audiostudio.pro.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.utils.AudioTimeUtils
import java.io.File

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateEditor: () -> Unit,
    onNavigateEffects: () -> Unit,
    onNavigateRecord: () -> Unit,
    onNavigateProjects: () -> Unit,
    onNavigateExport: () -> Unit
) {
    val projects by viewModel.projects.collectAsState()
    val recentFiles by viewModel.recentFiles.collectAsState()
    val recoverableId by viewModel.recoverableProjectId.collectAsState()
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var newProjectName by remember { mutableStateOf("Studio Session") }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAudioUriToEditor(uri) { onNavigateEditor() }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Audio Studio Pro", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Mobile Multitrack Digital Audio Workstation",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (recoverableId != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Session Recovery Available", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Restore your last active project from autosave.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = {
                            viewModel.openProject(recoverableId!!) { onNavigateEditor() }
                        }) {
                            Text("Restore")
                        }
                    }
                }
            }
        }

        // Primary Dashboard Action Grid (2x3)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionCard(
                        title = "New Project",
                        subtitle = "Blank multitrack",
                        icon = Icons.Default.AddCircle,
                        modifier = Modifier.weight(1f),
                        onClick = { showNewProjectDialog = true }
                    )
                    DashboardActionCard(
                        title = "Import Audio",
                        subtitle = "WAV, MP3, FLAC, M4A",
                        icon = Icons.Default.AudioFile,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            audioPicker.launch(
                                arrayOf(
                                    "audio/*",
                                    "application/ogg"
                                )
                            )
                        }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionCard(
                        title = "Record Audio",
                        subtitle = "Live mic capture",
                        icon = Icons.Default.Mic,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateRecord
                    )
                    DashboardActionCard(
                        title = "Audio Tools",
                        subtitle = "EQ, Reverb, DSP",
                        icon = Icons.Default.Tune,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateEffects
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    DashboardActionCard(
                        title = "Recent Projects",
                        subtitle = "${projects.size} saved",
                        icon = Icons.Default.FolderOpen,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateProjects
                    )
                    DashboardActionCard(
                        title = "Export Audio",
                        subtitle = "WAV & AAC/M4A",
                        icon = Icons.Default.FileUpload,
                        modifier = Modifier.weight(1f),
                        onClick = onNavigateExport
                    )
                }
            }
        }

        // Recent Projects
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Projects", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onNavigateProjects) { Text("View All") }
            }
        }

        if (projects.isEmpty()) {
            item {
                Text(
                    "No projects yet. Create a new project or import an audio file to get started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(projects.take(4), key = { it.id }) { proj ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.openProject(proj.id) { onNavigateEditor() } },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(proj.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${proj.sampleRate} Hz",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { viewModel.openProject(proj.id) { onNavigateEditor() } }) {
                            Text("Open")
                        }
                    }
                }
            }
        }

        // Recent Imported Audio Files
        if (recentFiles.isNotEmpty()) {
            item {
                Text("Recent Imported Audio", style = MaterialTheme.typography.titleMedium)
            }
            items(recentFiles.take(5)) { file ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.fileName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${file.format} • ${AudioTimeUtils.formatDurationShort(file.durationMs)} • " +
                                    "${file.sampleRate} Hz • ${file.channelCount}ch • ${AudioTimeUtils.formatFileSize(file.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.previewLocalFile(file.localWavPath) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Preview")
                        }
                        TextButton(onClick = {
                            viewModel.importLocalWavToEditor(File(file.localWavPath), file.fileName) {
                                onNavigateEditor()
                            }
                        }) {
                            Text("Add")
                        }
                    }
                }
            }
        }
    }

    if (showNewProjectDialog) {
        AlertDialog(
            onDismissRequest = { showNewProjectDialog = false },
            title = { Text("Create New Project") },
            text = {
                OutlinedTextField(
                    value = newProjectName,
                    onValueChange = { newProjectName = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    showNewProjectDialog = false
                    viewModel.createNewProject(newProjectName) { onNavigateEditor() }
                }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewProjectDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DashboardActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(92.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
