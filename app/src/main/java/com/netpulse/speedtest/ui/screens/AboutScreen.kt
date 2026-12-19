package com.netpulse.speedtest.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.BuildConfig
import com.netpulse.speedtest.ui.components.CustomPanel
import com.netpulse.speedtest.ui.components.NetPulseText
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    val colors = NetPulseTheme.colors

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        CustomPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NetPulseText(
                    text = "NetPulse Speed Test",
                    style = NetPulseTheme.typography.headline,
                    color = colors.textPrimary
                )
                NetPulseText(
                    text = "Version ${BuildConfig.VERSION_NAME} • ARM64 (arm64-v8a)",
                    style = NetPulseTheme.typography.caption,
                    color = colors.accentCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                NetPulseText(
                    text = "NetPulse is a native Kotlin & Jetpack Compose Internet diagnostics tool built with a 100% custom-drawn UI system and real HTTPS speed measurements.",
                    style = NetPulseTheme.typography.body,
                    color = colors.textSecondary
                )
            }
        }

        CustomPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NetPulseText(
                    text = "HOW MEASUREMENTS WORK",
                    style = NetPulseTheme.typography.label,
                    color = colors.accentCyan
                )
                NetPulseText(
                    text = "• Ping & Jitter: Measures round-trip HTTP latency across multiple uncached probes after TCP/TLS warm-up. Jitter is computed as the mean absolute variation between consecutive samples.\n\n" +
                        "• Download Speed: Streams a capped payload (up to 15 MB or 8 seconds) over HTTPS from Cloudflare's public speed test edge endpoint and computes real throughput in Mbps.\n\n" +
                        "• Upload Speed: Sends bounded binary POST bursts (up to 6 MB or 7 seconds) to Cloudflare's upload endpoint and measures acknowledged transfer throughput.\n\n" +
                        "No values are simulated or fabricated. If a network error occurs, the test stops and reports the exact reason.",
                    style = NetPulseTheme.typography.body,
                    color = colors.textSecondary
                )
            }
        }

        CustomPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                NetPulseText(
                    text = "OPEN-SOURCE TYPOGRAPHY",
                    style = NetPulseTheme.typography.label,
                    color = colors.accentCyan
                )
                NetPulseText(
                    text = "Lato and Liberation Mono fonts are bundled locally under the SIL Open Font License (OFL) v1.1.",
                    style = NetPulseTheme.typography.body,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}
