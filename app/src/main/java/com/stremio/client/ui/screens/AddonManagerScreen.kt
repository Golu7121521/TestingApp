package com.stremio.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stremio.client.data.model.InstalledPluginRepo
import com.stremio.client.data.repository.TmdbSource
import com.stremio.client.ui.components.CinemaTopBar
import com.stremio.client.ui.components.MediaBadge
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.theme.OttColors
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun AddonManagerScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val homeState by viewModel.homeState.collectAsState()
    val pluginRepos by viewModel.pluginRepos.collectAsState()
    val status by viewModel.addonActionStatus.collectAsState()
    var urlInput by remember { mutableStateOf("") }

    val userAddons = homeState.addons.filter { it.manifestUrl != "${TmdbSource.BASE}/manifest.json" }

    Scaffold(
        containerColor = OttColors.BackgroundPrimary,
        topBar = { CinemaTopBar("Addons & Repos", onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(OttColors.BackgroundPrimary)
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "install_card") {
                val shape = RoundedCornerShape(18.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(OttColors.CardSurface)
                        .border(1.dp, OttColors.Divider, shape)
                        .padding(16.dp)
                ) {
                    SectionHeader(
                        title = "Install Addon or Repo",
                        subtitle = "Stremio manifests, JS scraper repos, and bundles"
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Manifest or Repo URL") },
                        placeholder = { Text("https://raw.githubusercontent.com/.../manifest.json") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OttColors.AccentPrimary,
                            unfocusedBorderColor = OttColors.Divider,
                            focusedLabelColor = OttColors.AccentSecondary,
                            unfocusedLabelColor = OttColors.TextSecondary,
                            focusedTextColor = OttColors.TextPrimary,
                            unfocusedTextColor = OttColors.TextPrimary,
                            cursorColor = OttColors.AccentPrimary,
                            focusedContainerColor = OttColors.BackgroundSecondary,
                            unfocusedContainerColor = OttColors.BackgroundSecondary
                        )
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            viewModel.addAddon(urlInput)
                            urlInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OttColors.AccentPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Install", fontWeight = FontWeight.Bold)
                    }

                    if (!status.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(OttColors.AccentContainer)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = status.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = OttColors.AccentSecondary
                            )
                        }
                    }
                }
            }

            item(key = "addons_header") {
                Spacer(Modifier.height(4.dp))
                SectionHeader("Installed Stremio Addons (${homeState.addons.size})")
            }

            items(userAddons, key = { it.manifestUrl }) { addon ->
                val shape = RoundedCornerShape(16.dp)
                var on by remember(addon.manifestUrl) { mutableStateOf(!viewModel.isDisabled(addon.manifestUrl)) }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(OttColors.CardSurface)
                        .border(1.dp, OttColors.Divider, shape)
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = addon.manifest.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = OttColors.TextPrimary,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            MediaBadge(text = "v${addon.manifest.version}")
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = addon.manifestUrl,
                            style = MaterialTheme.typography.bodySmall,
                            color = OttColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (addon.manifest.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = addon.manifest.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = OttColors.TextMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Switch(
                        checked = on,
                        onCheckedChange = {
                            on = it
                            viewModel.setAddonEnabled(addon.manifestUrl, it)
                        },
                        modifier = Modifier.scale(0.8f),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = OttColors.AccentPrimary,
                            uncheckedThumbColor = OttColors.TextSecondary,
                            uncheckedTrackColor = OttColors.BackgroundSecondary,
                            uncheckedBorderColor = OttColors.Divider
                        )
                    )
                    IconButton(onClick = { viewModel.removeAddon(addon.manifestUrl) }) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove addon",
                            tint = OttColors.Error
                        )
                    }
                }
            }

            if (pluginRepos.isNotEmpty()) {
                item(key = "repos_header") {
                    Spacer(Modifier.height(6.dp))
                    SectionHeader("Installed Scraper Repositories (${pluginRepos.size})")
                }

                items(pluginRepos, key = { it.repoUrl }) { repo ->
                    PluginRepoCard(
                        repo = repo,
                        onRemove = { viewModel.removePluginRepo(repo.repoUrl) },
                        onTogglePlugin = { pluginUrl, enabled ->
                            viewModel.togglePluginEnabled(repo.repoUrl, pluginUrl, enabled)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PluginRepoCard(
    repo: InstalledPluginRepo,
    onRemove: () -> Unit,
    onTogglePlugin: (pluginUrl: String, enabled: Boolean) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val enabledCount = repo.plugins.count { it.enabled }
    val jsCount = repo.plugins.count { it.isJsScraper }
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OttColors.CardSurface)
            .border(1.dp, OttColors.Divider, shape)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = repo.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = OttColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (jsCount > 0) {
                        "$enabledCount / $jsCount JS scrapers active"
                    } else {
                        "${repo.plugins.size} plugins • ${repo.linkedRepoUrls.size} sources"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = OttColors.AccentSecondary
                )
                Text(
                    text = repo.repoUrl,
                    style = MaterialTheme.typography.bodySmall,
                    color = OttColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = "Expand",
                    tint = OttColors.TextSecondary
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove repository",
                    tint = OttColors.Error
                )
            }
        }

        AnimatedVisibility(visible = expanded && repo.plugins.isNotEmpty()) {
            Column {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = OttColors.Divider, thickness = 0.75.dp)
                Spacer(Modifier.height(8.dp))
                repo.plugins.forEachIndexed { idx, plugin ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val metaTag = listOfNotNull(
                                plugin.tvTypes.takeIf { it.isNotEmpty() }?.joinToString("/"),
                                plugin.formats.takeIf { it.isNotEmpty() }?.joinToString(",")
                            ).joinToString(" • ")
                            Text(
                                text = plugin.name + if (plugin.version.isNotBlank()) " v${plugin.version}" else "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OttColors.TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (metaTag.isNotBlank()) {
                                Text(
                                    text = metaTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OttColors.AccentSecondary
                                )
                            }
                            if (plugin.description.isNotBlank()) {
                                Text(
                                    text = plugin.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OttColors.TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (plugin.isJsScraper) {
                            Switch(
                                checked = plugin.enabled,
                                onCheckedChange = { onTogglePlugin(plugin.url, it) },
                                modifier = Modifier.scale(0.8f),
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = OttColors.AccentPrimary,
                                    uncheckedThumbColor = OttColors.TextSecondary,
                                    uncheckedTrackColor = OttColors.BackgroundSecondary,
                                    uncheckedBorderColor = OttColors.Divider
                                )
                            )
                        }
                    }
                    if (idx < repo.plugins.lastIndex) {
                        HorizontalDivider(color = OttColors.Divider.copy(alpha = 0.6f), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}
