package com.netspeed.tester.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netspeed.tester.data.QualityAnalyzer
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.network.NetworkState
import com.netspeed.tester.network.Servers
import com.netspeed.tester.ui.shareResultCard
import com.netspeed.tester.network.TestMode
import com.netspeed.tester.network.TestPhase
import com.netspeed.tester.ui.components.AppCard
import com.netspeed.tester.ui.components.GradientCard
import com.netspeed.tester.ui.components.HeaderIconButton
import com.netspeed.tester.ui.components.IconBubble
import com.netspeed.tester.ui.components.InfoRow
import com.netspeed.tester.ui.components.LiveDot
import com.netspeed.tester.ui.components.PhaseStepper
import com.netspeed.tester.ui.components.Pill
import com.netspeed.tester.ui.components.QualityCard
import com.netspeed.tester.ui.components.ServerDropdown
import com.netspeed.tester.ui.components.SegmentedControl
import com.netspeed.tester.ui.components.SpeedGraph
import com.netspeed.tester.ui.components.Speedometer
import com.netspeed.tester.ui.components.StatTile
import com.netspeed.tester.ui.components.fmtMB
import com.netspeed.tester.ui.components.fmtMs
import com.netspeed.tester.ui.components.fmtMs1
import com.netspeed.tester.ui.components.fmtSec
import com.netspeed.tester.ui.theme.NetColors
import com.netspeed.tester.ui.viewmodel.HomeUiState
import com.netspeed.tester.ui.viewmodel.HomeViewModel
import com.netspeed.tester.ui.viewmodel.TestStatus
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun statusText(s: HomeUiState): String = when (s.status) {
    TestStatus.IDLE -> "Ready to test"
    TestStatus.COMPLETED -> "TEST COMPLETED"
    TestStatus.CANCELLED -> "Test cancelled"
    TestStatus.FAILED -> "Test failed"
    TestStatus.RUNNING -> when (s.phase) {
        TestPhase.PING, TestPhase.IDLE -> s.note ?: "Measuring Ping..."
        TestPhase.DOWNLOAD -> "Testing Download Speed..."
        TestPhase.UPLOAD -> "Testing Upload Speed..."
        TestPhase.DONE -> "Finishing..."
    }
}

private fun shareText(s: HomeUiState, unit: SpeedUnit): String = buildString {
    append("NetSpeed result (${s.networkType ?: "—"})\n")
    s.downloadBps?.let { append("Download (avg): ${unit.format(it)} ${unit.label}\n") }
    s.uploadBps?.let { append("Upload (avg): ${unit.format(it)} ${unit.label}\n") }
    s.pingMs?.let { append("Ping (HTTP avg): ${fmtMs(it)} ms\n") }
    s.jitterMs?.let { append("Jitter: ${fmtMs1(it)} ms\n") }
    s.server?.let { append("Server: $it") }
}

