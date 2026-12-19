package com.netspeed.tester.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.network.NetworkState
import com.netspeed.tester.network.TestPhase
import com.netspeed.tester.ui.components.AppCard
import com.netspeed.tester.ui.components.GradientCard
import com.netspeed.tester.ui.components.HeaderIconButton
import com.netspeed.tester.ui.components.IconBubble
import com.netspeed.tester.ui.components.InfoRow
import com.netspeed.tester.ui.components.LiveDot
import com.netspeed.tester.ui.components.PhaseStepper
import com.netspeed.tester.ui.components.Pill
import com.netspeed.tester.ui.components.SpeedGraph
import com.netspeed.tester.ui.components.Speedometer
import com.netspeed.tester.ui.components.StatTile
import com.netspeed.tester.ui.components.fmtMs
import com.netspeed.tester.ui.components.fmtMs1
import com.netspeed.tester.ui.components.fmtSec
import com.netspeed.tester.ui.theme.NetColors
import com.netspeed.tester.ui.viewmodel.HomeUiState
import com.netspeed.tester.ui.viewmodel.HomeViewModel
import com.netspeed.tester.ui.viewmodel.TestStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun statusText(s: HomeUiState): String = when (s.status) {
    TestStatus.IDLE -> "Ready to test"
    TestStatus.COMPLETED -> "TEST COMPLETED"
    TestStatus.CANCELLED -> "Test cancelled"
    TestStatus.FAILED -> "Test failed"
    TestStatus.RUNNING -> when (s.phase) {
        TestPhase.PING, TestPhase.IDLE -> "Measuring Ping..."
        TestPhase.DOWNLOAD -> "Testing Download Speed..."
        TestPhase.UPLOAD -> "Testing Upload Speed..."
        TestPhase.DONE -> "Finishing..."
    }
}

