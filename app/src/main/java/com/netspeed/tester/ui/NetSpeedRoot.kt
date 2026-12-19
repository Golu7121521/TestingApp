package com.netspeed.tester.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.netspeed.tester.ui.screens.AboutScreen
import com.netspeed.tester.ui.screens.HistoryScreen
import com.netspeed.tester.ui.screens.HomeScreen
import com.netspeed.tester.ui.screens.SettingsScreen
import com.netspeed.tester.ui.viewmodel.HistoryViewModel
import com.netspeed.tester.ui.viewmodel.HomeViewModel
import com.netspeed.tester.ui.viewmodel.SettingsViewModel

@Composable
fun NetSpeedRoot(home: HomeViewModel, history: HistoryViewModel, settings: SettingsViewModel) {
    val nav = rememberNavController()
    val cs = MaterialTheme.colorScheme
    val isDark = cs.background.luminance() < 0.5f
    val topGlow = if (isDark) Color(0xFF0E2257) else Color(0xFFD5E2FF)

    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.verticalGradient(listOf(topGlow, cs.background, cs.background)))
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(cs.primary.copy(alpha = if (isDark) 0.30f else 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.9f, 0f), radius = size.width * 0.95f
                ),
                radius = size.width * 0.95f, center = Offset(size.width * 0.9f, 0f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(cs.secondary.copy(alpha = if (isDark) 0.14f else 0.10f), Color.Transparent),
                    center = Offset(0f, size.height * 0.85f), radius = size.width * 0.8f
                ),
                radius = size.width * 0.8f, center = Offset(0f, size.height * 0.85f)
            )
        }
    ) {
        // No bottom navigation: Home is the hub, other screens open from its header and have a back button.
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.fillMaxSize(),
            enterTransition = { slideInHorizontally(tween(300)) { it / 6 } + fadeIn(tween(300)) },
            exitTransition = { fadeOut(tween(150)) },
            popEnterTransition = { fadeIn(tween(300)) },
            popExitTransition = { slideOutHorizontally(tween(250)) { it / 6 } + fadeOut(tween(200)) }
        ) {
            composable("home") {
                HomeScreen(
                    home,
                    onOpenHistory = { nav.navigate("history") { launchSingleTop = true } },
                    onOpenSettings = { nav.navigate("settings") { launchSingleTop = true } }
                )
            }
            composable("history") { HistoryScreen(history, onBack = { nav.popBackStack() }) }
            composable("settings") {
                SettingsScreen(
                    settings,
                    onBack = { nav.popBackStack() },
                    onOpenAbout = { nav.navigate("about") { launchSingleTop = true } }
                )
            }
            composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
