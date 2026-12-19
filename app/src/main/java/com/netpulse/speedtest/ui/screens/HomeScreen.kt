package com.netpulse.speedtest.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.R
import com.netpulse.speedtest.data.SpeedTestPhase
import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.domain.Formatters
import com.netpulse.speedtest.network.NetworkSnapshot
import com.netpulse.speedtest.ui.components.CustomActionButton
import com.netpulse.speedtest.ui.components.CustomButtonVariant
import com.netpulse.speedtest.ui.components.CustomCanvasProgressBar
import com.netpulse.speedtest.ui.components.CustomPanel
import com.netpulse.speedtest.ui.components.NetPulseText
import com.netpulse.speedtest.ui.components.NetPulseVectorIcon
import com.netpulse.speedtest.ui.components.SpeedometerGauge
import com.netpulse.speedtest.ui.components.StartTestButton
import com.netpulse.speedtest.ui.theme.NetPulseTheme
import com.netpulse.speedtest.viewmodel.SpeedTestUiState

@Composable
fun HomeScreen(
    uiState: SpeedTestUiState,
    networkSnapshot: NetworkSnapshot,
    onStartTest: () -> Unit,
    onViewDetails: (SpeedTestResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion
    val scrollState = rememberScrollState()

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        // Network Status Pill
        val statusColor = if (networkSnapshot.isConnected) colors.success else colors.error
        val pillShape = RoundedCornerShape(NetPulseTheme.radii.pill)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(pillShape)
                .background(colors.surface)
                .border(1.dp, colors.border, pillShape)
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Spacer(modifier = Modifier.width(8.dp))
            NetPulseText(
                text = networkSnapshot.connectionType,
                style = NetPulseTheme.typography.caption,
                color = colors.textPrimary
            )
            NetPulseText(
                text = "  •  Cloudflare Edge",
                style = NetPulseTheme.typography.caption,
                color = colors.textMuted
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Main Custom Canvas Speedometer
        SpeedometerGauge(
            speedMbps = uiState.liveSpeedMbps,
            phase = uiState.phase,
            isTesting = uiState.isTesting
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Phase Progress Bar during active test
        AnimatedVisibility(
            visible = uiState.isTesting,
            enter = fadeIn(tween(motion.duration(220)))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                CustomCanvasProgressBar(
                    progress = uiState.overallProgress,
                    height = 7.dp
                )
                Spacer(modifier = Modifier.height(6.dp))
                NetPulseText(
                    text = "${(uiState.overallProgress * 100).toInt()}%  •  ${uiState.phase.displayLabel}",
                    style = NetPulseTheme.typography.caption,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Custom START TEST / TESTING... button
        StartTestButton(
            isTesting = uiState.isTesting,
            onClick = onStartTest
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Live / Latest Results Dashboard
        val displayDownload = uiState.liveDownloadMbps ?: uiState.latestCompletedResult?.downloadMbps
        val displayUpload = uiState.liveUploadMbps ?: uiState.latestCompletedResult?.uploadMbps
        val displayPing = uiState.livePingMs ?: uiState.latestCompletedResult?.pingMs
        val displayJitter = uiState.liveJitterMs ?: uiState.latestCompletedResult?.jitterMs
        val showDashboard = uiState.isTesting || uiState.latestCompletedResult != null || uiState.phase == SpeedTestPhase.COMPLETED

        AnimatedVisibility(
            visible = showDashboard,
            enter = fadeIn(tween(motion.duration(320))) + slideInVertically(
                initialOffsetY = { it / 5 },
                animationSpec = tween(motion.duration(320))
            )
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricCard(
                        label = "DOWNLOAD",
                        value = Formatters.formatSpeed(displayDownload),
                        unit = "Mbps",
                        iconRes = R.drawable.ic_download,
                        accentColor = colors.accentCyan,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "UPLOAD",
                        value = Formatters.formatSpeed(displayUpload),
                        unit = "Mbps",
                        iconRes = R.drawable.ic_upload,
                        accentColor = colors.accentPurple,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricCard(
                        label = "PING",
                        value = Formatters.formatLatency(displayPing),
                        unit = "ms",
                        iconRes = R.drawable.ic_ping,
                        accentColor = colors.accentBlue,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "JITTER",
                        value = Formatters.formatLatency(displayJitter),
                        unit = "ms",
                        iconRes = R.drawable.ic_jitter,
                        accentColor = colors.success,
                        modifier = Modifier.weight(1f)
                    )
                }

                val latest = uiState.latestCompletedResult
                if (latest != null && !uiState.isTesting) {
                    CustomPanel(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 14.dp
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                NetPulseText(
                                    text = "LAST MEASURED RESULT",
                                    style = NetPulseTheme.typography.label,
                                    color = colors.accentCyan
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                NetPulseText(
                                    text = "${Formatters.formatDateTime(latest.timestampMillis)}  •  ${latest.networkType}",
                                    style = NetPulseTheme.typography.caption,
                                    color = colors.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            CustomActionButton(
                                text = "Details",
                                onClick = { onViewDetails(latest) },
                                variant = CustomButtonVariant.SECONDARY
                            )
                        }
                    }
                }
            }
        }

        if (!showDashboard) {
            CustomPanel(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = 16.dp
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    NetPulseText(
                        text = "REAL-TIME NETWORK DIAGNOSTICS",
                        style = NetPulseTheme.typography.label,
                        color = colors.accentCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    NetPulseText(
                        text = "Tap START TEST to measure live Ping, Jitter, Download, and Upload speeds over HTTPS.",
                        style = NetPulseTheme.typography.body,
                        color = colors.textSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    unit: String,
    @DrawableRes iconRes: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors
    CustomPanel(
        modifier = modifier,
        contentPadding = 14.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                NetPulseText(
                    text = label,
                    style = NetPulseTheme.typography.label,
                    color = colors.textMuted
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f))
                ) {
                    NetPulseVectorIcon(
                        resId = iconRes,
                        contentDescription = label,
                        tint = accentColor,
                        size = 15.dp
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                NetPulseText(
                    text = value,
                    style = NetPulseTheme.typography.metricValue,
                    color = colors.textPrimary
                )
                NetPulseText(
                    text = unit,
                    style = NetPulseTheme.typography.caption,
                    color = accentColor,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}