@Composable
fun HomeScreen(vm: HomeViewModel, onOpenHistory: () -> Unit, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val unit by vm.unit.collectAsStateWithLifecycle()
    val net by vm.network.collectAsStateWithLifecycle()
    val cs = MaterialTheme.colorScheme
    val running = state.status == TestStatus.RUNNING
    val completed = state.status == TestStatus.COMPLETED

    val gaugeValue = when (state.status) {
        TestStatus.RUNNING -> state.liveBps
        TestStatus.COMPLETED -> state.downloadBps ?: 0.0
        else -> 0.0
    }
    val gaugeLabel = when (state.status) {
        TestStatus.RUNNING -> when (state.phase) {
            TestPhase.DOWNLOAD -> "DOWNLOAD"
            TestPhase.UPLOAD -> "UPLOAD"
            else -> "PING"
        }
        TestStatus.COMPLETED -> "AVG DOWNLOAD"
        else -> "READY"
    }

    Column(Modifier.fillMaxSize()) {
        // Top app bar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(13.dp))
                    .background(Brush.linearGradient(listOf(cs.primary, cs.secondary))),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(24.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("NetSpeed", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Internet speed test", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            HeaderIconButton(Icons.Rounded.History, "Test history", onOpenHistory)
            Spacer(Modifier.width(8.dp))
            HeaderIconButton(Icons.Rounded.Settings, "Settings", onOpenSettings)
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NetworkStrip(net, unit)

            // Speedometer
            Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) {
                Speedometer(
                    gaugeValue, unit, gaugeLabel, running,
                    Modifier.fillMaxHeight().aspectRatio(1f)
                )
            }

            // Status + progress
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    statusText(state),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = when (state.status) {
                        TestStatus.COMPLETED -> NetColors.Success
                        TestStatus.FAILED -> cs.error
                        else -> cs.onSurface
                    }
                )
                if (running) {
                    Text(
                        "Testing Progress... ${(state.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { state.progress },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        trackColor = cs.surfaceVariant
                    )
                }
            }

            PhaseStepper(state.phase, running, completed)

            // Start / cancel
            if (running) {
                Row(
                    Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp))
                        .background(cs.surface.copy(alpha = 0.8f))
                        .clickable(onClick = vm::cancelTest),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Close, null, tint = cs.error)
                    Spacer(Modifier.width(8.dp))
                    Text("CANCEL TEST", fontWeight = FontWeight.ExtraBold, color = cs.error)
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(29.dp))
                        .background(Brush.horizontalGradient(listOf(cs.primary, cs.secondary)))
                        .clickable(onClick = vm::startTest),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text("START TEST", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 16.sp)
                }
            }

            if (state.status == TestStatus.FAILED && state.error != null) {
                AppCard {
                    Text("Error", color = cs.error, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(state.error ?: "", style = MaterialTheme.typography.bodyMedium)
                }
            }

            // Live graph card
            if (running && (state.phase == TestPhase.DOWNLOAD || state.phase == TestPhase.UPLOAD)) {
                val isUp = state.phase == TestPhase.UPLOAD
                val color = if (isUp) NetColors.Violet else cs.primary
                AppCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        LiveDot(NetColors.Success)
                        Spacer(Modifier.width(8.dp))
                        Text("LIVE", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        Pill(if (isUp) "UPLOAD" else "DOWNLOAD", color)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("CURRENT", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text(
                                "${unit.format(state.liveBps)} ${unit.label}",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text("AVERAGE", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            Text(
                                "${unit.format(state.avgBps)} ${unit.label}",
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SpeedGraph(
                        if (isUp) state.uploadSamples else state.downloadSamples, color,
                        Modifier.fillMaxWidth().height(90.dp)
                    )
                }
            }

            // Download / upload average cards
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SpeedResultCard(
                    "DOWNLOAD", Icons.Rounded.Download, cs.primary, cs.secondary,
                    state.downloadBps, state.downloadPeakBps, state.downloadSamples, unit, Modifier.weight(1f)
                )
                SpeedResultCard(
                    "UPLOAD", Icons.Rounded.Upload, NetColors.Violet, NetColors.ElectricBlue,
                    state.uploadBps, state.uploadPeakBps, state.uploadSamples, unit, Modifier.weight(1f)
                )
            }

            // Ping / jitter / duration
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("AVG PING", fmtMs(state.pingMs), "ms (HTTP)", Icons.Rounded.Bolt, NetColors.Success, Modifier.weight(1f))
                StatTile("JITTER", fmtMs1(state.jitterMs), "ms", Icons.Rounded.SignalCellularAlt, cs.secondary, Modifier.weight(1f))
                StatTile("DURATION", fmtSec(state.durationMs), "seconds", Icons.Rounded.Timer, NetColors.BrightBlue, Modifier.weight(1f))
            }

            // Details
            AppCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Rounded.Dns, cs.primary, 34)
                    Spacer(Modifier.width(10.dp))
                    Text("Test details", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(6.dp))
                InfoRow("Server", state.server ?: "—")
                InfoRow("Network type", state.networkType ?: net.type)
                InfoRow(
                    "Test timestamp",
                    state.timestamp?.let { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(it)) } ?: "—"
                )
                InfoRow("Connection status", if (net.connected) "Connected" else "Disconnected")
                InfoRow("Latency method", "HTTP request (not ICMP)")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SpeedResultCard(
    title: String, icon: ImageVector, from: Color, to: Color,
    avg: Double?, peak: Double?, samples: List<Float>, unit: SpeedUnit, modifier: Modifier
) {
    val cs = MaterialTheme.colorScheme
    GradientCard(from, to, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, from, 34)
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Pill("AVG", from)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            avg?.let { unit.format(it) } ?: "—",
            fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1
        )
        Text(unit.label, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        SpeedGraph(samples, from, Modifier.fillMaxWidth().height(42.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            "Peak ${peak?.let { unit.format(it) } ?: "—"} ${unit.label}",
            style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant
        )
    }
}

@Composable
private fun NetworkStrip(net: NetworkState, unit: SpeedUnit) {
    val cs = MaterialTheme.colorScheme
    val icon = when (net.type) {
        "Wi-Fi" -> Icons.Rounded.Wifi
        "Mobile Data" -> Icons.Rounded.SignalCellularAlt
        "No connection" -> Icons.Rounded.WifiOff
        else -> Icons.Rounded.Lan
    }
    val tint = if (net.connected) cs.primary else cs.error
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, tint, 44)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(net.type, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (net.connected) "Connected" else "Not connected",
                    color = if (net.connected) NetColors.Success else cs.error,
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold
                )
            }
            Pill(
                if (net.internet) "Internet OK" else if (net.connected) "Unverified" else "Offline",
                if (net.internet) NetColors.Success else cs.error
            )
        }
        if (net.connected) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(if (net.metered) "Metered" else "Unmetered", cs.secondary)
                if (net.downBps != null && net.upBps != null) {
                    Text(
                        "Link est. ↓ ${unit.format(net.downBps)} / ↑ ${unit.format(net.upBps)} ${unit.label}",
                        style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant
                    )
                }
            }
        }
    }
}
