package com.cinestream.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cinestream.app.BuildConfig
import com.cinestream.app.data.model.PreferredAudio
import com.cinestream.app.data.model.PreferredQuality
import com.cinestream.app.data.model.ResizePreference
import com.cinestream.app.ui.components.ScreenTitle
import com.cinestream.app.ui.theme.CineColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(viewModel: SettingsViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    var showAddProviderDialog by remember { mutableStateOf(false) }
    var showAddCatalogDialog by remember { mutableStateOf(false) }
    var showQualityDialog by remember { mutableStateOf(false) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var confirmClearDownloads by remember { mutableStateOf(false) }
    var confirmClearHistory by remember { mutableStateOf(false) }
    var expandedManifestUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val activeScrapers = remember(state.providerManifests, state.settings.disabledScraperIds) {
        state.providerManifests.filter { it.enabled }.sumOf { m ->
            m.scrapers.count { it.enabled && it.id !in state.settings.disabledScraperIds }
        }
    }
    val activeStreamAddons = remember(state.streamAddons) {
        state.streamAddons.count { it.enabled }
    }
    val activeCatalogs = remember(state.catalogAddons) {
        state.catalogAddons.count { it.enabled }
    }

    Scaffold(
        containerColor = CineColors.ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "settings_header") {
                ScreenTitle(
                    text = "Settings",
                    subtitle = "Sources, playback preferences & offline vault"
                )

                // Overview Stats Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF1A1120),
                                    CineColors.SurfaceDark,
                                    Color(0xFF0E182A)
                                )
                            )
                        )
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SettingsStatPill(
                            icon = Icons.Rounded.Extension,
                            value = "${activeScrapers + activeStreamAddons}",
                            label = "Sources",
                            tint = CineColors.AccentBright,
                            modifier = Modifier.weight(1f)
                        )
                        Box(Modifier.width(1.dp).height(34.dp).background(CineColors.GlassBorder))
                        SettingsStatPill(
                            icon = Icons.Rounded.MovieFilter,
                            value = "$activeCatalogs",
                            label = "Catalogs",
                            tint = CineColors.SkyAccent,
                            modifier = Modifier.weight(1f)
                        )
                        Box(Modifier.width(1.dp).height(34.dp).background(CineColors.GlassBorder))
                        SettingsStatPill(
                            icon = Icons.Rounded.DownloadDone,
                            value = formatStorageSize(state.downloadsSizeBytes),
                            label = "Offline",
                            tint = CineColors.EmeraldBadge,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Segmented Settings Category Switcher
            item(key = "settings_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineColors.SurfaceDark)
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Sources", "Catalogs", "Playback", "Storage").forEachIndexed { idx, label ->
                        val active = selectedSection == idx
                        val bg by animateColorAsState(
                            targetValue = if (active) CineColors.Accent else Color.Transparent,
                            label = "setTabBg"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bg)
                                .clickable { selectedSection = idx }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color.White else CineColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (state.isBusy) {
                    LinearProgressIndicator(
                        color = CineColors.AccentBright,
                        trackColor = CineColors.SurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                    )
                }
            }

            when (selectedSection) {
                0 -> {
                    item(key = "stream_addons_section") {
                        SettingsSectionCard(
                            title = "Stremio Stream Addons",
                            subtitle = "Direct HTTP, HLS & P2P torrent stream providers",
                            icon = Icons.Rounded.CloudQueue,
                            iconTint = CineColors.SkyAccent,
                            headerAction = {
                                Button(
                                    onClick = { showAddProviderDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.SkyAccent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        ) {
                            state.streamAddons.forEachIndexed { index, addon ->
                                if (index > 0) {
                                    HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 10.dp))
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = addon.name,
                                                color = CineColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp
                                            )
                                            if (addon.isDefault) {
                                                Spacer(Modifier.width(6.dp))
                                                BadgePill(text = "DEFAULT", color = CineColors.SkyAccent)
                                            }
                                        }
                                        Text(
                                            text = "v${addon.version} • ${addon.types.joinToString(", ")}",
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
                                    IconButton(onClick = { viewModel.refreshStreamAddon(addon.manifestUrl) }) {
                                        Icon(Icons.Rounded.Refresh, "Refresh", tint = CineColors.TextSecondary)
                                    }
                                    Switch(
                                        checked = addon.enabled,
                                        onCheckedChange = { viewModel.toggleStreamAddonEnabled(addon.manifestUrl, it) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = CineColors.SkyAccent)
                                    )
                                    if (!addon.isDefault) {
                                        IconButton(onClick = { viewModel.removeStreamAddon(addon.manifestUrl) }) {
                                            Icon(Icons.Rounded.DeleteOutline, "Remove", tint = CineColors.CoralAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "sources_section") {
                    SettingsSectionCard(
                        title = "JS Streaming Plugins & Providers",
                        subtitle = "Install manifest.json packs or direct .js scrapers",
                        icon = Icons.Rounded.Extension,
                        iconTint = CineColors.AccentBright,
                        headerAction = {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = viewModel::refreshAllProviderManifests) {
                                    Icon(Icons.Rounded.Refresh, "Refresh Providers", tint = CineColors.SkyAccent)
                                }
                                Button(
                                    onClick = { showAddProviderDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            expandedManifestUrl = if (isExpanded) null else manifest.manifestUrl
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = manifest.name,
                                                color = CineColors.TextPrimary,
                                                fontWeight = FontWeight.Bold,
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
                                            Icon(Icons.Rounded.DeleteOutline, "Remove", tint = CineColors.CoralAccent)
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
                                                text = "No scrapers loaded yet. Tap Refresh above to sync.",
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
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(CineColors.SurfaceElevated)
                                                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                                        .padding(horizontal = 12.dp, vertical = 9.dp),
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
                }

                1 -> item(key = "catalogs_section") {
                    SettingsSectionCard(
                        title = "Catalog Addons",
                        subtitle = "Provides posters, ratings & episode metadata",
                        icon = Icons.Rounded.MovieFilter,
                        iconTint = CineColors.SkyAccent,
                        headerAction = {
                            Button(
                                onClick = { showAddCatalogDialog = true },
                                colors = ButtonDefaults.buttonColors(containerColor = CineColors.SkyAccent),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = addon.name,
                                            color = CineColors.TextPrimary,
                                            fontWeight = FontWeight.Bold,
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
                                    Icon(Icons.Rounded.Refresh, "Refresh", tint = CineColors.TextSecondary)
                                }
                                Switch(
                                    checked = addon.enabled,
                                    onCheckedChange = { viewModel.toggleCatalogAddonEnabled(addon.manifestUrl, it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = CineColors.SkyAccent)
                                )
                                if (!addon.isOfficialDefault) {
                                    IconButton(onClick = { viewModel.removeCatalogAddon(addon.manifestUrl) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Remove", tint = CineColors.CoralAccent)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> item(key = "playback_section") {
                    SettingsSectionCard(
                        title = "Player & Playback",
                        subtitle = "Stream ranking, subtitles & gesture defaults",
                        icon = Icons.Rounded.PlayCircle,
                        iconTint = CineColors.GoldBadge
                    ) {
                        SettingsClickRow(
                            icon = Icons.Rounded.HighQuality,
                            title = "Preferred Quality",
                            value = state.settings.preferredQuality.label,
                            onClick = { showQualityDialog = true }
                        )
                        HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsClickRow(
                            icon = Icons.Rounded.Audiotrack,
                            title = "Preferred Audio Language",
                            value = state.settings.preferredAudio.label,
                            onClick = { showAudioDialog = true }
                        )
                        HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))

                        SettingsSwitchRow(
                            icon = Icons.Rounded.SkipNext,
                            title = "Auto-Play Next Episode",
                            subtitle = "Automatically queue the next episode with countdown",
                            checked = state.settings.autoPlayNextEpisode,
                            onCheckedChange = viewModel::setAutoPlayNext
                        )
                        HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 8.dp))

                        SettingsSwitchRow(
                            icon = Icons.Rounded.ScreenRotation,
                            title = "Auto-Landscape Fullscreen",
                            subtitle = "Start the video player in landscape mode",
                            checked = state.settings.autoLandscapePlayer,
                            onCheckedChange = viewModel::setAutoLandscape
                        )
                        HorizontalDivider(color = CineColors.DividerSubtle, modifier = Modifier.padding(vertical = 10.dp))

                        Text(
                            text = "Double-Tap Seek Interval",
                            color = CineColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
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

                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Default Video Aspect Ratio",
                            color = CineColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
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

                else -> {
                    item(key = "storage_section") {
                        SettingsSectionCard(
                            title = "In-App Vault & Storage",
                            subtitle = "All downloads are stored privately inside CineStream",
                            icon = Icons.Rounded.Storage,
                            iconTint = CineColors.EmeraldBadge
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineColors.SurfaceElevated)
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Offline Media Vault", color = CineColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("${state.downloadsCount} saved item(s)", color = CineColors.TextSecondary, fontSize = 12.sp)
                                }
                                Text(
                                    text = formatStorageSize(state.downloadsSizeBytes),
                                    color = CineColors.EmeraldBadge,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineColors.SurfaceElevated)
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Plugin Script Cache", color = CineColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    Text("Cached provider scripts", color = CineColors.TextSecondary, fontSize = 12.sp)
                                }
                                Text(
                                    text = "${state.cacheSizeKb} KB",
                                    color = CineColors.SkyAccent,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::clearPluginCache,
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Clear Cache", fontSize = 12.sp)
                                }
                                OutlinedButton(
                                    onClick = { confirmClearHistory = true },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Clear History", fontSize = 12.sp, color = CineColors.GoldBadge)
                                }
                            }

                            if (state.downloadsCount > 0) {
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = { confirmClearDownloads = true },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent.copy(alpha = 0.2f))
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, null, tint = CineColors.CoralAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Delete All Offline Downloads", color = CineColors.CoralAccent, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    item(key = "about_section") {
                        SettingsSectionCard(
                            title = "About CineStream",
                            subtitle = "Theater-grade streaming & offline engine",
                            icon = Icons.Rounded.Info,
                            iconTint = CineColors.SkyAccent
                        ) {
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} • ARM64-v8a Build",
                                color = CineColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Powered by Media3 ExoPlayer, internal CacheDataSource offline vault, QuickJS provider runtime, libtorrent4j ARM64 P2P engine, Nuvio Catalog Addon, and Stremio stream addons.",
                                color = CineColors.TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddProviderDialog) {
        AddUrlDialog(
            title = "Add Streaming Source",
            subtitle = "Enter a Stremio stream addon manifest.json, a JS provider pack manifest.json, or a direct .js plugin URL",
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
            placeholder = "https://catalog.nuvio.tv/manifest.json",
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

    if (confirmClearDownloads) {
        AlertDialog(
            onDismissRequest = { confirmClearDownloads = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Delete All Offline Downloads?", color = CineColors.TextPrimary) },
            text = {
                Text("This permanently deletes all movies and episodes stored inside CineStream.", color = CineColors.TextSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllDownloads()
                        confirmClearDownloads = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearDownloads = false }) {
                    Text("Cancel", color = CineColors.TextSecondary)
                }
            }
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Clear Watch History?", color = CineColors.TextPrimary) },
            text = {
                Text("This clears your playback resume positions.", color = CineColors.TextSecondary)
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearHistory()
                        confirmClearHistory = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearHistory = false }) {
                    Text("Cancel", color = CineColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsStatPill(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, color = CineColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = CineColors.TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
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
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = CineColors.TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, color = CineColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Text(value, color = CineColors.SkyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.ChevronRight, null, tint = CineColors.TextMuted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = CineColors.TextSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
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

private fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / 1_048_576.0
    return if (mb >= 1024.0) "%.1f GB".format(mb / 1024.0) else "%.0f MB".format(mb)
}
