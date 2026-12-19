package com.netpulse.speedtest.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.R
import com.netpulse.speedtest.data.SpeedTestResult
import com.netpulse.speedtest.domain.Formatters
import com.netpulse.speedtest.ui.components.CustomActionButton
import com.netpulse.speedtest.ui.components.CustomButtonVariant
import com.netpulse.speedtest.ui.components.CustomPanel
import com.netpulse.speedtest.ui.components.NetPulseText
import com.netpulse.speedtest.ui.components.NetPulseVectorIcon
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun HistoryScreen(
    history: List<SpeedTestResult>,
    onSelectResult: (SpeedTestResult) -> Unit,
    onRunNewTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors

    if (history.isEmpty()) {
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
                            .background(colors.accentBlue.copy(alpha = 0.16f))
                            .border(1.dp, colors.accentCyan.copy(alpha = 0.4f), CircleShape)
                    ) {
                        NetPulseVectorIcon(
                            resId = R.drawable.ic_nav_history,
                            contentDescription = "No History",
                            tint = colors.accentCyan,
                            size = 30.dp
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    NetPulseText(
                        text = "No Speed Tests Yet",
                        style = NetPulseTheme.typography.title,
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    NetPulseText(
                        text = "Completed speed tests are automatically saved locally on your device so you can track connection performance over time.",
                        style = NetPulseTheme.typography.body,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(22.dp))
                    CustomActionButton(
                        text = "Run Your First Test",
                        onClick = onRunNewTest,
                        variant = CustomButtonVariant.PRIMARY
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        items(items = history, key = { it.id }) { result ->
            HistoryItemCard(
                result = result,
                onClick = { onSelectResult(result) }
            )
        }
        item {
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun HistoryItemCard(
    result: SpeedTestResult,
    onClick: () -> Unit
) {
    val colors = NetPulseTheme.colors
    val badgeShape = RoundedCornerShape(NetPulseTheme.radii.pill)

    CustomPanel(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 16.dp,
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                NetPulseText(
                    text = Formatters.formatDateTime(result.timestampMillis),
                    style = NetPulseTheme.typography.caption,
                    color = colors.textSecondary
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(colors.accentBlue.copy(alpha = 0.16f))
                            .border(1.dp, colors.accentBlue.copy(alpha = 0.35f), badgeShape)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        NetPulseText(
                            text = result.networkType,
                            style = NetPulseTheme.typography.caption,
                            color = colors.accentCyan
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    NetPulseVectorIcon(
                        resId = R.drawable.ic_chevron_right,
                        contentDescription = "View Details",
                        tint = colors.textMuted,
                        size = 18.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                HistoryStatColumn(
                    label = "DOWN",
                    value = "${Formatters.formatSpeed(result.downloadMbps)} Mbps",
                    accentColor = colors.accentCyan,
                    modifier = Modifier.weight(1f)
                )
                HistoryStatColumn(
                    label = "UP",
                    value = "${Formatters.formatSpeed(result.uploadMbps)} Mbps",
                    accentColor = colors.accentPurple,
                    modifier = Modifier.weight(1f)
                )
                HistoryStatColumn(
                    label = "PING",
                    value = "${Formatters.formatLatency(result.pingMs)} ms",
                    accentColor = colors.accentBlue,
                    modifier = Modifier.weight(0.8f)
                )
            }
        }
    }
}

@Composable
private fun HistoryStatColumn(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors
    Column(modifier = modifier) {
        NetPulseText(
            text = label,
            style = NetPulseTheme.typography.label,
            color = colors.textMuted
        )
        Spacer(modifier = Modifier.height(4.dp))
        NetPulseText(
            text = value,
            style = NetPulseTheme.typography.subtitle,
            color = accentColor
        )
    }
}
