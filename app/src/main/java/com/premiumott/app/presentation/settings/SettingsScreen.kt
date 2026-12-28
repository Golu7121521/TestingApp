package com.premiumott.app.presentation.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumott.app.BuildConfig
import com.premiumott.app.R
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSecondaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

private enum class InfoDialogType { NONE, ABOUT, PRIVACY, LICENSES }

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAddons: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var activeDialog by remember { mutableStateOf(InfoDialogType.NONE) }

    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
    val qualities = listOf("Auto", "2160p", "1080p", "720p")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = OttTextPrimary
            )
            Spacer(Modifier.height(6.dp))
        }

        // Addons
        item { SettingsCategoryHeader(stringResource(R.string.settings_section_addons)) }
        item {
            SettingsRow(
                icon = Icons.Rounded.Extension,
                title = stringResource(R.string.settings_manage_addons),
                subtitle = stringResource(R.string.settings_manage_addons_desc),
                onClick = onOpenAddons
            )
        }

        // Appearance & Language
        item { SettingsCategoryHeader(stringResource(R.string.settings_section_appearance)) }
        item {
            SettingsToggleRow(
                icon = Icons.Rounded.Palette,
                title = stringResource(R.string.settings_theme),
                subtitle = stringResource(if (settings.amoledTheme) R.string.settings_theme_amoled else R.string.settings_theme_dark),
                checked = settings.amoledTheme,
                onCheckedChange = viewModel::setAmoledTheme
            )
        }
        item {
            SettingsRow(
                icon = Icons.Rounded.Language,
                title = stringResource(R.string.settings_language),
                subtitle = stringResource(R.string.settings_language_english),
                onClick = {}
            )
        }

        // Playback
        item { SettingsCategoryHeader(stringResource(R.string.settings_section_playback)) }
        item {
            SettingsRow(
                icon = Icons.Rounded.Speed,
                title = stringResource(R.string.settings_default_speed),
                subtitle = "${settings.defaultPlaybackSpeed}x",
                onClick = {
                    val next = speeds[(speeds.indexOf(settings.defaultPlaybackSpeed) + 1) % speeds.size]
                    viewModel.setDefaultSpeed(next)
                }
            )
        }
        item {
            SettingsRow(
                icon = Icons.Rounded.HighQuality,
                title = stringResource(R.string.settings_preferred_quality),
                subtitle = settings.preferredQuality,
                onClick = {
                    val next = qualities[(qualities.indexOf(settings.preferredQuality) + 1) % qualities.size]
                    viewModel.setPreferredQuality(next)
                }
            )
        }

        // Storage & Privacy
        item { SettingsCategoryHeader(stringResource(R.string.settings_section_storage)) }
        item {
            SettingsRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.settings_clear_search),
                subtitle = stringResource(R.string.settings_clear_search_desc),
                onClick = {
                    viewModel.clearSearchHistory()
                    Toast.makeText(context, R.string.settings_cleared_toast, Toast.LENGTH_SHORT).show()
                }
            )
        }
        item {
            SettingsRow(
                icon = Icons.Rounded.CleaningServices,
                title = stringResource(R.string.settings_clear_cache),
                subtitle = stringResource(R.string.settings_clear_cache_desc),
                onClick = {
                    viewModel.clearCache(context)
                    Toast.makeText(context, R.string.settings_cleared_toast, Toast.LENGTH_SHORT).show()
                }
            )
        }

        // About & Legal
        item { SettingsCategoryHeader(stringResource(R.string.settings_section_about)) }
        item {
            SettingsRow(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_about),
                subtitle = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                onClick = { activeDialog = InfoDialogType.ABOUT }
            )
        }
        item {
            SettingsRow(
                icon = Icons.Rounded.PrivacyTip,
                title = stringResource(R.string.settings_privacy),
                subtitle = null,
                onClick = { activeDialog = InfoDialogType.PRIVACY }
            )
        }
        item {
            SettingsRow(
                icon = Icons.Rounded.Description,
                title = stringResource(R.string.settings_licenses),
                subtitle = null,
                onClick = { activeDialog = InfoDialogType.LICENSES }
            )
        }
    }

    if (activeDialog != InfoDialogType.NONE) {
        val (titleRes, bodyRes) = when (activeDialog) {
            InfoDialogType.ABOUT -> R.string.settings_about to R.string.settings_about_body
            InfoDialogType.PRIVACY -> R.string.settings_privacy to R.string.settings_privacy_body
            InfoDialogType.LICENSES -> R.string.settings_licenses to R.string.settings_licenses_body
            InfoDialogType.NONE -> R.string.settings_about to R.string.settings_about_body
        }
        AlertDialog(
            onDismissRequest = { activeDialog = InfoDialogType.NONE },
            containerColor = OttSurface,
            title = { Text(stringResource(titleRes), color = OttTextPrimary) },
            text = { Text(stringResource(bodyRes), color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                TextButton(onClick = { activeDialog = InfoDialogType.NONE }) {
                    Text(stringResource(R.string.details_close), color = OttPrimaryAccent)
                }
            }
        )
    }
}

@Composable
private fun SettingsCategoryHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = OttSecondaryAccent,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Surface(
        color = OttSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = OttPrimaryAccent)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = OttTextPrimary)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OttTextSecondary)
                }
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = OttTextSecondary)
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        color = OttSurface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = OttPrimaryAccent)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = OttTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = OttTextSecondary)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(checkedThumbColor = OttTextPrimary, checkedTrackColor = OttPrimaryAccent)
            )
        }
    }
}
