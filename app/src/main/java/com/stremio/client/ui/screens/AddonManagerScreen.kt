package com.stremio.client.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.stremio.client.data.model.InstalledPluginRepo
import com.stremio.client.ui.components.CinemaTopBar
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.CardBackground
import com.stremio.client.ui.theme.ErrorRed
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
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

    Scaffold(
        containerColor = MainBackground,
        topBar = { CinemaTopBar(title = "Addons & Repos", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MainBackground)
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "install_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardBackground)
                        .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
                        .padding(16.dp)
                ) {
                    SectionHeader("Install Addon or Scraper Repo")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Supports Stremio manifests, GitHub JS scraper repos (Community-Providers), and multi-addon bundles.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Manifest or Repo URL") },
                        placeholder = { Text("https://raw.githubusercontent.com/.../manifest.json") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryAccent,
                            unfocusedBorderColor = BorderColor,
                            focusedContainerColor = SecondaryBackground,
                            unfocusedContainerColor = SecondaryBackground,
                            focusedLabelColor = SecondaryAccent,
                            unfocusedLabelColor = SecondaryText,
                            focusedTextColor = PrimaryText,
                            unfocusedTextColor = PrimaryText,
                            cursorColor = SecondaryAccent
                        )
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            viewModel.addAddon(urlInput)
                            urlInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryAccent,
                            contentColor = PrimaryText
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Install", style = MaterialTheme.typography.labelLarge)
                    }

                    if (!status.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryAccent.copy(alpha = 0.14f))
                                .border(1.dp, SecondaryAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = status.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = PrimaryText
                            )
                        }
                    }
                }
            }

            item(key = "installed_addons_header") {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeader("Installed Stremio Addons (${homeState.addons.size})")
            }

            items(homeState.addons, key = { it.manifestUrl }) { addon ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CardBackground),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(PrimaryAccent.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Extension,
                                contentDescription = null,
                                tint = SecondaryAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${addon.manifest.name} (v${addon.manifest.version})",
                                style = MaterialTheme.typography.titleSmall,
                                color = PrimaryText
                            )
                            Text(
                                text = addon.manifestUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (addon.manifest.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = addon.manifest.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryText.copy(alpha = 0.9f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.removeAddon(addon.manifestUrl) }) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remove addon",
                                tint = ErrorRed
                            )
                        }
                    }
                }
            }

            if (pluginRepos.isNotEmpty()) {
                item(key = "repos_header") {
                    Spacer(modifier = Modifier.height(6.dp))
                    HorizontalDivider(color = BorderColor)
                    Spacer(modifier = Modifier.height(10.dp))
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, BorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                        color = PrimaryText
                    )
                    Text(
                        text = if (jsCount > 0) {
                            "$enabledCount / $jsCount JS scrapers active"
                        } else {
                            "${repo.plugins.size} plugins • ${repo.linkedRepoUrls.size} sources"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryAccent
                    )
                    Text(
                        text = repo.repoUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expand",
                        tint = SecondaryText
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remove repository",
                        tint = ErrorRed
                    )
                }
            }

            if (expanded && repo.plugins.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = BorderColor)
                Spacer(modifier = Modifier.height(8.dp))
                repo.plugins.forEach { plugin ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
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
                                fontWeight = FontWeight.Medium,
                                color = PrimaryText
                            )
                            if (metaTag.isNotBlank()) {
                                Text(
                                    text = metaTag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryAccent
                                )
                            }
                            if (plugin.description.isNotBlank()) {
                                Text(
                                    text = plugin.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (plugin.isJsScraper) {
                            Switch(
                                checked = plugin.enabled,
                                onCheckedChange = { onTogglePlugin(plugin.url, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = PrimaryText,
                                    checkedTrackColor = PrimaryAccent,
                                    uncheckedThumbColor = SecondaryText,
                                    uncheckedTrackColor = SecondaryBackground,
                                    uncheckedBorderColor = BorderColor
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
