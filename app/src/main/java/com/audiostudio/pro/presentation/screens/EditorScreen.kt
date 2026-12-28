package com.audiostudio.pro.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.presentation.components.MultitrackWaveformTimeline
import com.audiostudio.pro.utils.AudioTimeUtils
import java.util.Locale

@Composable
fun EditorScreen(
    viewModel: MainViewModel,
    onNavigateExport: () -> Unit
) {
    val project by viewModel.activeProject.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val playheadMs by viewModel.playheadMs.collectAsState()
    val selection by viewModel.selection.collectAsState()
    val zoomLevel by viewModel.zoomLevel.collectAsState()
    val selectedTrackId by viewModel.selectedTrackId.collectAsState()
    val selectedClipId by viewModel.selectedClipId.collectAsState()
    val canUndo by viewModel.canUndo.collectAsState()
    val canRedo by viewModel.canRedo.collectAsState()
    val hasClipboard by viewModel.hasClipboard.collectAsState()

    var renamingTrackId by remember { mutableStateOf<String?>(null) }
    var renameTrackText by remember { mutableStateOf("") }

    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importAudioUriToEditor(uri)
    }

    val activeProject = project
    if (activeProject == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No Active Project", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                "Create a multitrack session or import an audio file to begin editing.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = { viewModel.createNewProject("New Studio Project") }) {
                    Text("New Project")
                }
                OutlinedButton(onClick = { importPicker.launch(arrayOf("audio/*", "application/ogg")) }) {
                    Text("Import Audio")
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Project Header & Transport Bar
        item {
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(activeProject.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${AudioTimeUtils.formatTimecode(playheadMs)} / ${AudioTimeUtils.formatTimecode(activeProject.totalDurationMs)} • ${activeProject.sampleRate} Hz",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { viewModel.undo() }, enabled = canUndo) {
                            Icon(Icons.Default.Undo, contentDescription = "Undo")
                        }
                        IconButton(onClick = { viewModel.redo() }, enabled = canRedo) {
                            Icon(Icons.Default.Redo, contentDescription = "Redo")
                        }
                        IconButton(onClick = { viewModel.saveActiveProjectNow() }) {
                            Icon(Icons.Default.Save, contentDescription = "Save Project")
                        }
                        IconButton(onClick = onNavigateExport) {
                            Icon(Icons.Default.FileUpload, contentDescription = "Export Audio")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Transport Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(onClick = { viewModel.togglePlayPause() }) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play"
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (isPlaying) "Pause" else "Play")
                        }
                        OutlinedButton(onClick = { viewModel.stopPlayback() }) {
                            Icon(Icons.Default.Stop, contentDescription = "Stop")
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { viewModel.zoomOut() }) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out")
                        }
                        Text(
                            String.format(Locale.US, "%.1fx", zoomLevel),
                            style = MaterialTheme.typography.labelMedium
                        )
                        IconButton(onClick = { viewModel.zoomIn() }) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In")
                        }
                    }
                }
            }
        }

        // Interactive Waveform Timeline
        item {
            MultitrackWaveformTimeline(
                tracks = activeProject.tracks,
                totalDurationMs = activeProject.totalDurationMs,
                playheadMs = playheadMs,
                selection = selection,
                zoomLevel = zoomLevel,
                selectedTrackId = selectedTrackId,
                selectedClipId = selectedClipId,
                onSeek = { viewModel.seekTo(it) },
                onSelectClip = { trackId, clipId -> viewModel.selectClip(trackId, clipId) }
            )
        }

        // Selection & Editing Toolbar
        item {
            Card(shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (selection.isValid) {
                                "Selection: ${AudioTimeUtils.formatTimecode(selection.startMs)} – ${AudioTimeUtils.formatTimecode(selection.endMs)}"
                            } else {
                                "Selection: None (tap timeline & set In/Out)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (selection.isValid) {
                            TextButton(onClick = { viewModel.clearSelection() }) { Text("Clear") }
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(onClick = { viewModel.setSelectionStartToPlayhead() }, label = { Text("Set Start") })
                        AssistChip(onClick = { viewModel.setSelectionEndToPlayhead() }, label = { Text("Set End") })
                        AssistChip(
                            onClick = { viewModel.cutSelection() },
                            label = { Text("Cut") },
                            leadingIcon = { Icon(Icons.Default.ContentCut, null) }
                        )
                        AssistChip(
                            onClick = { viewModel.copySelection() },
                            label = { Text("Copy") },
                            leadingIcon = { Icon(Icons.Default.ContentCopy, null) }
                        )
                        AssistChip(
                            onClick = { viewModel.pasteAtPlayhead() },
                            enabled = hasClipboard,
                            label = { Text("Paste") },
                            leadingIcon = { Icon(Icons.Default.ContentPaste, null) }
                        )
                        AssistChip(
                            onClick = { viewModel.deleteSelection() },
                            label = { Text("Delete") },
                            leadingIcon = { Icon(Icons.Default.Delete, null) }
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AssistChip(onClick = { viewModel.splitAtPlayhead() }, label = { Text("Split") })
                        AssistChip(onClick = { viewModel.trimStartToPlayhead() }, label = { Text("Trim Start") })
                        AssistChip(onClick = { viewModel.trimEndToPlayhead() }, label = { Text("Trim End") })
                        AssistChip(onClick = { viewModel.duplicateSelectedClip() }, label = { Text("Duplicate Clip") })
                        AssistChip(onClick = { viewModel.nudgeSelectedClip(-500L) }, label = { Text("Move -0.5s") })
                        AssistChip(onClick = { viewModel.nudgeSelectedClip(500L) }, label = { Text("Move +0.5s") })
                    }
                }
            }
        }

        // Track Controls Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Tracks (${activeProject.tracks.size})", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = { importPicker.launch(arrayOf("audio/*", "application/ogg")) }) {
                    Icon(Icons.Default.AudioFile, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Import Clip")
                }
                Button(onClick = { viewModel.addNewTrack() }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Track")
                }
            }
        }

        // Track Mixer Strips
        items(activeProject.tracks, key = { it.id }) { track ->
            val isSelected = track.id == selectedTrackId
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                onClick = { viewModel.selectTrack(track.id) }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            track.name,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            renamingTrackId = track.id
                            renameTrackText = track.name
                        }) { Text("Rename") }
                        FilterChip(
                            selected = track.isMuted,
                            onClick = { viewModel.toggleTrackMute(track.id) },
                            label = { Text("M") }
                        )
                        FilterChip(
                            selected = track.isSolo,
                            onClick = { viewModel.toggleTrackSolo(track.id) },
                            label = { Text("S") }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Vol", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp))
                        Slider(
                            value = track.volume,
                            onValueChange = { viewModel.updateTrackVolume(track.id, it) },
                            valueRange = 0f..1.5f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${(track.volume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(40.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Pan", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(34.dp))
                        Slider(
                            value = track.pan,
                            onValueChange = { viewModel.updateTrackPan(track.id, it) },
                            valueRange = -1f..1f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            when {
                                track.pan < -0.05f -> "L${(-track.pan * 100).toInt()}"
                                track.pan > 0.05f -> "R${(track.pan * 100).toInt()}"
                                else -> "C"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(40.dp)
                        )
                    }
                }
            }
        }
    }

    if (renamingTrackId != null) {
        AlertDialog(
            onDismissRequest = { renamingTrackId = null },
            title = { Text("Rename Track") },
            text = {
                OutlinedTextField(
                    value = renameTrackText,
                    onValueChange = { renameTrackText = it },
                    label = { Text("Track Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameTrack(renamingTrackId!!, renameTrackText)
                    renamingTrackId = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingTrackId = null }) { Text("Cancel") }
            }
        )
    }
}
