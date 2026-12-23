package com.streambox.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.streambox.app.StreamBoxApp
import com.streambox.app.core.AddonUrls
import com.streambox.app.data.Progress
import com.streambox.app.data.StreamResult
import com.streambox.app.data.Subtitle
import com.streambox.app.data.UserData
import com.streambox.app.ui.SourceRequest
import kotlinx.coroutines.launch

@Composable
fun SourcesScreen(
    app: StreamBoxApp,
    data: UserData,
    request: SourceRequest,
    onBack: () -> Unit,
    onManageAddons: () -> Unit,
    play: (Progress) -> Unit
) {
    var result by remember(request) { mutableStateOf<StreamResult?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var ownUrl by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(request, data.addons, attempt) {
        result = null
        result = app.addons.streams(data.addons, request.type, request.ids)
    }

    fun start(url: String, subtitles: List<Subtitle>) {
        app.scope.launch {
            val saved = app.store.progressFor(request.videoKey)
            play(
                Progress(
                    videoKey = request.videoKey,
                    media = request.media,
                    label = request.label,
                    url = url,
                    positionMs = saved?.positionMs ?: 0L,
                    durationMs = saved?.durationMs ?: 0L,
                    subtitles = subtitles
                )
            )
        }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text(request.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("Available sources", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val current = result
        if (current == null) {
            item { CircularProgressIndicator() }
        } else {
            items(current.sources) { source ->
                Card(Modifier.fillMaxWidth().clickable { start(source.url, source.subtitles) }) {
                    Column(Modifier.padding(14.dp)) {
                        Text(source.label, fontWeight = FontWeight.SemiBold)
                        if (source.details.isNotBlank()) Text(source.details)
                        Text(source.addonName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (current.sources.isEmpty()) {
                item {
                    Text(
                        if (data.addons.none { it.enabled }) "No addons are enabled. Install one, or play your own link below."
                        else "No sources are available for this title."
                    )
                }
            }
            items(current.problems) { Text(it, color = MaterialTheme.colorScheme.error) }
            item {
                OutlinedButton(onClick = { attempt++ }) { Text("Search again") }
                OutlinedButton(onClick = onManageAddons) { Text("Manage addons") }
            }
        }
        item {
            OutlinedTextField(
                value = ownUrl,
                onValueChange = { ownUrl = it },
                label = { Text("Your own video URL") },
                supportingText = { Text("Only play videos you own or are allowed to stream.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { start(ownUrl.trim(), emptyList()) },
                enabled = AddonUrls.isPlayableUrl(ownUrl)
            ) { Text("Play link") }
        }
    }
}
