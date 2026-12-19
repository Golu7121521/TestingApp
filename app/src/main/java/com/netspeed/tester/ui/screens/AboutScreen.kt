package com.netspeed.tester.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.netspeed.tester.BuildConfig
import com.netspeed.tester.ui.Legal
import com.netspeed.tester.ui.components.AppCard
import com.netspeed.tester.ui.components.InfoRow
import com.netspeed.tester.ui.components.ScreenHeader
import com.netspeed.tester.ui.components.TextDialog

@Composable
fun AboutScreen(onBack: () -> Unit) {
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("About", onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.size(92.dp).clip(RoundedCornerShape(28.dp))
                    .background(Brush.linearGradient(listOf(cs.primary, cs.secondary))),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Speed, null, tint = Color.White, modifier = Modifier.size(52.dp)) }
            Text("NetSpeed", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text("Version ${BuildConfig.VERSION_NAME}", color = cs.onSurfaceVariant)
            Text(Legal.DESCRIPTION, textAlign = TextAlign.Center)
            AppCard {
                InfoRow("Developer", "Your Name (placeholder)")
                InfoRow("Contact", "contact@example.com")
                InfoRow("Package", "com.netspeed.tester")
            }
            OutlinedButton(onClick = { showPrivacy = true }, modifier = Modifier.fillMaxWidth()) { Text("Privacy Policy") }
            OutlinedButton(onClick = { showLicenses = true }, modifier = Modifier.fillMaxWidth()) { Text("Open Source Licenses") }
        }
    }
    if (showPrivacy) TextDialog("Privacy Policy", Legal.PRIVACY) { showPrivacy = false }
    if (showLicenses) TextDialog("Open Source Licenses", Legal.LICENSES) { showLicenses = false }
}
