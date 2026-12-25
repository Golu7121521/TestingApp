package com.stremio.client.ui.navigation

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.HorizontalDivider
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
import com.stremio.client.ui.screens.SettingsScreen
import com.stremio.client.ui.theme.OttColors
import com.stremio.client.ui.viewmodel.MainViewModel

private data class NavTab(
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
            NavTab("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavTab("search", "Search", Icons.Rounded.Search, Icons.Outlined.Search),
            NavTab("library", "Library", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
            NavTab("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
        )
    }

    fun openMeta(base: String, type: String, id: String) {
        navController.navigate("detail/${Uri.encode(base)}/${Uri.encode(type)}/${Uri.encode(id)}")
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo("home") { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OttColors.BackgroundPrimary)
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
                    onSearchClick = { navigateTab("search") },
                    onSettingsClick = { navigateTab("settings") }
                )
            }

            composable("search") {
                HomeScreen(
                    viewModel = viewModel,
                    onCatalogClick = { _, _, _, _ -> },
                    onMetaClick = { b, t, i -> openMeta(b, t, i) },
                    searchMode = true
                )
            }

            composable("library") {
                LibraryScreen(
                    viewModel = viewModel,
                    onOpen = { b, t, i -> openMeta(b, t, i) }
                ) { uri, name ->
                    viewModel.setPlaybackRequest(uri, name)
                    navController.navigate("player")
                }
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

        if (tabs.any { it.route == current }) {
            OttBottomBar(
                tabs = tabs,
                currentRoute = current,
                onSelect = ::navigateTab,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun OttBottomBar(
    tabs: List<NavTab>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(OttColors.BackgroundSecondary.copy(alpha = 0.96f))
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = OttColors.Divider, thickness = 0.75.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = tab.route == currentRoute
                val contentColor by animateColorAsState(
                    targetValue = if (selected) OttColors.AccentSecondary else OttColors.TextSecondary,
                    animationSpec = tween(200),
                    label = "tabColor"
                )
                val pillColor by animateColorAsState(
                    targetValue = if (selected) OttColors.AccentPrimary.copy(alpha = 0.20f) else Color.Transparent,
                    animationSpec = tween(200),
                    label = "pillColor"
                )
                val pillWidth by animateDpAsState(
                    targetValue = if (selected) 56.dp else 36.dp,
                    animationSpec = tween(220),
                    label = "pillWidth"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onSelect(tab.route) }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(pillWidth)
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(pillColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = contentColor,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
