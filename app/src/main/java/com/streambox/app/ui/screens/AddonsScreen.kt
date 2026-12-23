package com.streambox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.Addon
import com.streambox.app.data.UserData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
fun AddonsScreen(app: StreamBoxApp, data: UserData, onBack: () -> Unit) {
    var url by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var preview by remember { mutableStateOf<Addon?>(null) }
    val scope = rememberCoroutineScope()

    fun check() {
        busy = true
        error = null
        scope.launch {
            try {
                preview = app.addons.fetchManifest(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                error = "Could not load the addon: ${e.message}"
            } catch (e: Exception) {
                error = e.message ?: "Invalid addon address"
            } finally {
                busy = false
            }
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text("Addons", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Manifest URL") },
                placeholder = { Text("https://example.com/manifest.json") },
                singleLine = true,
                isError = error != null,
                modifier = Modifier.fillMaxWidth()
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (busy) {
                CircularProgressIndicator(Modifier.padding(top = 8.dp))
            } else {
                Button(onClick = { check() }, enabled = url.isNotBlank()) { Text("Add addon") }
            }
        }
        if (data.addons.isEmpty()) {
            item { Text("No addons installed. StreamBox does not ship with any.") }
        }
        items(data.addons, key = { it.url }) { addon ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(addon.manifest.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(
                            checked = addon.enabled,
                            onCheckedChange = { on -> app.scope.launch { app.store.setAddonEnabled(addon.url, on) } }
                        )
                    }
                    Text(addon.manifest.description.ifBlank { "No description." })
                    TextButton(onClick = { app.scope.launch { app.store.removeAddon(addon.url) } }) { Text("Remove") }
                }
            }
        }
    }

    preview?.let { addon ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("Install ${addon.manifest.name}?") },
            text = {
                Text(
                    addon.manifest.description.ifBlank { "No description." } +
                        "\n\nInstall only if you trust it and its content is legal for you to stream."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    app.scope.launch { app.store.installAddon(addon) }
                    preview = null
                    url = ""
                }) { Text("Install") }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Cancel") } }
        )
    }
}
