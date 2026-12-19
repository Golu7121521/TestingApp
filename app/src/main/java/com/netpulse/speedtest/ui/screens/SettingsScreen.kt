package com.netpulse.speedtest.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.BuildConfig
import com.netpulse.speedtest.R
import com.netpulse.speedtest.data.ThemeMode
import com.netpulse.speedtest.ui.components.CustomPanel
import com.netpulse.speedtest.ui.components.NetPulseText
import com.netpulse.speedtest.ui.components.NetPulseVectorIcon
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    historyCount: Int,
    onSelectTheme: (ThemeMode) -> Unit,
    onClearHistoryClick: () -> Unit,
    onAboutClick: () -> Unit,
    onPrivacyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // Appearance Section
        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                NetPulseText(
                    text = "APPEARANCE",
                    style = NetPulseTheme.typography.label,
                    color = colors.accentCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                NetPulseText(
                    text = "Theme Preference",
                    style = NetPulseTheme.typography.subtitle,
                    color = colors.textPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                NetPulseText(
                    text = "Choose Dark, Light, or follow your Android system theme.",
                    style = NetPulseTheme.typography.caption,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val isSelected = themeMode == mode
                        val shape = RoundedCornerShape(NetPulseTheme.radii.md)
                        val interaction = remember(mode) { MutableInteractionSource() }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(shape)
                                .background(
                                    if (isSelected) colors.accentBlue.copy(alpha = 0.22f)
                                    else colors.surfaceElevated
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) colors.accentCyan else colors.border,
                                    shape = shape
                                )
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    role = Role.RadioButton,
                                    onClick = { onSelectTheme(mode) }
                                )
                                .padding(vertical = 12.dp)
                        ) {
                            NetPulseText(
                                text = mode.label,
                                style = NetPulseTheme.typography.subtitle,
                                color = if (isSelected) colors.accentCyan else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        // Data Management Section
        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp,
            onClick = onClearHistoryClick
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    NetPulseText(
                        text = "Clear Test History",
                        style = NetPulseTheme.typography.subtitle,
                        color = colors.error
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    NetPulseText(
                        text = if (historyCount == 0) {
                            "No saved test records"
                        } else {
                            "$historyCount saved record${if (historyCount == 1) "" else "s"} on this device"
                        },
                        style = NetPulseTheme.typography.caption,
                        color = colors.textSecondary
                    )
                }
                NetPulseVectorIcon(
                    resId = R.drawable.ic_trash,
                    contentDescription = "Clear History",
                    tint = colors.error,
                    size = 20.dp
                )
            }
        }

        // Information Links
        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp,
            onClick = onAboutClick
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    NetPulseText(
                        text = "About NetPulse",
                        style = NetPulseTheme.typography.subtitle,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    NetPulseText(
                        text = "Testing methodology, architecture & font licenses",
                        style = NetPulseTheme.typography.caption,
                        color = colors.textSecondary
                    )
                }
                NetPulseVectorIcon(
                    resId = R.drawable.ic_chevron_right,
                    contentDescription = "Open About",
                    tint = colors.textMuted,
                    size = 20.dp
                )
            }
        }

        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp,
            onClick = onPrivacyClick
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    NetPulseText(
                        text = "Privacy Policy",
                        style = NetPulseTheme.typography.subtitle,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    NetPulseText(
                        text = "Zero tracking, local storage & network data usage",
                        style = NetPulseTheme.typography.caption,
                        color = colors.textSecondary
                    )
                }
                NetPulseVectorIcon(
                    resId = R.drawable.ic_chevron_right,
                    contentDescription = "Open Privacy Policy",
                    tint = colors.textMuted,
                    size = 20.dp
                )
            }
        }

        // App Version Card
        CustomPanel(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 18.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                NetPulseText(
                    text = "App Version",
                    style = NetPulseTheme.typography.subtitle,
                    color = colors.textPrimary
                )
                NetPulseText(
                    text = "v${BuildConfig.VERSION_NAME} (ARM64)",
                    style = NetPulseTheme.typography.bodyMedium,
                    color = colors.accentCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
