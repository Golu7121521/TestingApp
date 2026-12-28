package com.audiostudio.pro.presentation.screens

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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.audiostudio.pro.effects.OfflineEffectOperation
import com.audiostudio.pro.presentation.MainViewModel
import java.util.Locale

@Composable
fun EffectsScreen(viewModel: MainViewModel) {
    val fx by viewModel.effectConfig.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val project by viewModel.activeProject.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Audio Effects & DSP", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        project?.name ?: "No active project loaded",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(onClick = { viewModel.resetEffects() }) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Reset")
                }
            }
        }

        // Live Preview Bar
        item {
            Card(shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.togglePlayPause() },
                        enabled = (project?.totalDurationMs ?: 0L) > 0L
                    ) {
                        Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPlaying) "Pause Preview" else "Live Preview")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.BAKE_REALTIME_CHAIN)
                        },
                        enabled = (project?.totalDurationMs ?: 0L) > 0L
                    ) {
                        Text("Bake Live FX")
                    }
                }
            }
        }

        // REAL-TIME EFFECTS SECTION
        item {
            EffectSectionCard(
                title = "Volume, Balance & Playback Speed",
                badge = "Real-Time Preview"
            ) {
                EffectSlider(
                    label = "Master Gain",
                    value = fx.volumeDb,
                    range = -24f..18f,
                    valueLabel = String.format(Locale.US, "%+.1f dB", fx.volumeDb),
                    onChange = { v -> viewModel.updateEffects { it.copy(volumeDb = v) } }
                )
                EffectSlider(
                    label = "Channel Balance",
                    value = fx.channelBalance,
                    range = -1f..1f,
                    valueLabel = when {
                        fx.channelBalance < -0.05f -> "Left ${(-fx.channelBalance * 100).toInt()}%"
                        fx.channelBalance > 0.05f -> "Right ${(fx.channelBalance * 100).toInt()}%"
                        else -> "Center"
                    },
                    onChange = { v -> viewModel.updateEffects { it.copy(channelBalance = v) } }
                )
                EffectSlider(
                    label = "Playback Speed",
                    value = fx.playbackSpeed,
                    range = 0.5f..2.0f,
                    valueLabel = String.format(Locale.US, "%.2fx", fx.playbackSpeed),
                    onChange = { v -> viewModel.updateEffects { it.copy(playbackSpeed = v) } }
                )
            }
        }

        item {
            EffectSectionCard(
                title = "5-Band Parametric Equalizer & Tone",
                badge = "Real-Time Preview"
            ) {
                EffectSlider("60 Hz (Sub)", fx.eq60HzDb, -12f..12f, String.format(Locale.US, "%+.1f dB", fx.eq60HzDb)) { v ->
                    viewModel.updateEffects { it.copy(eq60HzDb = v) }
                }
                EffectSlider("230 Hz (Low)", fx.eq230HzDb, -12f..12f, String.format(Locale.US, "%+.1f dB", fx.eq230HzDb)) { v ->
                    viewModel.updateEffects { it.copy(eq230HzDb = v) }
                }
                EffectSlider("910 Hz (Mid)", fx.eq910HzDb, -12f..12f, String.format(Locale.US, "%+.1f dB", fx.eq910HzDb)) { v ->
                    viewModel.updateEffects { it.copy(eq910HzDb = v) }
                }
                EffectSlider("3.6 kHz (Presence)", fx.eq3600HzDb, -12f..12f, String.format(Locale.US, "%+.1f dB", fx.eq3600HzDb)) { v ->
                    viewModel.updateEffects { it.copy(eq3600HzDb = v) }
                }
                EffectSlider("14 kHz (Air)", fx.eq14000HzDb, -12f..12f, String.format(Locale.US, "%+.1f dB", fx.eq14000HzDb)) { v ->
                    viewModel.updateEffects { it.copy(eq14000HzDb = v) }
                }
                EffectSlider("Bass Boost", fx.bassBoostDb, 0f..12f, String.format(Locale.US, "+%.1f dB", fx.bassBoostDb)) { v ->
                    viewModel.updateEffects { it.copy(bassBoostDb = v) }
                }
                EffectSlider("Treble Adjustment", fx.trebleDb, -12f..12f, String.format(Locale.US, "%+.1f dB", fx.trebleDb)) { v ->
                    viewModel.updateEffects { it.copy(trebleDb = v) }
                }
            }
        }

        item {
            EffectSectionCard(
                title = "Reverb & Echo",
                badge = "Real-Time Preview"
            ) {
                EffectSlider("Reverb Mix", fx.reverbWet, 0f..1f, "${(fx.reverbWet * 100).toInt()}%") { v ->
                    viewModel.updateEffects { it.copy(reverbWet = v) }
                }
                EffectSlider("Reverb Room Size", fx.reverbRoomSize, 0.1f..1f, "${(fx.reverbRoomSize * 100).toInt()}%") { v ->
                    viewModel.updateEffects { it.copy(reverbRoomSize = v) }
                }
                EffectSlider("Echo Mix", fx.echoWet, 0f..1f, "${(fx.echoWet * 100).toInt()}%") { v ->
                    viewModel.updateEffects { it.copy(echoWet = v) }
                }
                EffectSlider("Echo Delay", fx.echoDelayMs, 50f..900f, "${fx.echoDelayMs.toInt()} ms") { v ->
                    viewModel.updateEffects { it.copy(echoDelayMs = v) }
                }
                EffectSlider("Echo Feedback", fx.echoFeedback, 0f..0.8f, "${(fx.echoFeedback * 100).toInt()}%") { v ->
                    viewModel.updateEffects { it.copy(echoFeedback = v) }
                }
            }
        }

        item {
            EffectSectionCard(
                title = "Dynamics: Compressor & Limiter",
                badge = "Real-Time Preview"
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Compressor", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = fx.compressorEnabled,
                        onCheckedChange = { c -> viewModel.updateEffects { it.copy(compressorEnabled = c) } }
                    )
                }
                if (fx.compressorEnabled) {
                    EffectSlider("Threshold", fx.compressorThresholdDb, -40f..0f, "${fx.compressorThresholdDb.toInt()} dB") { v ->
                        viewModel.updateEffects { it.copy(compressorThresholdDb = v) }
                    }
                    EffectSlider("Ratio", fx.compressorRatio, 1.5f..12f, String.format(Locale.US, "%.1f:1", fx.compressorRatio)) { v ->
                        viewModel.updateEffects { it.copy(compressorRatio = v) }
                    }
                    EffectSlider("Makeup Gain", fx.compressorMakeupDb, 0f..12f, String.format(Locale.US, "+%.1f dB", fx.compressorMakeupDb)) { v ->
                        viewModel.updateEffects { it.copy(compressorMakeupDb = v) }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Brickwall Limiter", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = fx.limiterEnabled,
                        onCheckedChange = { c -> viewModel.updateEffects { it.copy(limiterEnabled = c) } }
                    )
                }
                if (fx.limiterEnabled) {
                    EffectSlider("Ceiling", fx.limiterCeilingDb, -6f..0f, String.format(Locale.US, "%.1f dBFS", fx.limiterCeilingDb)) { v ->
                        viewModel.updateEffects { it.copy(limiterCeilingDb = v) }
                    }
                }
            }
        }

        // OFFLINE PROCESSING SECTION
        item {
            EffectSectionCard(
                title = "Normalize, Fades & Noise Reduction",
                badge = "Offline Processing"
            ) {
                EffectSlider(
                    label = "Normalize Peak Target",
                    value = fx.normalizeTargetDb,
                    range = -6f..0f,
                    valueLabel = String.format(Locale.US, "%.1f dBFS", fx.normalizeTargetDb),
                    onChange = { v -> viewModel.updateEffects { it.copy(normalizeTargetDb = v) } }
                )
                Button(
                    onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.NORMALIZE) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Apply Normalize to Selected Clip") }

                Spacer(Modifier.height(8.dp))
                EffectSlider(
                    label = "Fade In Duration",
                    value = fx.fadeInMs.toFloat(),
                    range = 100f..5000f,
                    valueLabel = "${fx.fadeInMs} ms",
                    onChange = { v -> viewModel.updateEffects { it.copy(fadeInMs = v.toLong()) } }
                )
                EffectSlider(
                    label = "Fade Out Duration",
                    value = fx.fadeOutMs.toFloat(),
                    range = 100f..5000f,
                    valueLabel = "${fx.fadeOutMs} ms",
                    onChange = { v -> viewModel.updateEffects { it.copy(fadeOutMs = v.toLong()) } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.FADE_IN) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Apply Fade In") }
                    OutlinedButton(
                        onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.FADE_OUT) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Apply Fade Out") }
                }

                Spacer(Modifier.height(8.dp))
                EffectSlider(
                    label = "Noise Floor Threshold",
                    value = fx.noiseFloorDb,
                    range = -60f..-20f,
                    valueLabel = "${fx.noiseFloorDb.toInt()} dBFS",
                    onChange = { v -> viewModel.updateEffects { it.copy(noiseFloorDb = v) } }
                )
                EffectSlider(
                    label = "Noise Reduction Strength",
                    value = fx.noiseReductionStrength,
                    range = 0.1f..0.9f,
                    valueLabel = "${(fx.noiseReductionStrength * 100).toInt()}%",
                    onChange = { v -> viewModel.updateEffects { it.copy(noiseReductionStrength = v) } }
                )
                Button(
                    onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.NOISE_REDUCTION) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Apply Adaptive Noise Reduction") }
            }
        }

        item {
            EffectSectionCard(
                title = "Pitch, Speed Bake & Channel Conversion",
                badge = "Offline Processing"
            ) {
                EffectSlider(
                    label = "Pitch Adjustment (Resampling)",
                    value = fx.pitchSemitones,
                    range = -12f..12f,
                    valueLabel = String.format(Locale.US, "%+.1f st", fx.pitchSemitones),
                    onChange = { v -> viewModel.updateEffects { it.copy(pitchSemitones = v) } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.PITCH_SHIFT) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Apply Pitch") }
                    OutlinedButton(
                        onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.PLAYBACK_SPEED) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Bake Speed") }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.STEREO_TO_MONO) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Stereo to Mono") }
                    OutlinedButton(
                        onClick = { viewModel.applyOfflineEffectToSelectedClip(OfflineEffectOperation.MONO_TO_STEREO) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Mono to Stereo") }
                }
            }
        }
    }
}

@Composable
private fun EffectSectionCard(
    title: String,
    badge: String,
    content: @Composable () -> Unit
) {
    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                AssistChip(onClick = {}, label = { Text(badge, style = MaterialTheme.typography.labelSmall) })
            }
            content()
        }
    }
}

@Composable
private fun EffectSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
