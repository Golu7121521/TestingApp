package com.stremio.client.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stremio.client.BuildConfig
import com.stremio.client.R
import com.stremio.client.ui.theme.OttColors
import com.stremio.client.ui.viewmodel.MainViewModel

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
    var chosenLang by remember { mutableStateOf(prefs.getString("lang", "Hindi")) }

    LaunchedEffect(savedServerUrl) {
        if (serverUrlInput.isBlank() && savedServerUrl.isNotBlank()) {
            serverUrlInput = savedServerUrl
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OttColors.BackgroundPrimary)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                color = OttColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Playback preferences, addons, and storage",
                style = MaterialTheme.typography.bodySmall,
                color = OttColors.TextSecondary
            )
        }

        if (!feedbackMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(OttColors.AccentContainer)
                    .border(1.dp, OttColors.AccentPrimary.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = OttColors.AccentSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = feedbackMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OttColors.TextPrimary
                )
            }
        }

        // Group 1: Playback Preferences (Preferred Audio Language)
        SettingsGroupCard(
            title = "Playback Preferences",
            subtitle = "Preferred audio language for automatic stream selection",
            icon = Icons.Rounded.Language
        ) {
            val languages = listOf("Hindi", "English", "Tamil", "Telugu", "Multi")
            languages.forEachIndexed { index, lang ->
                val selected = chosenLang == lang
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            chosenLang = lang
                            prefs.edit().putString("lang", lang).apply()
                            feedbackMessage = "Preferred audio language set to $lang."
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = OttColors.AccentPrimary,
                            unselectedColor = OttColors.TextSecondary
                        )
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = lang,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (selected) OttColors.TextPrimary else OttColors.TextSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
                if (index < languages.lastIndex) {
                    HorizontalDivider(
                        color = OttColors.Divider,
                        thickness = 0.75.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }

        // Group 2: Plugins and Addons
        SettingsGroupCard(
            title = "Plugins & Addons",
            subtitle = "Manage catalog providers and JS scraper repositories",
            icon = Icons.Rounded.Extension
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenAddons)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manage plugins and addons",
                        style = MaterialTheme.typography.titleSmall,
                        color = OttColors.TextPrimary
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${homeState.addons.size} active addons • ${pluginRepos.size} scraper repos",
                        style = MaterialTheme.typography.bodySmall,
                        color = OttColors.TextSecondary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open addons",
                    tint = OttColors.AccentSecondary
                )
            }
        }

        // Group 3: Torrent Streaming Server
        SettingsGroupCard(
            title = "Torrent Streaming Server",
            subtitle = "Optional external Stremio server for infoHash streams",
            icon = Icons.Rounded.Dns
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Enter a Stremio streaming server URL (e.g. http://127.0.0.1:11470) to route Torrentio infoHash streams through it, or leave blank to use built-in playback.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OttColors.TextSecondary
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = serverUrlInput,
                    onValueChange = { serverUrlInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Streaming Server URL") },
                    placeholder = { Text("http://127.0.0.1:11470") },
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
                        viewModel.saveStreamingServerUrl(serverUrlInput)
                        feedbackMessage = "Streaming server URL saved."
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
                    Text("Save Streaming Server", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Group 4: Storage & Cache
        SettingsGroupCard(
            title = "Storage & Cache",
            subtitle = "Free up temporary image and network cache",
            icon = Icons.Rounded.CleaningServices
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                OutlinedButton(
                    onClick = {
                        viewModel.clearAppCache()
                        feedbackMessage = "Image and app cache cleared."
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OttColors.BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = OttColors.BackgroundSecondary,
                        contentColor = OttColors.TextPrimary
                    )
                ) {
                    Text("Clear App Cache", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Group 5: About App
        SettingsGroupCard(
            title = "About",
            subtitle = null,
            icon = Icons.Rounded.Info
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OttColors.TextPrimary,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelMedium,
                    color = OttColors.AccentSecondary
                )
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OttColors.CardSurface)
            .border(1.dp, OttColors.Divider, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(OttColors.AccentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = OttColors.AccentSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = OttColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = OttColors.TextSecondary
                    )
                }
            }
        }
        HorizontalDivider(color = OttColors.Divider, thickness = 0.75.dp)
        content()
    }
}
