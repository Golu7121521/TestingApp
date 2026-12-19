@file:OptIn(ExperimentalMaterial3Api::class)

package com.netspeed.tester.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.network.NetworkState
import com.netspeed.tester.network.TestPhase
import com.netspeed.tester.ui.components.AppCard
import com.netspeed.tester.ui.components.InfoRow
import com.netspeed.tester.ui.components.ResultCard
import com.netspeed.tester.ui.components.Speedometer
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
    val running = state.status == TestStatus.RUNNING

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(20.dp)) }
                    Spacer(Modifier.size(10.dp))
                    Text("NetSpeed", fontWeight = FontWeight.Bold)
                }
            },
            actions = {
                IconButton(onClick = onOpenHistory) { Icon(Icons.Rounded.History, "Test history") }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Rounded.Settings, "Settings") }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            NetworkCard(net, unit)

            val gaugeValue = when (state.status) {
                TestStatus.RUNNING -> state.liveBps
                TestStatus.COMPLETED -> state.downloadBps ?: 0.0
                else -> 0.0
            }
            val caption = if (running) "${statusText(state)}\nTesting Progress... ${(state.progress * 100).toInt()}%"
            else statusText(state)
            Speedometer(gaugeValue, unit, caption, Modifier.fillMaxWidth().padding(horizontal = 24.dp))

            if (running) {
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
                OutlinedButton(
                    onClick = vm::cancelTest,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(28.dp)
                ) { Text("CANCEL TEST", fontWeight = FontWeight.Bold) }
            } else {
                Button(
                    onClick = vm::startTest,
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(28.dp)
                ) { Text("START TEST", fontWeight = FontWeight.Bold) }
            }

            if (state.status == TestStatus.FAILED && state.error != null) {
                AppCard {
                    Text("Error", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(state.error!!, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ResultCard(
                    "DOWNLOAD", state.downloadBps?.let { unit.format(it) } ?: "—", unit.label,
                    Icons.Rounded.Download, MaterialTheme.colorScheme.primary, Modifier.weight(1f)
                )
                ResultCard(
                    "UPLOAD", state.uploadBps?.let { unit.format(it) } ?: "—", unit.label,
                    Icons.Rounded.Upload, MaterialTheme.colorScheme.secondary, Modifier.weight(1f)
                )
                ResultCard(
                    "PING", state.pingMs?.let { String.format(Locale.US, "%.0f", it) } ?: "—", "ms (HTTP)",
                    Icons.Rounded.Bolt, NetColors.Success, Modifier.weight(1f)
                )
            }

            AppCard {
                InfoRow("Jitter (HTTP latency variation)", state.jitterMs?.let { String.format(Locale.US, "%.1f ms", it) } ?: "—")
                InfoRow("Test duration", state.durationMs?.let { String.format(Locale.US, "%.1f s", it / 1000.0) } ?: "—")
                InfoRow("Server", state.server ?: "—")
            }

            AppCard {
                InfoRow("Network type", state.networkType ?: net.type)
                InfoRow(
                    "Test timestamp",
                    state.timestamp?.let { SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(it)) } ?: "—"
                )
                InfoRow("Connection status", if (net.connected) "Connected" else "Disconnected")
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun NetworkCard(net: NetworkState, unit: SpeedUnit) {
    val icon = when (net.type) {
        "Wi-Fi" -> Icons.Rounded.Wifi
        "Mobile Data" -> Icons.Rounded.SignalCellularAlt
        "No connection" -> Icons.Rounded.WifiOff
        else -> Icons.Rounded.Lan
    }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                icon, null, modifier = Modifier.size(28.dp),
                tint = if (net.connected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.size(12.dp))
            Column {
                Text(net.type, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (net.connected) "Connected" else "Not connected",
                    color = if (net.connected) NetColors.Success else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        InfoRow("Internet", if (net.internet) "Available" else if (net.connected) "Unverified" else "Unavailable")
        if (net.connected) {
            InfoRow("Metered", if (net.metered) "Yes" else "No")
            if (net.downBps != null && net.upBps != null) {
                InfoRow(
                    "Link estimate (Android)",
                    "↓ ${unit.format(net.downBps)} / ↑ ${unit.format(net.upBps)} ${unit.label}"
                )
            }
        }
    }
}
