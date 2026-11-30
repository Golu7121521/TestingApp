package com.advanced.calculator.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Functions
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.advanced.calculator.ui.screens.CalculatorScreen
import com.advanced.calculator.ui.screens.ConverterScreen
import com.advanced.calculator.ui.screens.HistoryScreen
import com.advanced.calculator.ui.screens.SettingsScreen
import com.advanced.calculator.ui.screens.ToolsScreen
import com.advanced.calculator.ui.viewmodel.CalculatorViewModel

sealed class ScreenRoute(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Calculator : ScreenRoute("calculator", "Calc", Icons.Filled.Calculate, Icons.Outlined.Calculate)
    data object Scientific : ScreenRoute("scientific", "Science", Icons.Filled.Functions, Icons.Outlined.Functions)
    data object Converter : ScreenRoute("converter", "Convert", Icons.Filled.SwapHoriz, Icons.Outlined.SwapHoriz)
    data object Tools : ScreenRoute("tools", "Tools", Icons.Filled.Build, Icons.Outlined.Build)
    data object History : ScreenRoute("history", "History", Icons.Filled.History, Icons.Outlined.History)
    data object Settings : ScreenRoute("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun AppNavigation(viewModel: CalculatorViewModel) {
    val navController = rememberNavController()
    val items = listOf(
        ScreenRoute.Calculator,
        ScreenRoute.Scientific,
        ScreenRoute.Converter,
        ScreenRoute.Tools,
        ScreenRoute.History,
        ScreenRoute.Settings
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    fun navigateToRoute(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            NavigationBar {
                items.forEach { screen ->
                    val selected = currentRoute == screen.route
                    NavigationBarItem(
                        icon = {
                            Icon(
                                imageVector = if (selected) screen.selectedIcon else screen.unselectedIcon,
                                contentDescription = screen.label
                            )
                        },
                        label = {
                            Text(
                                text = screen.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        selected = selected,
                        alwaysShowLabel = true,
                        onClick = { navigateToRoute(screen.route) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ScreenRoute.Calculator.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ScreenRoute.Calculator.route) {
                CalculatorScreen(
                    viewModel = viewModel,
                    forceScientificMode = false,
                    onNavigateToHistory = { navigateToRoute(ScreenRoute.History.route) },
                    onNavigateToTools = { navigateToRoute(ScreenRoute.Tools.route) }
                )
            }
            composable(ScreenRoute.Scientific.route) {
                CalculatorScreen(
                    viewModel = viewModel,
                    forceScientificMode = true,
                    onNavigateToHistory = { navigateToRoute(ScreenRoute.History.route) },
                    onNavigateToTools = { navigateToRoute(ScreenRoute.Tools.route) }
                )
            }
            composable(ScreenRoute.Converter.route) {
                ConverterScreen()
            }
            composable(ScreenRoute.Tools.route) {
                ToolsScreen()
            }
            composable(ScreenRoute.History.route) {
                HistoryScreen(
                    viewModel = viewModel,
                    onReuseExpression = { expr ->
                        viewModel.reuseHistoryExpression(expr)
                        navigateToRoute(ScreenRoute.Calculator.route)
                    }
                )
            }
            composable(ScreenRoute.Settings.route) {
                SettingsScreen(viewModel = viewModel)
            }
        }
    }
}
