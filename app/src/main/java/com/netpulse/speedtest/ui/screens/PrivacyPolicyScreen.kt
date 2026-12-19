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
import com.netpulse.speedtest.ui.components.CustomPanel
import com.netpulse.speedtest.ui.components.NetPulseText
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun PrivacyPolicyScreen(modifier: Modifier = Modifier) {
    val colors = NetPulseTheme.colors

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        PrivacySectionCard(
            title = "ZERO TRACKING & NO ADS",
            body = "NetPulse Speed Test does not contain advertising SDKs, analytics trackers, user profiling, or hidden background telemetry. We do not collect, sell, or share your personal information."
        )

        PrivacySectionCard(
            title = "LOCAL-ONLY HISTORY",
            body = "All completed speed test results (Download, Upload, Ping, Jitter, timestamp, and connection type) are stored exclusively in a local Room database on your device. Your test history is never uploaded to any external server and can be permanently erased at any time from Settings or Test History."
        )

        PrivacySectionCard(
            title = "NETWORK TEST DATA USAGE",
            body = "Speed tests only run when you explicitly tap START TEST. NetPulse never runs background speed tests. Each test transfers up to 15 MB download and 6 MB upload (less on slower connections due to time limits) over HTTPS to Cloudflare's public speed test endpoints. As with any web request, the test endpoint sees your device's IP address to route test traffic."
        )

        PrivacySectionCard(
            title = "PERMISSIONS USED",
            body = "• INTERNET: Required to perform real download, upload, and ping speed tests.
" +
                "• ACCESS_NETWORK_STATE: Required to check whether your device is online and display the active connection type (Wi-Fi, Cellular, Ethernet, or VPN).

" +
                "NetPulse does not request location, contacts, storage, camera, or phone permissions."
        )

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun PrivacySectionCard(title: String, body: String) {
    val colors = NetPulseTheme.colors
    CustomPanel(modifier = Modifier.fillMaxWidth(), contentPadding = 18.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NetPulseText(
                text = title,
                style = NetPulseTheme.typography.label,
                color = colors.accentCyan
            )
            NetPulseText(
                text = body,
                style = NetPulseTheme.typography.body,
                color = colors.textSecondary
            )
        }
    }
}
