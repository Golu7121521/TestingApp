package com.netspeed.tester.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netspeed.tester.BuildConfig
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.data.ThemeMode
import com.netspeed.tester.ui.Legal
import com.netspeed.tester.ui.components.AppCard
import com.netspeed.tester.ui.components.IconBubble
import com.netspeed.tester.ui.components.OptionTile
import com.netspeed.tester.ui.components.ScreenHeader
import com.netspeed.tester.ui.components.TextDialog
import com.netspeed.tester.ui.viewmodel.SettingsViewModel

@Composable
fun SettingsScreen(vm: SettingsViewModel, onOpenAbout: () -> Unit) {
    val unit by vm.unit.collectAsStateWithLifecycle()
    val theme by vm.theme.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Settings")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppCard {
                SectionTitle("Speed unit")
                SpeedUnit.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { u ->
                            OptionTile(u.label, u.description, u == unit, Modifier.weight(1f)) { vm.setUnit(u) }
                        }
                    }
                }
            }
            AppCard {
                SectionTitle("Appearance")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ThemeMode.entries.forEach { m ->
                        val icon = when (m) {
                            ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            ThemeMode.DARK -> Icons.Rounded.DarkMode
                        }
                        OptionTile(m.label, null, m == theme, Modifier.weight(1f), icon) { vm.setTheme(m) }
                    }
                }
            }
            AppCard {
                SectionTitle("Other")
                ActionRow(Icons.Rounded.DeleteSweep, "Clear Test History", null) { confirmClear = true }
                ActionRow(Icons.Rounded.Info, "About Application", "NetSpeed", onOpenAbout)
                ActionRow(Icons.Rounded.Info, "App Version", BuildConfig.VERSION_NAME, null)
                ActionRow(Icons.Rounded.PrivacyTip, "Privacy Policy", null) { showPrivacy = true }
                ActionRow(Icons.Rounded.Code, "Open Source Licenses", null) { showLicenses = true }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear history?") },
            text = { Text("All saved test results will be permanently deleted.") },
            confirmButton = { TextButton(onClick = { vm.clearHistory(); confirmClear = false }) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
    if (showPrivacy) TextDialog("Privacy Policy", Legal.PRIVACY) { showPrivacy = false }
    if (showLicenses) TextDialog("Open Source Licenses", Legal.LICENSES) { showLicenses = false }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(bottom = 10.dp)
    )
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, value: String?, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBubble(icon, MaterialTheme.colorScheme.primary, 36)
        Spacer(Modifier.size(14.dp))
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        if (value != null) Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
