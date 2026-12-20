package com.premiumnotes.app.ui.screens

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.premiumnotes.app.BuildConfig
import com.premiumnotes.app.R
import com.premiumnotes.app.domain.model.ThemeMode
import com.premiumnotes.app.utilities.ReminderScheduler
import com.premiumnotes.app.viewmodels.NotesViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(nav: NavHostController, vm: NotesViewModel = viewModel()) {
    val theme by vm.themeMode.collectAsStateWithLifecycle()
    val notifications by vm.notificationsEnabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val exactAllowed = ReminderScheduler.canScheduleExact(context)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            SectionTitle(R.string.settings_section_appearance)
            ThemeOption(R.string.settings_theme_system, theme == ThemeMode.SYSTEM) { vm.setThemeMode(ThemeMode.SYSTEM) }
            ThemeOption(R.string.settings_theme_light, theme == ThemeMode.LIGHT) { vm.setThemeMode(ThemeMode.LIGHT) }
            ThemeOption(R.string.settings_theme_dark, theme == ThemeMode.DARK) { vm.setThemeMode(ThemeMode.DARK) }

            SectionTitle(R.string.settings_section_notifications)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_reminders), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.settings_reminders_summary),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = notifications, onCheckedChange = { vm.setNotificationsEnabled(it) })
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(stringResource(R.string.settings_exact_alarms), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(
                            if (exactAllowed) R.string.settings_exact_alarms_granted
                            else R.string.settings_exact_alarms_denied
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!exactAllowed) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                            },
                            modifier = Modifier.padding(top = 8.dp)
                        ) { Text(stringResource(R.string.permission_open_settings)) }
                    }
                }
            }

            SectionTitle(R.string.settings_section_backup)
            Text(
                text = stringResource(R.string.settings_backup_export_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = {
                    vm.exportNotes { text ->
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(
                            Intent.createChooser(send, context.getString(R.string.share_chooser_title))
                        )
                    }
                },
                modifier = Modifier.padding(top = 8.dp)
            ) { Text(stringResource(R.string.settings_backup_export)) }

            SectionTitle(R.string.settings_section_about)
            Text(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SectionTitle(textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp)
    )
}

@Composable
private fun ThemeOption(labelRes: Int, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(stringResource(labelRes), modifier = Modifier.padding(start = 8.dp))
    }
}