@Composable
fun HomeScreen(vm: HomeViewModel, onOpenHistory: () -> Unit, onOpenSettings: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val net by vm.network.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val unit = settings.unit
    val cs = MaterialTheme.colorScheme
    val running = state.status == TestStatus.RUNNING
    val completed = state.status == TestStatus.COMPLETED
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scroll = rememberScrollState()
    var confirmMobile by remember { mutableStateOf(false) }

    val keepOn = running && settings.keepScreenOn
    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(state.status) {
        if (state.status == TestStatus.COMPLETED && settings.haptic) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    val onStart = {
        if (net.type == "Mobile Data" && settings.warnMobile) confirmMobile = true else vm.startTest()
    }

    val steps = when (mode) {
        TestMode.FULL -> listOf(TestPhase.PING, TestPhase.DOWNLOAD, TestPhase.UPLOAD)
        TestMode.DOWNLOAD -> listOf(TestPhase.PING, TestPhase.DOWNLOAD)
        TestMode.UPLOAD -> listOf(TestPhase.PING, TestPhase.UPLOAD)
        TestMode.PING -> listOf(TestPhase.PING)
    }

    // gauge inputs
    val pingOnlyDone = completed && state.downloadBps == null && state.uploadBps == null
    val currentBps = when (state.status) {
        TestStatus.RUNNING -> state.liveBps
        TestStatus.COMPLETED -> state.downloadBps ?: state.uploadBps ?: 0.0
        else -> 0.0
    }
    val avgBps: Double? = when (state.status) {
        TestStatus.RUNNING -> state.avgBps.takeIf { it > 0.0 }
        TestStatus.COMPLETED -> state.downloadBps ?: state.uploadBps
        else -> null
    }
    val peakBps: Double? = when (state.status) {
        TestStatus.RUNNING -> state.livePeakBps.takeIf { it > 0.0 }
        TestStatus.COMPLETED -> state.downloadPeakBps ?: state.uploadPeakBps
        else -> null
    }
    val gaugeLabel = when (state.status) {
        TestStatus.RUNNING -> when (state.phase) {
            TestPhase.DOWNLOAD -> "DOWNLOAD"
            TestPhase.UPLOAD -> "UPLOAD"
            else -> "PING"
        }
        TestStatus.COMPLETED -> when {
            pingOnlyDone -> "AVG PING"
            state.downloadBps != null -> "AVG DOWNLOAD"
            else -> "AVG UPLOAD"
        }
        else -> "READY"
    }
    val showPing = pingOnlyDone || (running && (state.phase == TestPhase.PING || state.phase == TestPhase.IDLE))
    val valueText = if (showPing) fmtMs(state.pingMs) else unit.format(currentBps)
    val unitText = if (showPing) "ms" else unit.label

    Column(Modifier.fillMaxSize()) {
        // Top app bar (fixed)
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(cs.primary, cs.secondary))),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(22.dp)) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("NetSpeed", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Internet speed test", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
            HeaderIconButton(Icons.Rounded.History, "Test history", onOpenHistory)
            Spacer(Modifier.width(8.dp))
            HeaderIconButton(Icons.Rounded.Settings, "Settings", onOpenSettings)
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            // First "screen": everything up to the Start button fits in the visible height.
            val firstScreen = maxOf(maxHeight, 460.dp)
            val firstScreenPx = with(density) { firstScreen.roundToPx() }

            LaunchedEffect(state.status) {
                if (state.status == TestStatus.COMPLETED) {
                    delay(600)
                    scroll.animateScrollTo(firstScreenPx) // reveal the results automatically
                } else if (state.status == TestStatus.RUNNING) {
                    scroll.animateScrollTo(0)
                }
            }

            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp)) {
                // ---------- First screen ----------
                Column(
                    Modifier.fillMaxWidth().height(firstScreen),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactNetworkStrip(net)

                    SegmentedControl(
                        options = TestMode.entries.map { it.label },
                        selected = mode.ordinal,
                        onSelect = { vm.setMode(TestMode.entries[it]) },
                        enabled = !running
                    )

                    ServerDropdown(
                        selectedId = settings.serverId, onSelect = { vm.setServer(it) },
                        modifier = Modifier.fillMaxWidth(), enabled = !running
                    )

                    // Gauge takes all remaining height and shrinks to fit
                    BoxWithConstraints(
                        Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val side = minOf(maxWidth, maxHeight, 360.dp)
                        Speedometer(
                            currentBps = currentBps, avgBps = avgBps, peakBps = peakBps,
                            progress = if (running) state.progress else null,
                            valueText = valueText, unitText = unitText, label = gaugeLabel,
                            running = running, unit = unit,
                            modifier = Modifier.size(side)
                        )
                    }

                    GaugeLegend(currentBps, avgBps, peakBps, unit)

                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            statusText(state),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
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
                                style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { state.progress },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                trackColor = cs.surfaceVariant
                            )
                        } else if (state.status == TestStatus.FAILED && state.error != null) {
                            Text(
                                state.error ?: "", maxLines = 3, textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.labelMedium, color = cs.error
                            )
                        } else {
                            Text(
                                "${settings.durationSec}s per phase · ${settings.connections} connections · " +
                                    (if (settings.serverId == Servers.AUTO) "Auto server" else Servers.byId(settings.serverId).name),
                                style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant
                            )
                        }
                    }

                    PhaseStepper(steps, state.phase, running, completed)

                    if (running) {
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                                .background(cs.surface.copy(alpha = 0.85f))
                                .clickable(onClick = vm::cancelTest),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Close, null, tint = cs.error)
                            Spacer(Modifier.width(8.dp))
                            Text("CANCEL TEST", fontWeight = FontWeight.ExtraBold, color = cs.error)
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                                .background(Brush.horizontalGradient(listOf(cs.primary, cs.secondary)))
                                .clickable(onClick = onStart),
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
                            Spacer(Modifier.width(8.dp))
                            Text("START TEST", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 16.sp)
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }

                // ---------- Results (below the fold) ----------
                Column(
                    Modifier.fillMaxWidth().padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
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

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatTile("AVG PING", fmtMs(state.pingMs), "ms (HTTP)", Icons.Rounded.Bolt, NetColors.Success, Modifier.weight(1f))
                        StatTile("JITTER", fmtMs1(state.jitterMs), "ms", Icons.Rounded.SignalCellularAlt, cs.secondary, Modifier.weight(1f))
                        StatTile("DURATION", fmtSec(state.durationMs), "seconds", Icons.Rounded.Timer, NetColors.BrightBlue, Modifier.weight(1f))
                    }

                    if (completed) {
                        val quality = remember(state.downloadBps, state.uploadBps, state.pingMs, state.jitterMs) {
                            QualityAnalyzer.analyze(state.downloadBps, state.uploadBps, state.pingMs, state.jitterMs)
                        }
                        if (quality != null) QualityCard(quality)

                        Row(
                            Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(26.dp))
                                .background(cs.surface.copy(alpha = 0.85f))
                                .clickable { shareResultCard(context, state, unit, quality) },
                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Share, null, tint = cs.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("SHARE RESULT", fontWeight = FontWeight.Bold, color = cs.primary)
                        }
                    }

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
                        InfoRow("Metered connection", if (net.connected) (if (net.metered) "Yes" else "No") else "—")
                        val linkDown = net.downBps
                        val linkUp = net.upBps
                        if (linkDown != null && linkUp != null) {
                            InfoRow(
                                "Link estimate (Android)",
                                "↓ ${unit.format(linkDown)} / ↑ ${unit.format(linkUp)} ${unit.label}"
                            )
                        }
                        InfoRow(
                            "Data used",
                            if (completed) "↓ ${fmtMB(state.downloadBytes)}  ↑ ${fmtMB(state.uploadBytes)}" else "—"
                        )
                        InfoRow("Latency method", "HTTP request (not ICMP)")
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (confirmMobile) {
        AlertDialog(
            onDismissRequest = { confirmMobile = false },
            title = { Text("Use mobile data?") },
            text = {
                Text(
                    "You are on mobile data. A speed test can use a lot of data, especially on fast 5G " +
                        "connections with long test durations."
                )
            },
            confirmButton = { TextButton(onClick = { confirmMobile = false; vm.startTest() }) { Text("Start") } },
            dismissButton = { TextButton(onClick = { confirmMobile = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CompactNetworkStrip(net: NetworkState) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val icon = when (net.type) {
        "Wi-Fi" -> Icons.Rounded.Wifi
        "Mobile Data" -> Icons.Rounded.SignalCellularAlt
        "No connection" -> Icons.Rounded.WifiOff
        else -> Icons.Rounded.Lan
    }
    val tint = if (net.connected) cs.primary else cs.error
    Row(
        Modifier.fillMaxWidth().clip(shape).background(cs.surface.copy(alpha = 0.78f))
            .border(1.dp, cs.outline.copy(alpha = 0.35f), shape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon, tint, 34)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(net.type, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
            Text(
                if (net.connected) "Connected" else "Not connected",
                color = if (net.connected) NetColors.Success else cs.error,
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold
            )
        }
        Pill(
            if (net.internet) "Internet OK" else if (net.connected) "Unverified" else "Offline",
            if (net.internet) NetColors.Success else cs.error
        )
    }
}

@Composable
private fun GaugeLegend(current: Double, avg: Double?, peak: Double?, unit: SpeedUnit) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        LegendItem("CURRENT", unit.format(current), cs.primary)
        LegendItem("AVG", avg?.let { unit.format(it) } ?: "—", cs.onSurface)
        LegendItem("PEAK", peak?.let { unit.format(it) } ?: "—", NetColors.Amber)
    }
}

@Composable
private fun LegendItem(title: String, value: String, dot: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(6.dp))
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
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
        Text(avg?.let { unit.format(it) } ?: "—", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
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
