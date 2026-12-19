package com.netpulse.speedtest.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.netpulse.speedtest.R
import com.netpulse.speedtest.ui.components.CustomNavigationDrawer
import com.netpulse.speedtest.ui.components.CustomTopBar
import com.netpulse.speedtest.ui.components.NetPulseCustomDialog
import com.netpulse.speedtest.ui.components.NetPulseVectorIcon
import com.netpulse.speedtest.ui.screens.AboutScreen
import com.netpulse.speedtest.ui.screens.HistoryScreen
import com.netpulse.speedtest.ui.screens.HomeScreen
import com.netpulse.speedtest.ui.screens.PrivacyPolicyScreen
import com.netpulse.speedtest.ui.screens.SettingsScreen
import com.netpulse.speedtest.ui.screens.TestDetailsScreen
import com.netpulse.speedtest.ui.theme.NetPulseTheme
import com.netpulse.speedtest.ui.theme.NetPulseThemeRoot
import com.netpulse.speedtest.viewmodel.AppScreen
import com.netpulse.speedtest.viewmodel.MainViewModel

@Composable
fun NetPulseApp(viewModel: MainViewModel) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val isDrawerOpen by viewModel.isDrawerOpen.collectAsStateWithLifecycle()
    val speedTestState by viewModel.speedTestState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val selectedTest by viewModel.selectedTest.collectAsStateWithLifecycle()
    val networkSnapshot by viewModel.networkSnapshot.collectAsStateWithLifecycle()
    val dialogState by viewModel.dialogState.collectAsStateWithLifecycle()

    BackHandler(enabled = isDrawerOpen || currentScreen != AppScreen.HOME) {
        viewModel.handleBackPress()
    }

    NetPulseThemeRoot(themeMode = themeMode) {
        val colors = NetPulseTheme.colors
        val motion = NetPulseTheme.motion

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.backgroundGradient)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CustomTopBar(
                    title = currentScreen.title,
                    onMenuClick = viewModel::openDrawer,
                    trailingContent = if (currentScreen == AppScreen.HISTORY && history.isNotEmpty()) {
                        {
                            val clearInteraction = remember { MutableInteractionSource() }
                            val shape = RoundedCornerShape(14.dp)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(shape)
                                    .background(colors.surface)
                                    .border(1.dp, colors.error.copy(alpha = 0.4f), shape)
                                    .clickable(
                                        interactionSource = clearInteraction,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = viewModel::requestClearHistory
                                    )
                            ) {
                                NetPulseVectorIcon(
                                    resId = R.drawable.ic_trash,
                                    contentDescription = "Clear History",
                                    tint = colors.error,
                                    size = 20.dp
                                )
                            }
                        }
                    } else {
                        null
                    }
                )

                Crossfade(
                    targetState = currentScreen,
                    animationSpec = tween(durationMillis = motion.duration(220)),
                    label = "screenCrossfade",
                    modifier = Modifier.weight(1f)
                ) { screen ->
                    when (screen) {
                        AppScreen.HOME -> HomeScreen(
                            uiState = speedTestState,
                            networkSnapshot = networkSnapshot,
                            onStartTest = viewModel::startSpeedTest,
                            onViewDetails = viewModel::openTestDetails
                        )

                        AppScreen.HISTORY -> HistoryScreen(
                            history = history,
                            onSelectResult = viewModel::openTestDetails,
                            onRunNewTest = { viewModel.navigateTo(AppScreen.HOME) }
                        )

                        AppScreen.DETAILS -> TestDetailsScreen(
                            result = selectedTest ?: history.firstOrNull(),
                            onRunNewTest = { viewModel.navigateTo(AppScreen.HOME) }
                        )

                        AppScreen.SETTINGS -> SettingsScreen(
                            themeMode = themeMode,
                            historyCount = history.size,
                            onSelectTheme = viewModel::setThemeMode,
                            onClearHistoryClick = viewModel::requestClearHistory,
                            onAboutClick = { viewModel.navigateTo(AppScreen.ABOUT) },
                            onPrivacyClick = { viewModel.navigateTo(AppScreen.PRIVACY) }
                        )

                        AppScreen.ABOUT -> AboutScreen()

                        AppScreen.PRIVACY -> PrivacyPolicyScreen()
                    }
                }
            }

            // Custom Slide-in Navigation Drawer (No Material 3, No Bottom Nav)
            CustomNavigationDrawer(
                isOpen = isDrawerOpen,
                currentScreen = currentScreen,
                onSelectScreen = viewModel::navigateTo,
                onClose = viewModel::closeDrawer
            )

            // Custom Modal Dialog System
            val activeDialog = dialogState
            if (activeDialog != null) {
                NetPulseCustomDialog(
                    state = activeDialog,
                    onDismiss = viewModel::dismissDialog,
                    onConfirm = viewModel::confirmDialog
                )
            }
        }
    }
}
