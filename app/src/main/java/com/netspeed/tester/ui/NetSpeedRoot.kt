package com.netspeed.tester.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.netspeed.tester.ui.screens.AboutScreen
import com.netspeed.tester.ui.screens.HistoryScreen
import com.netspeed.tester.ui.screens.HomeScreen
import com.netspeed.tester.ui.screens.SettingsScreen
import com.netspeed.tester.ui.viewmodel.HistoryViewModel
import com.netspeed.tester.ui.viewmodel.HomeViewModel
import com.netspeed.tester.ui.viewmodel.SettingsViewModel

private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Speed),
    HISTORY("history", "History", Icons.Rounded.History),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

private fun navigateTab(nav: NavController, route: String) {
    nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun NetSpeedRoot(home: HomeViewModel, history: HistoryViewModel, settings: SettingsViewModel) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = Tab.entries.any { it.route == route }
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
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showBar) FloatingNavBar(route) { navigateTab(nav, it) }
            }
        ) { inner ->
            NavHost(
                navController = nav,
                startDestination = Tab.HOME.route,
                modifier = Modifier.padding(inner),
                enterTransition = { fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 24 } },
                exitTransition = { fadeOut(tween(150)) },
                popEnterTransition = { fadeIn(tween(300)) },
                popExitTransition = { fadeOut(tween(150)) }
            ) {
                composable(Tab.HOME.route) {
                    HomeScreen(
                        home,
                        onOpenHistory = { navigateTab(nav, Tab.HISTORY.route) },
                        onOpenSettings = { navigateTab(nav, Tab.SETTINGS.route) }
                    )
                }
                composable(Tab.HISTORY.route) { HistoryScreen(history) }
                composable(Tab.SETTINGS.route) { SettingsScreen(settings, onOpenAbout = { nav.navigate("about") }) }
                composable("about") { AboutScreen(onBack = { nav.popBackStack() }) }
            }
        }
    }
}

@Composable
private fun FloatingNavBar(route: String?, onSelect: (String) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(shape).background(cs.surface.copy(alpha = 0.94f))
                .border(1.dp, cs.outline.copy(alpha = 0.4f), shape).padding(6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            Tab.entries.forEach { tab ->
                val selected = route == tab.route
                val bg by animateColorAsState(if (selected) cs.primary else Color.Transparent, label = "navBg")
                Row(
                    Modifier.clip(RoundedCornerShape(26.dp)).background(bg)
                        .clickable { onSelect(tab.route) }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .animateContentSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(tab.icon, tab.label, tint = if (selected) Color.White else cs.onSurfaceVariant)
                    if (selected) {
                        Text(
                            tab.label, color = Color.White, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}
