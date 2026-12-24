package com.stremio.client.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.stremio.client.BuildConfig
import com.stremio.client.ui.components.CinemaFilterPill
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.CardBackground
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
import com.stremio.client.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenAddons: () -> Unit
) {
    val savedServerUrl by viewModel.streamingServerUrl.collectAsState()
    val homeState by viewModel.homeState.collectAsState()
    val pluginRepos by viewModel.pluginRepos.collectAsState()
    var serverUrlInput by remember { mutableStateOf(savedServerUrl) }
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("prefs", 0) }
    var chosenLang by remember { mutableStateOf(prefs.getString("lang", "Hindi") ?: "Hindi") }

    LaunchedEffect(savedServerUrl) {
        if (serverUrlInput.isBlank() && savedServerUrl.isNotBlank()) {
            serverUrlInput = savedServerUrl
        }
    }

    LaunchedEffect(feedbackMessage) {
        if (!feedbackMessage.isNullOrBlank()) {
            delay(3500)
            feedbackMessage = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Screen Header
        Column {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = PrimaryText
            )
            Text(
                text = "Playback, addons, and streaming preferences",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
        }

        // Inline feedback banner
        AnimatedVisibility(
            visible = !feedbackMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PrimaryAccent.copy(alpha = 0.16f))
                    .border(1.dp, SecondaryAccent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = SecondaryAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = feedbackMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PrimaryText
                )
            }
        }

        // 1. Playback Preferences
        SettingsGroupCard(
            title = "Playback Preferences",
            icon = Icons.Default.Audiotrack
        ) {
            Text(
                text = "Preferred Audio Language",
                style = MaterialTheme.typography.titleSmall,
                color = PrimaryText
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Used automatically when selecting streams and audio tracks.",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Hindi", "English", "Tamil", "Telugu", "Multi").forEach { lang ->
                    CinemaFilterPill(
                        label = lang,
                        selected = chosenLang == lang,
                        onClick = {
                            chosenLang = lang
                            prefs.edit().putString("lang", lang).apply()
                            feedbackMessage = "Preferred audio language set to $lang."
                        }
                    )
                }
            }
        }

        // 2. Addons & Plugins
        SettingsGroupCard(
            title = "Plugins & Addons",
            icon = Icons.Default.Extension
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SecondaryBackground)
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenAddons)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manage Addons & Repositories",
                        style = MaterialTheme.typography.titleSmall,
                        color = PrimaryText
                    )
                    Spacer(Modifier.height(2.dp))
                    val repoCount = pluginRepos.size
                    val addonCount = homeState.addons.size
                    Text(
                        text = "$addonCount installed addon${if (addonCount == 1) "" else "s"}" +
                            if (repoCount > 0) " • $repoCount repo${if (repoCount == 1) "" else "s"}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryAccent
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SecondaryText
                )
            }
        }

        // 3. Streaming Server
        SettingsGroupCard(
            title = "Torrent Streaming Server",
            icon = Icons.Default.Dns
        ) {
            Text(
                text = "Optional Stremio streaming server URL (e.g. http://127.0.0.1:11470) for infoHash streams. Leave blank to stream with the built-in engine or external app.",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = serverUrlInput,
                onValueChange = { serverUrlInput = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Streaming Server URL") },
                placeholder = { Text("http://127.0.0.1:11470") },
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
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    viewModel.saveStreamingServerUrl(serverUrlInput)
                    feedbackMessage = "Streaming server URL saved."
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
                Text("Save Server URL", style = MaterialTheme.typography.labelLarge)
            }
        }

        // 4. Storage & Cache
        SettingsGroupCard(
            title = "Storage & Cache",
            icon = Icons.Default.CleaningServices
        ) {
            Text(
                text = "Clear cached movie posters, backdrops, and temporary app files.",
                style = MaterialTheme.typography.bodySmall,
                color = SecondaryText
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    viewModel.clearAppCache()
                    feedbackMessage = "Image and app cache cleared."
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderColor),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SecondaryBackground,
                    contentColor = PrimaryText
                )
            ) {
                Text("Clear Cache", style = MaterialTheme.typography.labelLarge)
            }
        }

        // 5. About App
        SettingsGroupCard(
            title = "About App",
            icon = Icons.Default.Info
        ) {
            AboutInfoRow("Application", "Stremio Client")
            HorizontalDivider(
                color = BorderColor.copy(alpha = 0.7f),
                modifier = Modifier.padding(vertical = 10.dp)
            )
            AboutInfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardBackground)
            .border(1.dp, BorderColor, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PrimaryAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SecondaryAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText
            )
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = PrimaryText
        )
    }
}
