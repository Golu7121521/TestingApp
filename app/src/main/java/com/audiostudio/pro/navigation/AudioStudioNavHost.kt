package com.audiostudio.pro.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.audiostudio.pro.presentation.MainViewModel
import com.audiostudio.pro.presentation.screens.EditorScreen
import com.audiostudio.pro.presentation.screens.EffectsScreen
import com.audiostudio.pro.presentation.screens.ExportScreen
import com.audiostudio.pro.presentation.screens.HomeScreen
import com.audiostudio.pro.presentation.screens.ProjectsScreen
import com.audiostudio.pro.presentation.screens.RecordScreen
import com.audiostudio.pro.presentation.screens.SettingsScreen

enum class StudioDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Default.Home),
    EDITOR("editor", "Editor", Icons.Default.GraphicEq),
    EFFECTS("effects", "Effects", Icons.Default.Tune),
    RECORD("record", "Record", Icons.Default.Mic),
    PROJECTS("projects", "Projects", Icons.Default.Folder),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

const val ROUTE_EXPORT = "export"

@Composable
fun AudioStudioRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: StudioDestination.HOME.route

    val snackbarHostState = remember { SnackbarHostState() }
    val statusMessage by viewModel.statusMessage.collectAsState()
    val isProcessing by viewModel.isProcessing.collectAsState()
    val processingLabel by viewModel.processingLabel.collectAsState()
    val processingProgress by viewModel.processingProgress.collectAsState()

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                StudioDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentRoute == dest.route,
                        onClick = { navigateTab(dest.route) },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label, maxLines = 1, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isProcessing) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(processingLabel, style = MaterialTheme.typography.labelMedium)
                        LinearProgressIndicator(
                            progress = { processingProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                NavHost(
                    navController = navController,
                    startDestination = StudioDestination.HOME.route
                ) {
                    composable(StudioDestination.HOME.route) {
                        HomeScreen(
                            viewModel = viewModel,
                            onNavigateEditor = { navigateTab(StudioDestination.EDITOR.route) },
                            onNavigateEffects = { navigateTab(StudioDestination.EFFECTS.route) },
                            onNavigateRecord = { navigateTab(StudioDestination.RECORD.route) },
                            onNavigateProjects = { navigateTab(StudioDestination.PROJECTS.route) },
                            onNavigateExport = { navController.navigate(ROUTE_EXPORT) }
                        )
                    }
                    composable(StudioDestination.EDITOR.route) {
                        EditorScreen(
                            viewModel = viewModel,
                            onNavigateExport = { navController.navigate(ROUTE_EXPORT) }
                        )
                    }
                    composable(StudioDestination.EFFECTS.route) {
                        EffectsScreen(viewModel = viewModel)
                    }
                    composable(StudioDestination.RECORD.route) {
                        RecordScreen(
                            viewModel = viewModel,
                            onImportToEditor = { navigateTab(StudioDestination.EDITOR.route) }
                        )
                    }
                    composable(StudioDestination.PROJECTS.route) {
                        ProjectsScreen(
                            viewModel = viewModel,
                            onOpenEditor = { navigateTab(StudioDestination.EDITOR.route) }
                        )
                    }
                    composable(StudioDestination.SETTINGS.route) {
                        SettingsScreen(viewModel = viewModel)
                    }
                    composable(ROUTE_EXPORT) {
                        ExportScreen(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
