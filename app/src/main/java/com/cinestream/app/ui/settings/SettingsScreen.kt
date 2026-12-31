package com.cinestream.app.ui.settings

import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Storage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cinestream.app.BuildConfig
import com.cinestream.app.data.model.PreferredAudio
import com.cinestream.app.data.model.PreferredQuality
import com.cinestream.app.data.model.ResizePreference
import com.cinestream.app.ui.theme.CineColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showAddProviderDialog by remember { mutableStateOf(false) }
    var showAddCatalogDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var expandedManifestUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    var page by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.activity.compose.BackHandler(page != 0) { page = 0 }
    val pages = listOf("Settings", "Sources", "Catalogs", "Playback", "Storage and about")

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (page != 0) {
                        IconButton(onClick = { page = 0 }) {
                            Icon(androidx.compose.material.icons.Icons.Rounded.ArrowBackIosNew, contentDescription = "Back")
                        }
                    }
                    Text(pages[page], fontSize = if (page == 0) 30.sp else 22.sp, fontWeight = FontWeight.Black, color = CineColors.TextPrimary)
                }
                if (state.isBusy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (page == 0) {
                items(4) { i ->
                    val icon = listOf(Icons.Rounded.Extension, Icons.Rounded.MovieFilter, Icons.Rounded.PlayCircle, Icons.Rounded.Storage)[i]
                    val hint = listOf("Streaming plugins and providers", "Posters and movie information", "Quality, audio, seek and screen", "Cache, history and version")[i]
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(CineColors.SurfaceDark).clickable { page = i + 1 }.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = CineColors.Accent)
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 16.dp)) {
                            Text(pages[i + 1], color = CineColors.TextPrimary, fontWeight = FontWeight.Bold)
                            Text(hint, color = CineColors.TextSecondary, fontSize = 12.sp)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = CineColors.TextMuted)
                    }
                }
            }

            // 1. STREAMING PROVIDER ADDONS / PLUGINS
            if (page == 1) item {
                SettingsSectionCard(
                    title = "Streaming Plugins & Providers",
                    subtitle = "Add manifest.json or JS provider URLs for video streaming",
                    headerAction = {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = viewModel::refreshAllProviderManifests) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Refresh Providers",
                                    tint = CineColors.SkyAccent
                                )
                            }
                            Button(
                                onClick = { showAddProviderDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", fontSize = 13.sp)
                            }
                        }
                    }
                ) {
                    state.providerManifests.forEachIndexed { index, manifest ->
                        if (index > 0) {
                            HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 10.dp))
                        }
                        val isExpanded = expandedManifestUrl == manifest.manifestUrl
                        val enabledCount = manifest.scrapers.count {
                            it.enabled && it.id !in state.settings.disabledScraperIds
                        }

                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedManifestUrl = if (isExpanded) null else manifest.manifestUrl
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Extension,
                                    contentDescription = null,
                                    tint = CineColors.Accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = manifest.name,
                                            color = CineColors.TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        )
                                        if (manifest.isDefault) {
                                            Spacer(Modifier.width(6.dp))
                                            BadgePill(text = "DEFAULT", color = CineColors.SkyAccent)
                                        }
                                    }
                                    Text(
                                        text = "v${manifest.version} • $enabledCount/${manifest.scrapers.size} active",
                                        color = CineColors.TextSecondary,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = manifest.manifestUrl,
                                        color = CineColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = manifest.enabled,
                                    onCheckedChange = { viewModel.toggleManifestEnabled(manifest.manifestUrl, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Accent)
                                )
                                IconButton(onClick = {
                                    expandedManifestUrl = if (isExpanded) null else manifest.manifestUrl
                                }) {
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = "Expand",
                                        tint = CineColors.TextSecondary
                                    )
                                }
                                if (!manifest.isDefault) {
                                    IconButton(onClick = { viewModel.removeProviderManifest(manifest.manifestUrl) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove",
                                            tint = CineColors.CoralAccent
                                        )
                                    }
                                }
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (manifest.scrapers.isEmpty()) {
                                        Text(
                                            text = "No scrapers loaded yet. Tap Refresh above to fetch manifest.",
                                            color = CineColors.TextSecondary,
                                            fontSize = 12.sp
                                        )
                                    } else {
                                        manifest.scrapers.forEach { scraper ->
                                            val scraperEnabled = scraper.enabled &&
                                                scraper.id !in state.settings.disabledScraperIds
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(CineColors.SurfaceElevated)
                                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Text(
                                                            text = scraper.name,
                                                            color = CineColors.TextPrimary,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            text = "v${scraper.version}",
                                                            color = CineColors.TextMuted,
                                                            fontSize = 11.sp
                                                        )
                                                    }
                                                    val meta = (scraper.supportedTypes + scraper.formats)
                                                        .joinToString(" • ")
                                                    if (meta.isNotBlank()) {
                                                        Text(
                                                            text = meta.uppercase(),
                                                            color = CineColors.SkyAccent,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                    if (scraper.description.isNotBlank()) {
                                                        Text(
                                                            text = scraper.description,
                                                            color = CineColors.TextSecondary,
                                                            fontSize = 11.sp,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                Switch(
                                                    checked = scraperEnabled,
                                                    onCheckedChange = {
                                                        viewModel.toggleScraperEnabled(scraper.id, it)
                                                    },
                                                    colors = SwitchDefaults.colors(
                                                        checkedTrackColor = CineColors.EmeraldBadge
                                                    )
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

            // 2. CATALOG ADDONS (OFFICIAL CINEMETA + CUSTOM STREMIO ADDONS)
            if (page == 2) item {
                SettingsSectionCard(
                    title = "Catalog Addons",
                    subtitle = "Provides movie & series posters, metadata, and episodes",
                    headerAction = {
                        Button(
                            onClick = { showAddCatalogDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.SkyAccent),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Add Addon", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                ) {
                    state.catalogAddons.forEachIndexed { index, addon ->
                        if (index > 0) {
                            HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 10.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.MovieFilter,
                                contentDescription = null,
                                tint = CineColors.SkyAccent,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = addon.name,
                                        color = CineColors.TextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    )
                                    if (addon.isOfficialDefault) {
                                        Spacer(Modifier.width(6.dp))
                                        BadgePill(text = "OFFICIAL", color = CineColors.EmeraldBadge)
                                    }
                                }
                                Text(
                                    text = "v${addon.version} • ${addon.catalogs.size} catalogs",
                                    color = CineColors.TextSecondary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = addon.manifestUrl,
                                    color = CineColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { viewModel.refreshCatalogAddon(addon.manifestUrl) }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = CineColors.TextSecondary)
                            }
                            Switch(
                                checked = addon.enabled,
                                onCheckedChange = { viewModel.toggleCatalogAddonEnabled(addon.manifestUrl, it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = CineColors.SkyAccent)
                            )
                            if (!addon.isOfficialDefault) {
                                IconButton(onClick = { viewModel.removeCatalogAddon(addon.manifestUrl) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", tint = CineColors.CoralAccent)
                                }
                            }
                        }
                    }
                }
            }

            // 3. VIDEO PLAYER & PLAYBACK PREFERENCES
            if (page == 3) item {
                SettingsSectionCard(
                    title = "Playback & Video Player",
                    subtitle = "Customize default stream selection and gesture behavior"
                ) {
                    SettingsClickRow(
                        title = "Preferred Quality",
                        value = state.settings.preferredQuality.label,
                        onClick = { showQualityDialog = true }
                    )
                    HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsClickRow(
                        title = "Preferred Audio Language",
                        value = state.settings.preferredAudio.label,
                        onClick = { showAudioDialog = true }
                    )
                    HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))

                    SettingsSwitchRow(
                        title = "Auto-Play Next Episode",
                        subtitle = "Automatically queue and start the next episode",
                        checked = state.settings.autoPlayNextEpisode,
                        onCheckedChange = viewModel::setAutoPlayNext
                    )
                    HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))

                    SettingsSwitchRow(
                        title = "Auto-Landscape Fullscreen",
                        subtitle = "Enter landscape mode when opening the video player",
                        checked = state.settings.autoLandscapePlayer,
                        onCheckedChange = viewModel::setAutoLandscape
                    )
                    HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))

                    Text(
                        text = "Seek Interval",
                        color = CineColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = state.settings.seekIntervalSeconds == sec,
                                onClick = { viewModel.setSeekInterval(sec) },
                                label = { Text("${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CineColors.Accent,
                                    selectedLabelColor = Color.White,
                                    containerColor = CineColors.SurfaceElevated,
                                    labelColor = CineColors.TextSecondary
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Default Aspect Ratio",
                        color = CineColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResizePreference.entries.forEach { mode ->
                            FilterChip(
                                selected = state.settings.defaultResizeMode == mode,
                                onClick = { viewModel.setDefaultResize(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CineColors.SkyAccent,
                                    selectedLabelColor = Color.Black,
                                    containerColor = CineColors.SurfaceElevated,
                                    labelColor = CineColors.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // 4. STORAGE & ABOUT
            if (page == 4) item {
                SettingsSectionCard(
                    title = "Storage & App Info",
                    subtitle = "Cache management and build details"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::clearPluginCache,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Clear Cache (${state.cacheSizeKb} KB)", fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = viewModel::clearHistory,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Clear History", fontSize = 12.sp, color = CineColors.CoralAccent)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "CineStream v${BuildConfig.VERSION_NAME} • ARM64-v8a Build",
                        color = CineColors.TextMuted,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    if (showAddProviderDialog) {
        AddUrlDialog(
            title = "Add Streaming Provider",
            subtitle = "Enter a provider repository manifest.json URL or a direct .js plugin URL",
            placeholder = "https://example.com/manifest.json",
            onDismiss = { showAddProviderDialog = false },
            onConfirm = { url ->
                showAddProviderDialog = false
                viewModel.addProviderManifest(url)
            }
        )
    }

    if (showAddCatalogDialog) {
        AddUrlDialog(
            title = "Add Stremio Catalog Addon",
            subtitle = "Enter an addon manifest URL (supports https:// and stremio:// links)",
            placeholder = "https://v3-cinemeta.strem.io/manifest.json",
            onDismiss = { showAddCatalogDialog = false },
            onConfirm = { url ->
                showAddCatalogDialog = false
                viewModel.addCatalogAddon(url)
            }
        )
    }

    if (showQualityDialog) {
        SingleChoiceDialog(
            title = "Preferred Quality",
            options = PreferredQuality.entries.map { it to it.label },
            selected = state.settings.preferredQuality,
            onSelect = {
                viewModel.setPreferredQuality(it)
                showQualityDialog = false
            },
            onDismiss = { showQualityDialog = false }
        )
    }

    if (showAudioDialog) {
        SingleChoiceDialog(
            title = "Preferred Audio Language",
            options = PreferredAudio.entries.map { it to it.label },
            selected = state.settings.preferredAudio,
            onSelect = {
                viewModel.setPreferredAudio(it)
                showAudioDialog = false
            },
            onDismiss = { showAudioDialog = false }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.DividerSubtle, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = CineColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    color = CineColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            if (headerAction != null) {
                Spacer(Modifier.width(8.dp))
                headerAction()
            }
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun SettingsClickRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = CineColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text(value, color = CineColors.SkyAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = CineColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = CineColors.TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = CineColors.Accent)
        )
    }
}

@Composable
private fun AddUrlDialog(
    title: String,
    subtitle: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CineColors.SurfaceDark,
        title = { Text(title, color = CineColors.TextPrimary) },
        text = {
            Column {
                Text(subtitle, color = CineColors.TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(placeholder, color = CineColors.TextMuted, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(input) },
                enabled = input.trim().isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
            ) {
                Text("Install")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = CineColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun <T> SingleChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CineColors.SurfaceDark,
        title = { Text(title, color = CineColors.TextPrimary) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelect(value) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = { onSelect(value) },
                            colors = RadioButtonDefaults.colors(selectedColor = CineColors.Accent)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(label, color = CineColors.TextPrimary, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = CineColors.TextSecondary)
            }
        }
    )
}
