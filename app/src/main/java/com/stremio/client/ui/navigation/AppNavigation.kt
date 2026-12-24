package com.stremio.client.ui.navigation

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stremio.client.ui.screens.AddonManagerScreen
import com.stremio.client.ui.screens.CatalogScreen
import com.stremio.client.ui.screens.DetailScreen
import com.stremio.client.ui.screens.HomeScreen
import com.stremio.client.ui.screens.LibraryScreen
import com.stremio.client.ui.screens.PlayerScreen
import com.stremio.client.ui.screens.SearchScreen
import com.stremio.client.ui.screens.SettingsScreen
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
import com.stremio.client.ui.viewmodel.MainViewModel

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AppNavigation(viewModel: MainViewModel = viewModel()) {
    val navController = rememberNavController()
    val current = navController.currentBackStackEntryAsState().value?.destination?.route

    val tabs = remember {
        listOf(
            BottomTab("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
            BottomTab("search", "Search", Icons.Filled.Search, Icons.Outlined.Search),
            BottomTab("library", "Library", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
            BottomTab("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
        )
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openMeta(base: String, type: String, id: String) {
        navController.navigate("detail/${Uri.encode(base)}/${Uri.encode(type)}/${Uri.encode(id)}")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
    ) {
        NavHost(
            navController = navController,
            startDestination = "home",
            enterTransition = { fadeIn(animationSpec = tween(220)) },
            exitTransition = { fadeOut(animationSpec = tween(180)) },
            popEnterTransition = { fadeIn(animationSpec = tween(220)) },
            popExitTransition = { fadeOut(animationSpec = tween(180)) }
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onCatalogClick = { addonBaseUrl, type, catalogId, title ->
                        val route = "catalog/${Uri.encode(addonBaseUrl)}/${Uri.encode(type)}/${Uri.encode(catalogId)}/${Uri.encode(title)}"
                        navController.navigate(route)
                    },
                    onMetaClick = { addonBaseUrl, type, id ->
                        openMeta(addonBaseUrl, type, id)
                    },
                    onSearchClick = { navigateToTab("search") },
                    onOpenSettings = { navigateToTab("settings") }
                )
            }

            composable("search") {
                SearchScreen(
                    viewModel = viewModel,
                    onMetaClick = { base, type, id -> openMeta(base, type, id) }
                )
            }

            composable("library") {
                LibraryScreen(
                    viewModel = viewModel,
                    onMetaClick = { base, type, id -> openMeta(base, type, id) },
                    onBrowseClick = { navigateToTab("home") }
                )
            }

            composable(
                route = "catalog/{addonBaseUrl}/{type}/{catalogId}/{title}",
                arguments = listOf(
                    navArgument("addonBaseUrl") { type = NavType.StringType },
                    navArgument("type") { type = NavType.StringType },
                    navArgument("catalogId") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val addonBaseUrl = Uri.decode(backStackEntry.arguments?.getString("addonBaseUrl").orEmpty())
                val type = Uri.decode(backStackEntry.arguments?.getString("type").orEmpty())
                val catalogId = Uri.decode(backStackEntry.arguments?.getString("catalogId").orEmpty())
                val title = Uri.decode(backStackEntry.arguments?.getString("title").orEmpty())

                CatalogScreen(
                    addonBaseUrl = addonBaseUrl,
                    type = type,
                    catalogId = catalogId,
                    title = title,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onMetaClick = { baseUrl, metaType, metaId ->
                        openMeta(baseUrl, metaType, metaId)
                    }
                )
            }

            composable(
                route = "detail/{addonBaseUrl}/{type}/{metaId}",
                arguments = listOf(
                    navArgument("addonBaseUrl") { type = NavType.StringType },
                    navArgument("type") { type = NavType.StringType },
                    navArgument("metaId") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val addonBaseUrl = Uri.decode(backStackEntry.arguments?.getString("addonBaseUrl").orEmpty())
                val type = Uri.decode(backStackEntry.arguments?.getString("type").orEmpty())
                val metaId = Uri.decode(backStackEntry.arguments?.getString("metaId").orEmpty())

                DetailScreen(
                    addonBaseUrl = addonBaseUrl,
                    type = type,
                    metaId = metaId,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onPlayStream = { streamUrl, title, fileIdx, headers ->
                        viewModel.setPlaybackRequest(
                            streamUrl = streamUrl,
                            title = title,
                            fileIdx = fileIdx,
                            headers = headers
                        )
                        navController.navigate("player")
                    },
                    onMetaClick = { baseUrl, metaType, nextId ->
                        openMeta(baseUrl, metaType, nextId)
                    }
                )
            }

            composable("player") {
                val req by viewModel.playbackRequest.collectAsState()
                PlayerScreen(
                    streamUrl = req.streamUrl,
                    title = req.title,
                    fileIdx = req.fileIdx,
                    headers = req.headers,
                    onBack = { navController.popBackStack() },
                    viewModel = viewModel
                )
            }

            composable("addons") {
                AddonManagerScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenAddons = { navController.navigate("addons") }
                )
            }
        }

        // Modern floating rounded bottom navigation bar respecting safe areas
        if (tabs.any { it.route == current }) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to MainBackground.copy(alpha = 0.85f),
                            1f to MainBackground
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SecondaryBackground.copy(alpha = 0.96f))
                        .border(1.dp, BorderColor, RoundedCornerShape(22.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val selected = tab.route == current
                        val tint by animateColorAsState(
                            targetValue = if (selected) SecondaryAccent else SecondaryText,
                            animationSpec = tween(200),
                            label = "navTint"
                        )
                        val pillBg by animateColorAsState(
                            targetValue = if (selected) PrimaryAccent.copy(alpha = 0.18f) else Color.Transparent,
                            animationSpec = tween(200),
                            label = "navPill"
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(pillBg)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { navigateToTab(tab.route) }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = tab.label,
                                color = if (selected) PrimaryText else SecondaryText,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
