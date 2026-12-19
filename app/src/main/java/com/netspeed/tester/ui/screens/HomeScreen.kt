package com.netspeed.tester.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.netspeed.tester.model.NetworkStatus
import com.netspeed.tester.model.SpeedTestUiState
import com.netspeed.tester.model.SpeedUnit
import com.netspeed.tester.model.TestPhase
import com.netspeed.tester.ui.components.BentoSpeedCard
import com.netspeed.tester.ui.components.CompactLatencyTile
import com.netspeed.tester.ui.components.LiveThroughputSparkline
import com.netspeed.tester.ui.components.TelemetrySpeedometer
import com.netspeed.tester.ui.theme.CyanSecondary
import com.netspeed.tester.ui.theme.ElectricBlue
import com.netspeed.tester.ui.theme.ErrorCoral
import com.netspeed.tester.ui.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: SpeedTestUiState,
    speedUnit: SpeedUnit,
    networkStatus: NetworkStatus,
    onStartTest: () -> Unit,
    onCancelTest: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Custom Floating Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(listOf(ElectricBlue, CyanSecondary))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "NetSpeed",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "NetSpeed",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "REAL-TIME TELEMETRY",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenHistory) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "History",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Live Network Status Pill Banner
        NetworkStatusRibbon(networkStatus = networkStatus)

        // Hero Telemetry Dashboard Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Phase Stepper Pills
                PhaseStepperBar(currentPhase = uiState.phase)

                Spacer(modifier = Modifier.height(10.dp))

                // Precision Dial Gauge
                TelemetrySpeedometer(
                    bytesPerSecond = uiState.currentLiveBytesPerSec,
                    unit = speedUnit,
                    phase = uiState.phase
                )

                // Status & Live Sparkline
                Text(
                    text = uiState.phase.statusText,
                    style = MaterialTheme.typography.titleMedium,
                    color = when (uiState.phase) {
                        TestPhase.COMPLETED -> SuccessGreen
                        TestPhase.ERROR -> ErrorCoral
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                Spacer(modifier = Modifier.height(10.dp))

                LiveThroughputSparkline(
                    samplesBytesPerSec = uiState.liveSamplesBytesPerSec,
                    lineColor = if (uiState.phase == TestPhase.UPLOAD) CyanSecondary else ElectricBlue
                )

                AnimatedVisibility(visible = uiState.isRunning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Testing Progress...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${(uiState.progress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { uiState.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(6.dp)),
                            color = if (uiState.phase == TestPhase.UPLOAD) CyanSecondary else ElectricBlue,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }

                AnimatedVisibility(visible = uiState.errorMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ErrorCoral.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, ErrorCoral.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Error",
                                tint = ErrorCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorCoral
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (uiState.isRunning) {
                    OutlinedButton(
                        onClick = onCancelTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.5.dp, ErrorCoral)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, tint = ErrorCoral)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("CANCEL TEST", fontWeight = FontWeight.Bold, color = ErrorCoral)
                    }
                } else {
                    Button(
                        onClick = onStartTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("START TEST", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // Bento 2-Column Download / Upload Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BentoSpeedCard(
                title = "DOWNLOAD",
                value = SpeedUnit.formatSpeed(uiState.downloadBytesPerSec, speedUnit),
                unitLabel = speedUnit.label,
                icon = Icons.Rounded.ArrowDownward,
                accentColor = ElectricBlue,
                modifier = Modifier.weight(1f)
            )
            BentoSpeedCard(
                title = "UPLOAD",
                value = SpeedUnit.formatSpeed(uiState.uploadBytesPerSec, speedUnit),
                unitLabel = speedUnit.label,
                icon = Icons.Rounded.ArrowUpward,
                accentColor = CyanSecondary,
                modifier = Modifier.weight(1f)
            )
        }

        // Horizontal Latency, Jitter & Duration Strip
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactLatencyTile(
                    label = "HTTP PING",
                    value = if (uiState.pingMs > 0.0) String.format(Locale.US, "%.0f ms", uiState.pingMs) else "--",
                    subLabel = "Avg Latency",
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
                CompactLatencyTile(
                    label = "JITTER",
                    value = if (uiState.jitterMs > 0.0) String.format(Locale.US, "%.1f ms", uiState.jitterMs) else "--",
                    subLabel = "HTTP Variance",
                    accentColor = CyanSecondary,
                    modifier = Modifier.weight(1f)
                )
                CompactLatencyTile(
                    label = "DURATION",
                    value = if (uiState.testDurationMs > 0L) {
                        String.format(Locale.US, "%.1fs", uiState.testDurationMs / 1000.0)
                    } else "--",
                    subLabel = "Total Time",
                    accentColor = ElectricBlue,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Telemetry Diagnostics Grid
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "SESSION DIAGNOSTICS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                DiagnosticLine("Server", uiState.serverName)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                DiagnosticLine("Network Type", uiState.lastTestNetworkType ?: networkStatus.connectionType)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                DiagnosticLine("Connection Status", networkStatus.statusLabel)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                DiagnosticLine(
                    "Last Tested",
                    uiState.lastTestTimestamp?.let { formatTimestamp(it) } ?: "Not run yet"
                )
            }
        }

        // Extra bottom clearance for floating bottom navigation bar
        Spacer(modifier = Modifier.height(84.dp))
    }
}

@Composable
private fun NetworkStatusRibbon(networkStatus: NetworkStatus) {
    val icon = when {
        !networkStatus.isConnected -> Icons.Rounded.WifiOff
        networkStatus.connectionType == "Wi-Fi" -> Icons.Rounded.Wifi
        else -> Icons.Rounded.SignalCellularAlt
    }
    val dotColor = if (networkStatus.hasInternet) SuccessGreen else ErrorCoral

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Network",
                    tint = ElectricBlue,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = networkStatus.connectionType,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (networkStatus.isConnected) {
                            if (networkStatus.isMetered) "Metered Link" else "Unmetered Link"
                        } else {
                            "No active connection"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(dotColor.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = if (networkStatus.hasInternet) "INTERNET OK" else networkStatus.statusLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = dotColor
                )
            }
        }
    }
}

@Composable
private fun PhaseStepperBar(currentPhase: TestPhase) {
    val steps = listOf(
        Triple("PING", TestPhase.PING, SuccessGreen),
        Triple("DOWNLOAD", TestPhase.DOWNLOAD, ElectricBlue),
        Triple("UPLOAD", TestPhase.UPLOAD, CyanSecondary)
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        steps.forEach { (label, phase, color) ->
            val isActive = currentPhase == phase
            val isDone = when (currentPhase) {
                TestPhase.COMPLETED -> true
                TestPhase.UPLOAD -> phase == TestPhase.PING || phase == TestPhase.DOWNLOAD
                TestPhase.DOWNLOAD -> phase == TestPhase.PING
                else -> false
            }
            val bgColor = when {
                isActive -> color.copy(alpha = 0.22f)
                isDone -> color.copy(alpha = 0.10f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
            val textColor = when {
                isActive || isDone -> color
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bgColor)
                    .border(
                        width = if (isActive) 1.dp else 0.dp,
                        color = if (isActive) color else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = textColor
                )
            }
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatTimestamp(millis: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)
    return formatter.format(Date(millis))
}
