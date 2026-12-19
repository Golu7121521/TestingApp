package com.netspeed.tester

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.netspeed.tester.ui.screens.AboutScreen
import com.netspeed.tester.ui.screens.HistoryScreen
import com.netspeed.tester.ui.screens.HomeScreen
import com.netspeed.tester.ui.screens.SettingsScreen
import com.netspeed.tester.ui.theme.NetSpeedTheme
import com.netspeed.tester.viewmodel.MainViewModel

private sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    data object Home : Screen("home", "Home", Icons.Rounded.Home)
    data object History : Screen("history", "History", Icons.Rounded.History)
    data object Settings : Screen("settings", "Settings", Icons.Rounded.Settings)
}

private const val ROUTE_ABOUT = "about"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            NetSpeedTheme(themeMode = themeMode) {
                NetSpeedRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun NetSpeedRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val speedUnit by viewModel.speedUnit.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val networkStatus by viewModel.networkStatus.collectAsStateWithLifecycle()
    val historyList by viewModel.historyList.collectAsStateWithLifecycle()

    val bottomTabs = listOf(Screen.Home, Screen.History, Screen.Settings)
    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateToTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Home.route) {
                HomeScreen(
                    uiState = uiState,
                    speedUnit = speedUnit,
                    networkStatus = networkStatus,
                    onStartTest = viewModel::startSpeedTest,
                    onCancelTest = viewModel::cancelSpeedTest,
                    onOpenHistory = { navigateToTab(Screen.History.route) },
                    onOpenSettings = { navigateToTab(Screen.Settings.route) }
                )
            }
            composable(Screen.History.route) {
                HistoryScreen(
                    historyList = historyList,
                    speedUnit = speedUnit,
                    onClearHistory = viewModel::clearHistory
                )
            }
            composable(Screen.Settings.route) {
                SettingsScreen(
                    selectedUnit = speedUnit,
                    selectedTheme = themeMode,
                    onSelectUnit = viewModel::setSpeedUnit,
                    onSelectTheme = viewModel::setThemeMode,
                    onClearHistory = viewModel::clearHistory,
                    onOpenAbout = { navController.navigate(ROUTE_ABOUT) }
                )
            }
            composable(ROUTE_ABOUT) {
                AboutScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
