package com.cinestream.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.browse.CatalogBrowseScreen
import com.cinestream.app.ui.detail.DetailScreen
import com.cinestream.app.ui.detail.DetailViewModel
import com.cinestream.app.ui.home.HomeScreen
import com.cinestream.app.ui.home.HomeViewModel
import com.cinestream.app.ui.library.LibraryScreen
import com.cinestream.app.ui.player.PlayerActivity
import com.cinestream.app.ui.settings.SettingsScreen
import com.cinestream.app.ui.settings.SettingsViewModel
import com.cinestream.app.ui.search.SearchScreen
import com.cinestream.app.ui.search.SearchViewModel
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.CineStreamTheme

private sealed class TopTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Home : TopTab("home", "Home", Icons.Rounded.Home)
    data object Search : TopTab("search", "Search", Icons.Rounded.Search)
    data object Library : TopTab("library", "Library", Icons.Rounded.Bookmark)
    data object Settings : TopTab("settings", "Settings", Icons.Rounded.Settings)
}

private val TOP_TABS = listOf(TopTab.Home, TopTab.Search, TopTab.Library, TopTab.Settings)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val app = application as CineStreamApp
        setContent {
            CineStreamTheme {
                CineStreamRoot(
                    container = app.container,
                    onLaunchPlayer = { payloadId ->
                        PlayerActivity.launch(this@MainActivity, payloadId)
                    }
                )
            }
        }
    }
}

@Composable
private fun CineStreamRoot(
    container: AppContainer,
    onLaunchPlayer: (Long) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = TOP_TABS.any { it.route == currentRoute }

    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
    val searchViewModel: SearchViewModel = viewModel(factory = SearchViewModel.Factory(container))
    val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

    fun navigateToDetail(type: String, id: String, addonUrl: String? = null) {
        val encodedId = Uri.encode(id)
        val encodedAddon = Uri.encode(addonUrl.orEmpty())
        navController.navigate("detail/$type/$encodedId?addon=$encodedAddon")
    }

    fun resumeHistoryItem(item: WatchHistoryItem) {
        navigateToDetail(item.type, item.metaId, null)
    }

    Scaffold(
        containerColor = CineColors.ObsidianBg,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = CineColors.SurfaceDark,
                    contentColor = CineColors.TextPrimary
                ) {
                    TOP_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CineColors.CrimsonPrimary,
                                selectedTextColor = Color.White,
                                unselectedIconColor = CineColors.TextMuted,
                                unselectedTextColor = CineColors.TextMuted,
                                indicatorColor = CineColors.CrimsonPrimary.copy(alpha = 0.16f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = TopTab.Home.route
            ) {
                composable(TopTab.Home.route) {
                    HomeScreen(
                        viewModel = homeViewModel,
                        onOpenDetail = { type, id, addonUrl -> navigateToDetail(type, id, addonUrl) },
                        onOpenCatalogBrowse = { addonUrl, type, catalogId, title, genre ->
                            val u = Uri.encode(addonUrl)
                            val t = Uri.encode(title)
                            val g = Uri.encode(genre.orEmpty())
                            navController.navigate("browse/$type/$catalogId?addon=$u&title=$t&genre=$g")
                        },
                        onResumeHistory = ::resumeHistoryItem
                    )
                }

                composable(TopTab.Search.route) {
                    SearchScreen(
                        viewModel = searchViewModel,
                        onOpenDetail = { type, id -> navigateToDetail(type, id, null) }
                    )
                }

                composable(TopTab.Library.route) {
                    LibraryScreen(
                        container = container,
                        onOpenDetail = { type, id -> navigateToDetail(type, id, null) },
                        onResumeHistory = ::resumeHistoryItem
                    )
                }

                composable(TopTab.Settings.route) {
                    SettingsScreen(viewModel = settingsViewModel)
                }

                composable(
                    route = "detail/{type}/{id}?addon={addon}",
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("id") { type = NavType.StringType },
                        navArgument("addon") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val type = entry.arguments?.getString("type") ?: "movie"
                    val id = entry.arguments?.getString("id") ?: ""
                    val addon = entry.arguments?.getString("addon")?.takeIf { it.isNotBlank() }
                    val detailViewModel: DetailViewModel = viewModel(
                        key = "detail_${type}_$id",
                        factory = DetailViewModel.Factory(container, type, id, addon)
                    )
                    DetailScreen(
                        viewModel = detailViewModel,
                        onBack = { navController.popBackStack() },
                        onLaunchPlayer = onLaunchPlayer
                    )
                }

                composable(
                    route = "browse/{type}/{catalogId}?addon={addon}&title={title}&genre={genre}",
                    arguments = listOf(
                        navArgument("type") { type = NavType.StringType },
                        navArgument("catalogId") { type = NavType.StringType },
                        navArgument("addon") {
                            type = NavType.StringType
                            defaultValue = ""
                        },
                        navArgument("title") {
                            type = NavType.StringType
                            defaultValue = "Catalog"
                        },
                        navArgument("genre") {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) { entry ->
                    val type = entry.arguments?.getString("type") ?: "movie"
                    val catalogId = entry.arguments?.getString("catalogId") ?: "top"
                    val addonUrl = entry.arguments?.getString("addon") ?: ""
                    val title = entry.arguments?.getString("title") ?: "Catalog"
                    val genre = entry.arguments?.getString("genre")?.takeIf { it.isNotBlank() }
                    CatalogBrowseScreen(
                        container = container,
                        addonManifestUrl = addonUrl,
                        type = type,
                        catalogId = catalogId,
                        title = title,
                        initialGenre = genre,
                        onBack = { navController.popBackStack() },
                        onOpenDetail = { dType, dId, dAddon -> navigateToDetail(dType, dId, dAddon) }
                    )
                }
            }
        }
    }
}
