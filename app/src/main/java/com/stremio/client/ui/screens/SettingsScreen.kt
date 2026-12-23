package com.stremio.client.ui.screens

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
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
                .padding(bottom = 90.dp)
        ) {
            SectionHeader("Preferred audio language")
            val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("prefs", 0)
            var chosen by remember { mutableStateOf(prefs.getString("lang", "Hindi")) }
            listOf("Hindi", "English", "Tamil", "Telugu", "Multi").forEach { l ->
                Row(Modifier.fillMaxWidth().clickable { chosen = l; prefs.edit().putString("lang", l).apply() }, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.RadioButton(selected = chosen == l, onClick = null, modifier = Modifier.padding(8.dp))
                    Text(l)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))

            SectionHeader("Plugins and addons")
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onOpenAddons, modifier = Modifier.fillMaxWidth()) { Text("Manage plugins and addons") }
            Spacer(modifier = Modifier.height(24.dp))

            SectionHeader("Torrent Streaming Server (Optional)")
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "For Torrentio infoHash streams: enter a Stremio streaming server URL (e.g. http://127.0.0.1:11470) to play in-app, or leave blank to open magnet links in an external app.",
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
                shape = RoundedCornerShape(16.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    viewModel.saveStreamingServerUrl(serverUrlInput)
                    feedbackMessage = "Streaming server URL saved."
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Streaming Server")
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(24.dp))

            SectionHeader("Storage & Cache")
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    viewModel.clearAppCache()
                    feedbackMessage = "Image and app cache cleared."
                },
                modifier = Modifier.fillMaxWidth()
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
