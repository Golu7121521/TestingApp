package com.audiostudio.pro.presentation.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.audiostudio.pro.domain.model.RecordingItem
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.presentation.components.InputLevelMeter
import com.audiostudio.pro.presentation.components.LiveRecordingWaveform
import com.audiostudio.pro.recording.RecordingState
import com.audiostudio.pro.ui.theme.StudioCoral
import com.audiostudio.pro.utils.AudioTimeUtils
import java.io.File

@Composable
fun RecordScreen(
    viewModel: MainViewModel,
    onImportToEditor: () -> Unit
) {
    val context = LocalContext.current
    val recState by viewModel.recordingState.collectAsState()
    val elapsedMs by viewModel.recordingElapsedMs.collectAsState()
    val levelDb by viewModel.recordingLevelDb.collectAsState()
    val liveWaveform by viewModel.liveRecordingWaveform.collectAsState()
    val savedRecordings by viewModel.savedRecordings.collectAsState()

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedNote by remember { mutableStateOf(false) }
    var renamingItem by remember { mutableStateOf<RecordingItem?>(null) }
    var renameText by remember { mutableStateOf("") }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        permissionDeniedNote = !granted
        if (granted) {
            viewModel.startRecording()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Audio Recorder", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Capture uncompressed 16-bit PCM WAV directly into your studio.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (permissionDeniedNote && !hasMicPermission) {
            item {
                Card(shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Microphone Permission Required", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Audio Studio Pro needs microphone access only while recording. Enable it in Android Settings or grant permission when tapping Record.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Timer + Waveform + Meter
        item {
            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = AudioTimeUtils.formatTimecode(elapsedMs),
                        style = MaterialTheme.typography.headlineLarge,
                        color = if (recState == RecordingState.RECORDING) StudioCoral else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = when (recState) {
                            RecordingState.IDLE -> "Ready to Record"
                            RecordingState.RECORDING -> "Recording Live..."
                            RecordingState.PAUSED -> "Recording Paused"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LiveRecordingWaveform(peaks = liveWaveform)
                    InputLevelMeter(levelDb = levelDb)

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (recState) {
                            RecordingState.IDLE -> {
                                Button(
                                    onClick = {
                                        if (hasMicPermission) {
                                            viewModel.startRecording()
                                        } else {
                                            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioCoral)
                                ) {
                                    Icon(Icons.Default.FiberManualRecord, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Record")
                                }
                            }
                            RecordingState.RECORDING -> {
                                OutlinedButton(onClick = { viewModel.pauseRecording() }) {
                                    Icon(Icons.Default.Pause, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pause")
                                }
                                Button(onClick = { viewModel.stopRecording() }) {
                                    Icon(Icons.Default.Stop, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop & Save")
                                }
                            }
                            RecordingState.PAUSED -> {
                                Button(onClick = { viewModel.resumeRecording() }) {
                                    Icon(Icons.Default.FiberManualRecord, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Resume")
                                }
                                OutlinedButton(onClick = { viewModel.stopRecording() }) {
                                    Icon(Icons.Default.Stop, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop & Save")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Recordings
        item {
            Text("Saved Recordings (${savedRecordings.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (savedRecordings.isEmpty()) {
            item {
                Text(
                    "Your recorded WAV clips will appear here for preview, renaming, and one-tap import into the editor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(savedRecordings, key = { it.filePath }) { rec ->
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${AudioTimeUtils.formatDurationShort(rec.durationMs)} • ${rec.sampleRate} Hz • ${AudioTimeUtils.formatFileSize(rec.fileSizeBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { viewModel.previewLocalFile(rec.filePath) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Preview Recording")
                        }
                        IconButton(onClick = {
                            renamingItem = rec
                            renameText = rec.name
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Rename Recording")
                        }
                        IconButton(onClick = {
                            viewModel.importLocalWavToEditor(File(rec.filePath), rec.name) {
                                onImportToEditor()
                            }
                        }) {
                            Icon(Icons.Default.Input, contentDescription = "Import to Editor")
                        }
                    }
                }
            }
        }
    }

    if (renamingItem != null) {
        AlertDialog(
            onDismissRequest = { renamingItem = null },
            title = { Text("Rename Recording") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Recording Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameRecording(renamingItem!!, renameText)
                    renamingItem = null
                }) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renamingItem = null }) { Text("Cancel") }
            }
        )
    }
}
