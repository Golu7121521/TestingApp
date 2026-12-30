package com.stremio.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stremio.client.ui.components.CinemaTopBar
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenAddons: () -> Unit
) {
    val savedServerUrl by viewModel.streamingServerUrl.collectAsState()
    var serverUrlInput by remember { mutableStateOf(savedServerUrl) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("prefs", 0) }
    val languageOptions = listOf("Hindi", "English", "Tamil", "Telugu", "Malayalam", "Kannada", "Multi", "Original")
    val qualityOptions = listOf("Auto (Best)", "4K", "2K", "1080p", "720p", "480p")

    var selectedLanguage by remember {
        mutableStateOf(prefs.getString("lang", "Hindi") ?: "Hindi")
    }
    var selectedQuality by remember {
        mutableStateOf(prefs.getString("quality", "Auto (Best)") ?: "Auto (Best)")
    }

    LaunchedEffect(savedServerUrl) {
        if (serverUrlInput.isBlank() && savedServerUrl.isNotBlank()) {
            serverUrlInput = savedServerUrl
        }
    }

    Scaffold(
        topBar = { CinemaTopBar("Settings", onBack) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 96.dp)
        ) {
            SectionHeader("Playback Preferences")
            Spacer(modifier = Modifier.height(12.dp))

            SettingsDropdown(
                label = "Preferred Audio Language",
                options = languageOptions,
                selected = selectedLanguage,
                onSelect = { lang ->
                    selectedLanguage = lang
                    prefs.edit().putString("lang", lang).apply()
                    feedbackMessage = "Preferred language set to $lang."
                }
            )

            Spacer(modifier = Modifier.height(14.dp))

            SettingsDropdown(
                label = "Preferred Video Quality",
                options = qualityOptions,
                selected = selectedQuality,
                onSelect = { quality ->
                    selectedQuality = quality
                    prefs.edit().putString("quality", quality).apply()
                    feedbackMessage = "Preferred video quality set to $quality."
                }
            )

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))

            SectionHeader("Plugins and Addons")
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onOpenAddons,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Manage Plugins and Addons")
            }

            Spacer(modifier = Modifier.height(24.dp))

            SectionHeader("Torrent Streaming Server (Optional)")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "For Torrentio infoHash streams: enter a Stremio streaming server URL (e.g. http://127.0.0.1:11470) to play via server, or leave blank to stream/download directly in-app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = serverUrlInput,
                onValueChange = { serverUrlInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Streaming Server URL") },
                placeholder = { Text("http://127.0.0.1:11470") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    viewModel.saveStreamingServerUrl(serverUrlInput)
                    feedbackMessage = "Streaming server URL saved."
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Streaming Server")
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))

            SectionHeader("Storage & Cache")
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    viewModel.clearAppCache()
                    feedbackMessage = "Image and app cache cleared."
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Clear Cache")
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = feedbackMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsDropdown(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
