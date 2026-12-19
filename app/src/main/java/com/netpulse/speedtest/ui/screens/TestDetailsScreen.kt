package com.netpulse.speedtest.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.R
import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.data.TestStatus
import com.netpulse.speedtest.domain.Formatters
import com.netpulse.speedtest.ui.components.CustomActionButton
import com.netpulse.speedtest.ui.components.CustomButtonVariant
import com.netpulse.speedtest.ui.components.CustomCanvasProgressBar
import com.netpulse.speedtest.ui.components.CustomPanel
import com.netpulse.speedtest.ui.components.NetPulseText
import com.netpulse.speedtest.ui.components.NetPulseVectorIcon
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun TestDetailsScreen(
    result: SpeedTestResult?,
    onRunNewTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors

    if (result == null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            CustomPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 28.dp
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.accentPurple.copy(alpha = 0.16f))
                            .border(1.dp, colors.accentPurple.copy(alpha = 0.45f), CircleShape)
                    ) {
                        NetPulseVectorIcon(
                            resId = R.drawable.ic_nav_details,
                            contentDescription = "No Test Selected",
                            tint = colors.accentPurple,
                            size = 30.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    NetPulseText(
                        text = "No Test Data Available",
                        style = NetPulseTheme.typography.title,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NetPulseText(
                        text = "Run a speed test first or select an entry from Test History to inspect detailed metrics.",
                        style = NetPulseTheme.typography.body,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    CustomActionButton(
                        text = "Go to Speed Test",
                        onClick = onRunNewTest,
                        variant = CustomButtonVariant.PRIMARY
                    )
                }
            }
        }
        return
    }

    val statusColor = when (result.status) {
        TestStatus.COMPLETED -> colors.success
        TestStatus.PARTIAL -> colors.warning
        TestStatus.FAILED -> colors.error
    }

    val qualityScore = ((result.downloadMbps ?: 0.0) / 150.0).toFloat().coerceIn(0.05f, 1f)

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Summary Hero Panel
        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NetPulseText(
                        text = "CONNECTION QUALITY",
                        style = NetPulseTheme.typography.label,
                        color = colors.textMuted
                    )
                    val badgeShape = RoundedCornerShape(NetPulseTheme.radii.pill)
                    Box(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(statusColor.copy(alpha = 0.16f))
                            .border(1.dp, statusColor.copy(alpha = 0.45f), badgeShape)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        NetPulseText(
                            text = result.status.label.uppercase(),
                            style = NetPulseTheme.typography.label,
                            color = statusColor
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                NetPulseText(
                    text = Formatters.speedQualityLabel(result.downloadMbps),
                    style = NetPulseTheme.typography.headline,
                    color = colors.textPrimary
                )

                Spacer(modifier = Modifier.height(12.dp))

                CustomCanvasProgressBar(progress = qualityScore, height = 8.dp)

                Spacer(modifier = Modifier.height(8.dp))

                NetPulseText(
                    text = "Measured on ${Formatters.formatDateTime(result.timestampMillis)}",
                    style = NetPulseTheme.typography.caption,
                    color = colors.textSecondary
                )
            }
        }

        // Primary 4 Metrics Grid
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DetailMetricTile(
                title = "DOWNLOAD",
                value = Formatters.formatSpeed(result.downloadMbps),
                unit = "Mbps",
                color = colors.accentCyan,
                modifier = Modifier.weight(1f)
            )
            DetailMetricTile(
                title = "UPLOAD",
                value = Formatters.formatSpeed(result.uploadMbps),
                unit = "Mbps",
                color = colors.accentPurple,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DetailMetricTile(
                title = "PING",
                value = Formatters.formatLatency(result.pingMs),
                unit = "ms",
                color = colors.accentBlue,
                modifier = Modifier.weight(1f)
            )
            DetailMetricTile(
                title = "JITTER",
                value = if (result.jitterMs != null) Formatters.formatLatency(result.jitterMs) else "N/A",
                unit = if (result.jitterMs != null) "ms" else "",
                color = colors.success,
                modifier = Modifier.weight(1f)
            )
        }

        // Technical Metadata Panel
        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                NetPulseText(
                    text = "SESSION METADATA",
                    style = NetPulseTheme.typography.label,
                    color = colors.accentCyan
                )
                DetailMetadataRow("Date & Time", Formatters.formatDateTime(result.timestampMillis))
                DetailMetadataRow("Network Type", result.networkType)
                DetailMetadataRow("Test Status", result.status.label)
                DetailMetadataRow("Test Endpoint", result.serverName)
                DetailMetadataRow("Data Downloaded", Formatters.formatBytes(result.bytesDownloaded))
                DetailMetadataRow("Data Uploaded", Formatters.formatBytes(result.bytesUploaded))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun DetailMetricTile(
    title: String,
    value: String,
    unit: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors
    CustomPanel(modifier = modifier, contentPadding = 16.dp) {
        Column(modifier = Modifier.fillMaxWidth()) {
            NetPulseText(
                text = title,
                style = NetPulseTheme.typography.label,
                color = colors.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NetPulseText(
                    text = value,
                    style = NetPulseTheme.typography.metricValue,
                    color = colors.textPrimary
                )
                if (unit.isNotEmpty()) {
                    NetPulseText(
                        text = unit,
                        style = NetPulseTheme.typography.caption,
                        color = color,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailMetadataRow(label: String, value: String) {
    val colors = NetPulseTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        NetPulseText(
            text = label,
            style = NetPulseTheme.typography.body,
            color = colors.textSecondary
        )
        NetPulseText(
            text = value,
            style = NetPulseTheme.typography.bodyMedium,
            color = colors.textPrimary
        )
    }
}
