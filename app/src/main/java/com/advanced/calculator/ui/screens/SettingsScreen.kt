package com.advanced.calculator.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.advanced.calculator.BuildConfig
import com.advanced.calculator.data.preferences.AppThemeMode
import com.advanced.calculator.domain.math.AngleMode
import com.advanced.calculator.ui.viewmodel.CalculatorViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: CalculatorViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        TopAppBar(title = { Text("Settings") }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background))
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingsSectionCard("Appearance") {
                Text("App Theme", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.updateThemeMode(mode) },
                            label = { Text(when (mode) { AppThemeMode.SYSTEM -> "System"; AppThemeMode.LIGHT -> "Light"; AppThemeMode.DARK -> "Dark" }) }
                        )
                    }
                }
                HorizontalDivider()
                SwitchSettingRow("Keep Screen Awake", "Prevent screen sleep while calculating", settings.keepScreenAwake) { viewModel.updateKeepScreenAwake(it) }
            }

            SettingsSectionCard("Calculation & Formatting") {
                Text("Angle Unit", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AngleMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.angleMode == mode,
                            onClick = { viewModel.updateAngleMode(mode) },
                            label = { Text(if (mode == AngleMode.DEG) "Degrees (DEG)" else "Radians (RAD)") }
                        )
                    }
                }
                HorizontalDivider()
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Decimal Precision", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("${settings.decimalPrecision} digits", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(value = settings.decimalPrecision.toFloat(), onValueChange = { viewModel.updateDecimalPrecision(it.roundToInt()) }, valueRange = 0f..12f, steps = 11)
                }
                HorizontalDivider()
                SwitchSettingRow("Thousands Separator", "Format numbers with commas", settings.thousandsSeparator) { viewModel.updateThousandsSeparator(it) }
                HorizontalDivider()
                SwitchSettingRow("Force Scientific Notation", "Show results in exponential E-notation", settings.scientificNotation) { viewModel.updateScientificNotation(it) }
            }

            SettingsSectionCard("Keypad Feedback") {
                SwitchSettingRow("Haptic Feedback", "Vibrate gently on button press", settings.hapticFeedback) { viewModel.updateHapticFeedback(it) }
                HorizontalDivider()
                SwitchSettingRow("Button Sound", "Play system click sound on tap", settings.buttonSound) { viewModel.updateButtonSound(it) }
            }

            SettingsSectionCard("Data & About") {
                Row(modifier = Modifier.fillMaxWidth().clickable { showClearHistoryDialog = true }.padding(vertical = 8.dp)) {
                    Column {
                        Text("Clear Calculation History", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.error)
                        Text("Delete all locally saved calculations", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth().clickable { showPrivacyDialog = true }.padding(vertical = 8.dp)) {
                    Column {
                        Text("Privacy Policy", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text("100% offline, zero tracking or data collection", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Text("Advanced Calculator", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    Text("Version ${BuildConfig.VERSION_NAME} (ARM64-v8a Build)", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear History?") },
            text = { Text("Delete all saved calculation history?") },
            confirmButton = {
                TextButton(onClick = { viewModel.clearAllHistory(); showClearHistoryDialog = false; Toast.makeText(context, "History cleared", Toast.LENGTH_SHORT).show() }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showClearHistoryDialog = false }) { Text("Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = { Text("Advanced Calculator works completely offline on your device with no analytics, accounts, or network requests.") },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun SettingsSectionCard(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }.padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
