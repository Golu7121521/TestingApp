package com.example.videoeditor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
fun EditorScreen(vm: EditorViewModel = viewModel()) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addClips(uris)
    }
    val busy = vm.exportState == ExportState.RUNNING
    val clip = vm.clips.getOrNull(vm.selectedIndex)

    Column(
        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Video Editor", style = MaterialTheme.typography.headlineSmall)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker.launch(arrayOf("video/*")) }, enabled = !busy) {
                Text("Add Videos")
            }
            OutlinedButton(onClick = vm::startExport, enabled = vm.clips.isNotEmpty() && !busy) {
                Text("Export")
            }
        }

        if (clip == null) {
            Text("No clips yet. Tap 'Add Videos' to pick videos from your phone.")
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                PreviewPlayer(clip)
            }
            TrimEditor(clip) { start, end -> vm.setTrim(vm.selectedIndex, start, end) }
        }

        Text("Timeline (${vm.clips.size} clips)", style = MaterialTheme.typography.titleSmall)

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(vm.clips, key = { _, c -> c.id }) { index, c ->
                val selected = index == vm.selectedIndex
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { vm.selectedIndex = index },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            c.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            "Used ${formatTime(c.trimmedMs)} of ${formatTime(c.durationMs)}" +
                                "${if (c.muted) " | Muted" else ""}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row {
                            TextButton(onClick = { vm.move(index, -1) }, enabled = index > 0 && !busy) {
                                Text("Up")
                            }
                            TextButton(
                                onClick = { vm.move(index, 1) },
                                enabled = index < vm.clips.lastIndex && !busy
                            ) { Text("Down") }
                            TextButton(onClick = { vm.toggleMute(index) }, enabled = !busy) {
                                Text(if (c.muted) "Unmute" else "Mute")
                            }
                            TextButton(onClick = { vm.remove(index) }, enabled = !busy) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
        }

        ExportStatus(vm)
    }
}

@Composable
private fun PreviewPlayer(clip: Clip) {
    val context = LocalContext.current
    val exo = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(exo) {
        onDispose { exo.release() }
    }
    LaunchedEffect(clip.id, clip.startMs, clip.endMs) {
        exo.setMediaItem(
            MediaItem.Builder()
                .setUri(clip.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.startMs)
                        .setEndPositionMs(clip.endMs)
                        .build()
                )
                .build()
        )
        exo.prepare()
    }
    LaunchedEffect(clip.muted) {
        exo.volume = if (clip.muted) 0f else 1f
    }
    AndroidView(
        factory = { PlayerView(it).apply { player = exo } },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun TrimEditor(clip: Clip, onTrim: (Long, Long) -> Unit) {
    val total = clip.durationMs.toFloat()
    var range by remember(clip.id, clip.startMs, clip.endMs) {
        mutableStateOf(clip.startMs.toFloat()..clip.endMs.toFloat())
    }
    Column {
        Text(
            "Start ${formatTime(range.start.toLong())}   " +
                "End ${formatTime(range.endInclusive.toLong())}   " +
                "Length ${formatTime((range.endInclusive - range.start).toLong())}",
            style = MaterialTheme.typography.bodySmall
        )
        RangeSlider(
            value = range,
            onValueChange = { range = it },
            valueRange = 0f..total,
            onValueChangeFinished = {
                val minLen = minOf(MIN_CLIP_MS, clip.durationMs)
                val s = range.start.toLong().coerceIn(0L, clip.durationMs - minLen)
                val e = range.endInclusive.toLong().coerceIn(s + minLen, clip.durationMs)
                range = s.toFloat()..e.toFloat()
                onTrim(s, e)
            }
        )
    }
}

@Composable
private fun ExportStatus(vm: EditorViewModel) {
    when (vm.exportState) {
        ExportState.RUNNING -> {
            LinearProgressIndicator(progress = vm.exportProgress, modifier = Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Exporting ${(vm.exportProgress * 100).toInt()}%")
                TextButton(onClick = vm::cancelExport) { Text("Cancel") }
            }
        }
        else -> {
            if (vm.message.isNotEmpty()) Text(vm.message)
        }
    }
}
