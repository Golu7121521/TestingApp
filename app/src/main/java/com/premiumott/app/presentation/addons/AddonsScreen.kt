package com.premiumott.app.presentation.addons

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumott.app.R
import com.premiumott.app.domain.model.InstalledAddon
import com.premiumott.app.presentation.components.StatePlaceholder
import com.premiumott.app.presentation.theme.OttDivider
import com.premiumott.app.presentation.theme.OttError
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSecondaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddonsScreen(
    viewModel: AddonsViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var inspectedAddon by remember { mutableStateOf<InstalledAddon?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.clearMessages()
                    showAddDialog = true
                },
                containerColor = OttPrimaryAccent,
                contentColor = OttTextPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.addons_add_button))
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.player_back),
                        tint = OttTextPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.addons_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = OttTextPrimary
                )
            }

            if (uiState.errorMessage != null) {
                Surface(
                    color = OttError.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = uiState.errorMessage.orEmpty(),
                        color = OttError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (uiState.addons.isEmpty()) {
                StatePlaceholder(
                    icon = Icons.Rounded.Extension,
                    title = stringResource(R.string.addons_title),
                    subtitle = stringResource(R.string.addons_empty)
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.addons, key = { it.manifestUrl }) { addon ->
                        Surface(
                            color = OttSurface,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, OttDivider, RoundedCornerShape(16.dp))
                                .clickable { inspectedAddon = addon }
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = addon.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = OttTextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Surface(
                                                color = OttSurfaceSecondary,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.addons_version, addon.version),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = OttSecondaryAccent,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (addon.description.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = addon.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = OttTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = addon.isEnabled,
                                        onCheckedChange = { viewModel.toggleEnabled(addon.manifestUrl, it) },
                                        colors = SwitchDefaults.colors(checkedThumbColor = OttTextPrimary, checkedTrackColor = OttPrimaryAccent)
                                    )
                                }

                                if (addon.resources.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        addon.resources.forEach { res ->
                                            Surface(
                                                color = OttPrimaryAccent.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = res.uppercase(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = OttPrimaryAccent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(onClick = { viewModel.refreshAddon(addon.manifestUrl) }) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = OttTextSecondary)
                                    }
                                    IconButton(onClick = { viewModel.removeAddon(addon.manifestUrl) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.addons_remove),
                                            tint = OttError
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

    if (showAddDialog) {
        var urlInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { if (!uiState.isInstalling) showAddDialog = false },
            containerColor = OttSurface,
            title = { Text(stringResource(R.string.addons_add_button), color = OttTextPrimary) },
            text = {
                Column {
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(stringResource(R.string.addons_url_label)) },
                        placeholder = { Text(stringResource(R.string.addons_url_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (uiState.isInstalling) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                color = OttPrimaryAccent,
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.addons_installing), color = OttTextSecondary)
                        }
                    }
                    if (uiState.errorMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(uiState.errorMessage.orEmpty(), color = OttError, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isInstalling && urlInput.isNotBlank(),
                    onClick = {
                        viewModel.installAddon(urlInput) { showAddDialog = false }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = OttPrimaryAccent)
                ) {
                    Text(stringResource(R.string.addons_install))
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !uiState.isInstalling,
                    onClick = { showAddDialog = false }
                ) {
                    Text(stringResource(R.string.addons_cancel), color = OttTextSecondary)
                }
            }
        )
    }

    inspectedAddon?.let { addon ->
        AlertDialog(
            onDismissRequest = { inspectedAddon = null },
            containerColor = OttSurface,
            title = { Text(addon.name, color = OttTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ID: ${addon.addonId}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Version: ${addon.version}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Resources: ${addon.resources.joinToString(", ").ifBlank { "None" }}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Types: ${addon.types.joinToString(", ").ifBlank { "None" }}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Catalogs: ${addon.catalogCount}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Manifest URL: ${addon.manifestUrl}", color = OttTextSecondary, style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectedAddon = null }) {
                    Text(stringResource(R.string.details_close), color = OttPrimaryAccent)
                }
            }
        )
    }
}
