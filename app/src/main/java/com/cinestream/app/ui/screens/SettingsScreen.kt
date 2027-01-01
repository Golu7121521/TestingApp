package com.cinestream.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cinestream.app.BuildConfig
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.model.AspectRatioMode
import com.cinestream.app.model.PreferredAudio
import com.cinestream.app.model.PreferredQuality
import com.cinestream.app.ui.components.BadgePill
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(repository: CineStreamRepository) {
    val settings by repository.settings.collectAsState()
    val catalogAddons by repository.catalogAddons.collectAsState()
    val streamAddons by repository.streamAddons.collectAsState()
    val providerManifests by repository.providerManifests.collectAsState()
    val downloads by repository.downloads.collectAsState()
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf("Sources") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    // Dialog states
    var showAddSourceDialog by remember { mutableStateOf(false) }
    var showAddCatalogDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }

    val activeSourcesCount = streamAddons.count { it.enabled } +
        providerManifests.filter { it.enabled }.sumOf { p -> p.providers.count { it.enabled } }
    val activeCatalogsCount = catalogAddons.count { it.enabled }
    val vaultBytes = remember(downloads, statusMessage) { repository.downloadVault.getVaultSizeBytes() }
    val cacheBytes = remember(statusMessage) { repository.pluginRuntime.getScriptCacheSizeBytes() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineLarge)
        }

        // Overview Stats Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CineColors.SurfaceDark)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatColumn("Sources", activeSourcesCount.toString(), CineColors.AccentBright)
                StatColumn("Catalogs", activeCatalogsCount.toString(), CineColors.SkyAccent)
                StatColumn("Offline", StremioClient.formatBytes(vaultBytes), CineColors.EmeraldBadge)
            }
        }

        // 4 Segmented Tabs
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CineColors.SurfaceDark)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(4.dp)
            ) {
                listOf("Sources", "Catalogs", "Playback", "Storage").forEach { tab ->
                    val active = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) CineColors.Accent else Color.Transparent)
                            .clickable { selectedTab = tab }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color.White else CineColors.TextSecondary
                        )
                    }
                }
            }
        }

        statusMessage?.let { msg ->
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CineColors.SkyAccent.copy(alpha = 0.16f))
                        .border(1.dp, CineColors.SkyAccent.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = CineColors.SkyAccent)
                }
            }
        }

        when (selectedTab) {
            "Sources" -> {
                // Stremio Stream Addons Card
                item {
                    SettingsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Stremio Stream Addons", style = MaterialTheme.typography.titleMedium)
                            SmallActionPill("+ Add") {
                                urlInput = ""
                                showAddSourceDialog = true
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        streamAddons.forEach { addon ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(addon.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        if (addon.isDefault) {
                                            BadgePill("DEFAULT", CineColors.Accent.copy(alpha = 0.22f), CineColors.AccentBright)
                                        }
                                    }
                                    Text(
                                        text = addon.manifestUrl,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CineColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            repository.refreshStreamAddon(addon.id)
                                            statusMessage = "Refreshed ${addon.name}"
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = CineColors.TextSecondary)
                                }
                                if (!addon.isDefault) {
                                    IconButton(
                                        onClick = { repository.removeStreamAddon(addon.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = CineColors.CoralAccent)
                                    }
                                }
                                Switch(
                                    checked = addon.enabled,
                                    onCheckedChange = { repository.toggleStreamAddon(addon.id, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Accent)
                                )
                            }
                        }
                    }
                }

                // JS Streaming Plugins & Providers Card
                item {
                    SettingsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("JS Streaming Plugins & Providers", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallActionPill("Refresh All") {
                                    scope.launch {
                                        repository.refreshAllProviderPacks()
                                        statusMessage = "Refreshed all JS provider packs"
                                    }
                                }
                                SmallActionPill("+ Add") {
                                    urlInput = ""
                                    showAddSourceDialog = true
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))

                        providerManifests.forEach { pack ->
                            var expanded by remember(pack.id) { mutableStateOf(false) }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineColors.SurfaceElevated)
                                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { expanded = !expanded },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(pack.name, style = MaterialTheme.typography.titleMedium)
                                            if (pack.isDefault) {
                                                BadgePill("DEFAULT", CineColors.SkyAccent.copy(alpha = 0.2f), CineColors.SkyAccent)
                                            }
                                        }
                                        Text(
                                            text = "${pack.providers.count { it.enabled }} / ${pack.providers.size} scrapers enabled",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CineColors.TextMuted
                                        )
                                    }
                                    if (!pack.isDefault) {
                                        IconButton(onClick = { repository.removeProviderPack(pack.id) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = CineColors.CoralAccent)
                                        }
                                    }
                                    Switch(
                                        checked = pack.enabled,
                                        onCheckedChange = { repository.toggleProviderPack(pack.id, it) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Accent)
                                    )
                                    Icon(
                                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = "Expand",
                                        tint = CineColors.TextSecondary
                                    )
                                }

                                if (expanded) {
                                    Spacer(Modifier.height(8.dp))
                                    if (pack.providers.isEmpty()) {
                                        Text(
                                            text = "No scrapers loaded yet. Tap Refresh All to sync manifest.",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CineColors.TextMuted
                                        )
                                    } else {
                                        pack.providers.forEach { prov ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(prov.name, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                                                    val meta = buildList {
                                                        if (prov.supportedTypes.isNotEmpty()) add(prov.supportedTypes.joinToString("/").uppercase())
                                                        if (prov.formats.isNotEmpty()) add(prov.formats.joinToString(", "))
                                                    }.joinToString(" • ")
                                                    if (meta.isNotBlank()) {
                                                        Text(meta, style = MaterialTheme.typography.labelMedium, color = CineColors.TextMuted)
                                                    }
                                                }
                                                Switch(
                                                    checked = prov.enabled,
                                                    onCheckedChange = { repository.toggleSingleProvider(pack.id, prov.id, it) },
                                                    colors = SwitchDefaults.colors(checkedTrackColor = CineColors.SkyAccent)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "Catalogs" -> {
                item {
                    SettingsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Stremio Catalog Addons", style = MaterialTheme.typography.titleMedium)
                            SmallActionPill("+ Add") {
                                urlInput = ""
                                showAddCatalogDialog = true
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        catalogAddons.forEach { addon ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(addon.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        if (addon.isOfficial) {
                                            BadgePill("OFFICIAL", CineColors.EmeraldBadge.copy(alpha = 0.22f), CineColors.EmeraldBadge)
                                        }
                                    }
                                    Text(
                                        text = addon.manifestUrl,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CineColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            repository.refreshCatalogAddon(addon.id)
                                            statusMessage = "Refreshed ${addon.name}"
                                        }
                                    },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = CineColors.TextSecondary)
                                }
                                if (!addon.isDefault) {
                                    IconButton(
                                        onClick = { repository.removeCatalogAddon(addon.id) },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = CineColors.CoralAccent)
                                    }
                                }
                                Switch(
                                    checked = addon.enabled,
                                    onCheckedChange = { repository.toggleCatalogAddon(addon.id, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Accent)
                                )
                            }
                        }
                    }
                }
            }

            "Playback" -> {
                item {
                    SettingsCard {
                        PreferenceRow("Preferred Quality", settings.preferredQuality.label) {
                            showQualityDialog = true
                        }
                        PreferenceRow("Preferred Audio Language", settings.preferredAudio.label) {
                            showAudioDialog = true
                        }
                        SwitchRow("Auto-Play Next Episode", settings.autoPlayNextEpisode) {
                            repository.updateSettings { s -> s.copy(autoPlayNextEpisode = it) }
                        }
                        SwitchRow("Auto-Landscape Fullscreen", settings.autoLandscapeFullscreen) {
                            repository.updateSettings { s -> s.copy(autoLandscapeFullscreen = it) }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text("Double-Tap Seek Interval", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 10, 15, 30).forEach { sec ->
                                val active = settings.seekIntervalSeconds == sec
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) CineColors.Accent else CineColors.SurfaceElevated)
                                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(10.dp))
                                        .clickable { repository.updateSettings { s -> s.copy(seekIntervalSeconds = sec) } }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${sec}s", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text("Default Video Aspect Ratio", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AspectRatioMode.entries.forEach { mode ->
                                val active = settings.aspectRatioMode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) CineColors.Accent else CineColors.SurfaceElevated)
                                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(10.dp))
                                        .clickable { repository.updateSettings { s -> s.copy(aspectRatioMode = mode) } }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(mode.label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            "Storage" -> {
                item {
                    SettingsCard {
                        Text("Offline Media Vault", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${downloads.size} items • ${StremioClient.formatBytes(vaultBytes)} stored privately inside app",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.TextMuted
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Plugin Script Cache", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${(cacheBytes / 1024L)} KB cached (6-hour TTL)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.TextMuted
                        )
                        Spacer(Modifier.height(14.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    repository.pluginRuntime.clearScriptCache()
                                    statusMessage = "Plugin script cache cleared."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.SurfaceElevated),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear Cache")
                            }
                            Button(
                                onClick = {
                                    repository.clearWatchHistory()
                                    statusMessage = "Watch history cleared."
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.SurfaceElevated),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Clear History")
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                repository.downloadVault.deleteAll()
                                statusMessage = "All offline downloads deleted."
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.ErrorRed.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Delete All Offline Downloads", color = CineColors.CoralAccent)
                        }
                    }
                }

                item {
                    SettingsCard {
                        Text("About CineStream", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} • ARM64-v8a Build",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.SkyAccent
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Theater-grade streaming with Media3 ExoPlayer, QuickJS plugins, Stremio addons, and built-in P2P torrent playback.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.TextMuted
                        )
                    }
                }
            }
        }
    }

    // Add Source Dialog (Auto-detects JS Pack, single .js plugin, or Stremio stream addon)
    if (showAddSourceDialog) {
        AlertDialog(
            onDismissRequest = { showAddSourceDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Add Stream Source") },
            text = {
                Column {
                    Text(
                        text = "Enter a JS provider pack manifest URL, a single .js plugin URL, or a Stremio stream addon URL (https:// or stremio://).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CineColors.TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://... or stremio://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = urlInput
                    showAddSourceDialog = false
                    scope.launch {
                        val res = repository.addSourceUrlAutoDetect(target)
                        statusMessage = res.fold(onSuccess = { it }, onFailure = { it.message ?: "Failed to add source." })
                    }
                }) {
                    Text("Add", color = CineColors.AccentBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSourceDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }

    // Add Catalog Addon Dialog
    if (showAddCatalogDialog) {
        AlertDialog(
            onDismissRequest = { showAddCatalogDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Add Catalog Addon") },
            text = {
                Column {
                    Text(
                        text = "Supports https:// and stremio:// manifest links.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CineColors.TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        placeholder = { Text("https://.../manifest.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = urlInput
                    showAddCatalogDialog = false
                    scope.launch {
                        val res = repository.addCatalogAddon(target)
                        statusMessage = res.fold(
                            onSuccess = { "Added catalog addon: ${it.name}" },
                            onFailure = { it.message ?: "Failed to add catalog addon." }
                        )
                    }
                }) {
                    Text("Add", color = CineColors.AccentBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCatalogDialog = false }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }

    if (showQualityDialog) {
        AlertDialog(
            onDismissRequest = { showQualityDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Preferred Quality") },
            text = {
                Column {
                    PreferredQuality.entries.forEach { q ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repository.updateSettings { s -> s.copy(preferredQuality = q) }
                                    showQualityDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.preferredQuality == q, onClick = {
                                repository.updateSettings { s -> s.copy(preferredQuality = q) }
                                showQualityDialog = false
                            })
                            Text(q.label, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    if (showAudioDialog) {
        AlertDialog(
            onDismissRequest = { showAudioDialog = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Preferred Audio Language") },
            text = {
                Column {
                    PreferredAudio.entries.forEach { audio ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    repository.updateSettings { s -> s.copy(preferredAudio = audio) }
                                    showAudioDialog = false
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = settings.preferredAudio == audio, onClick = {
                                repository.updateSettings { s -> s.copy(preferredAudio = audio) }
                                showAudioDialog = false
                            })
                            Text(audio.label, color = Color.White)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun StatColumn(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color, fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelMedium, color = CineColors.TextMuted)
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        content()
    }
}

@Composable
private fun SmallActionPill(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CineColors.SurfaceElevated)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 5.dp)
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = Color.White)
    }
}

@Composable
private fun PreferenceRow(title: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = CineColors.SkyAccent)
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Accent)
        )
    }
}
