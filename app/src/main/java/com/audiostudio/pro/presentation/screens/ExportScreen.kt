package com.audiostudio.pro.presentation.screens

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.audiostudio.pro.domain.model.ExportFormat
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.utils.AudioTimeUtils
import java.io.File

@Composable
fun ExportScreen(viewModel: MainViewModel) {
    val context = LocalContext.current
    val project by viewModel.activeProject.collectAsState()
    val config by viewModel.exportConfig.collectAsState()
    val isExporting by viewModel.isExporting.collectAsState()
    val progress by viewModel.exportProgress.collectAsState()
    val lastResult by viewModel.lastExportResult.collectAsState()

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(config.format.mimeType)
    ) { uri ->
        if (uri != null) {
            viewModel.startExport(destinationSafUri = uri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Export Audio Mixdown", style = MaterialTheme.typography.headlineSmall)
            Text(
                project?.let { "Project: ${it.name} (${AudioTimeUtils.formatDurationShort(it.totalDurationMs)})" }
                    ?: "Open a project with audio clips to export.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Output Filename
        item {
            OutlinedTextField(
                value = config.fileName,
                onValueChange = { name -> viewModel.updateExportConfig { it.copy(fileName = name) } },
                label = { Text("Output Filename") },
                suffix = { Text(".${config.format.extension}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Output Format (Only genuinely supported encoders shown)
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Output Format", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = config.format == fmt,
                                onClick = { viewModel.updateExportConfig { it.copy(format = fmt) } },
                                label = { Text(fmt.displayName) }
                            )
                        }
                    }
                    Text(
                        "Android provides native PCM WAV writing and hardware AAC/M4A encoding. Unsupported encoders are hidden.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Sample Rate, Channels, Bit Depth / Bitrate
        item {
            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Sample Rate", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(22050, 44100, 48000).forEach { sr ->
                            FilterChip(
                                selected = config.sampleRate == sr,
                                onClick = { viewModel.updateExportConfig { it.copy(sampleRate = sr) } },
                                label = { Text("$sr Hz") }
                            )
                        }
                    }

                    Text("Channels", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = config.channels == 1,
                            onClick = { viewModel.updateExportConfig { it.copy(channels = 1) } },
                            label = { Text("Mono") }
                        )
                        FilterChip(
                            selected = config.channels == 2,
                            onClick = { viewModel.updateExportConfig { it.copy(channels = 2) } },
                            label = { Text("Stereo") }
                        )
                    }

                    if (config.format.supportsBitDepth) {
                        Text("Bit Depth (WAV)", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(16, 24).forEach { bits ->
                                FilterChip(
                                    selected = config.bitDepth == bits,
                                    onClick = { viewModel.updateExportConfig { it.copy(bitDepth = bits) } },
                                    label = { Text("$bits-bit PCM") }
                                )
                            }
                        }
                    }

                    if (config.format.supportsBitrate) {
                        Text("AAC Bitrate", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(128, 192, 256, 320).forEach { kbps ->
                                FilterChip(
                                    selected = config.bitrateKbps == kbps,
                                    onClick = { viewModel.updateExportConfig { it.copy(bitrateKbps = kbps) } },
                                    label = { Text("$kbps kbps") }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Export Actions & Progress
        item {
            if (isExporting) {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Exporting Mixdown (${(progress * 100).toInt()}%)...", style = MaterialTheme.typography.titleMedium)
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(onClick = { viewModel.cancelExport() }) {
                            Icon(Icons.Default.Cancel, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Export")
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            saveDocumentLauncher.launch("${config.fileName}.${config.format.extension}")
                        },
                        enabled = (project?.totalDurationMs ?: 0L) > 0L,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Choose Folder & Export")
                    }
                    OutlinedButton(
                        onClick = { viewModel.startExport(null) },
                        enabled = (project?.totalDurationMs ?: 0L) > 0L
                    ) {
                        Text("Quick Export")
                    }
                }
            }
        }

        // Result & Share Card
        lastResult?.let { res ->
            item {
                Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (res.success && res.outputFilePath != null) {
                            Text("Export Validated & Ready", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "File: ${File(res.outputFilePath).name}\nSize: ${AudioTimeUtils.formatFileSize(res.fileSizeBytes)} • Duration: ${AudioTimeUtils.formatDurationShort(res.durationMs)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(onClick = {
                                val file = File(res.outputFilePath)
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = config.format.mimeType
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Exported Audio"))
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Share Exported Audio")
                            }
                        } else {
                            Text(
                                "Export Failed",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(res.errorMessage ?: "Unknown export error", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}
