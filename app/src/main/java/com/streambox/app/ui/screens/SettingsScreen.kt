package com.streambox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.streambox.app.BuildConfig
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.UserData
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: StreamBoxApp, data: UserData, onAddons: () -> Unit) {
    var key by remember(data.apiKey) { mutableStateOf(data.apiKey) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("TMDB API key or read access token") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            when {
                data.apiKey.isNotBlank() -> "Using the key saved on this phone."
                BuildConfig.TMDB_API_KEY.isNotBlank() -> "Using the key built into this app."
                else -> "No key yet. Get one free at themoviedb.org under Settings, API."
            },
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = { app.scope.launch { app.store.setApiKey(key) } }) { Text("Save key") }
        OutlinedButton(onClick = onAddons, modifier = Modifier.fillMaxWidth()) {
            Text("Manage addons (${data.addons.size})")
        }
        Text("Version ${BuildConfig.VERSION_NAME}")
        Text(
            "This product uses the TMDB API but is not endorsed or certified by TMDB.\n\n" +
                "StreamBox includes no video content. Only use addons and links for content you " +
                "own, have permission to stream, or that is legally available.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
