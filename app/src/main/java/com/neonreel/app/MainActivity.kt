package com.neonreel.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.neonreel.app.domain.model.FeedCategory
import com.neonreel.app.domain.model.MediaType
import com.neonreel.app.ui.screens.DetailsScreen
import com.neonreel.app.ui.screens.HomeScreen
import com.neonreel.app.ui.screens.LibraryScreen
import com.neonreel.app.ui.screens.SearchScreen
import com.neonreel.app.ui.screens.SeeAllScreen
import com.neonreel.app.ui.screens.SettingsScreen
import com.neonreel.app.ui.screens.TrailerPlayerScreen
import com.neonreel.app.ui.theme.NeonReelTheme
import com.neonreel.app.ui.viewmodel.DetailsViewModel
import com.neonreel.app.ui.viewmodel.HomeViewModel
import com.neonreel.app.ui.viewmodel.LibraryViewModel
import com.neonreel.app.ui.viewmodel.NeonViewModelFactory
import com.neonreel.app.ui.viewmodel.SearchViewModel
import com.neonreel.app.ui.viewmodel.SeeAllViewModel
import kotlinx.coroutines.launch

private enum class BottomTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Default.Home),
    SEARCH("search", "Search", Icons.Default.Search),
    LIBRARY("library", "Library", Icons.Default.Bookmarks),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as NeonReelApplication
        setContent {
            val isDarkTheme by app.preferences.isDarkTheme.collectAsStateWithLifecycle(initialValue = true)
            NeonReelTheme(darkTheme = isDarkTheme) {
                NeonReelApp(app = app, isDarkTheme = isDarkTheme)
            }
        }
    }
}

@Composable
private fun NeonReelApp(
    app: NeonReelApplication,
    isDarkTheme: Boolean
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val factory = remember { NeonViewModelFactory(app.repository, app.preferences) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val bottomTabRoutes = remember { BottomTab.entries.map { it.route }.toSet() }
    val showBottomBar = currentDestination?.route in bottomTabRoutes

    val navigateToDetails: (MediaType, Int) -> Unit = { mediaType, id ->
        navController.navigate("details/${mediaType.apiValue}/$id")
    }
    val navigateToTrailer: (String, String) -> Unit = { key, title ->
        navController.navigate("trailer/$key/${Uri.encode(title)}")
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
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
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomTab.HOME.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(BottomTab.HOME.route) {
                val vm: HomeViewModel = viewModel(factory = factory)
                HomeScreen(
                    viewModel = vm,
                    onMediaClick = navigateToDetails,
                    onSeeAllClick = { category -> navController.navigate("see_all/${category.routeKey}") },
                    onWatchTrailer = navigateToTrailer
                )
            }

            composable(BottomTab.SEARCH.route) {
                val vm: SearchViewModel = viewModel(factory = factory)
                SearchScreen(
                    viewModel = vm,
                    onMediaClick = navigateToDetails
                )
            }

            composable(BottomTab.LIBRARY.route) {
                val vm: LibraryViewModel = viewModel(factory = factory)
                LibraryScreen(
                    viewModel = vm,
                    onMediaClick = navigateToDetails,
                    onExploreClick = {
                        navController.navigate(BottomTab.HOME.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }

            composable(BottomTab.SETTINGS.route) {
                SettingsScreen(
                    isDarkTheme = isDarkTheme,
                    onToggleDarkTheme = { enabled ->
                        scope.launch { app.preferences.setDarkTheme(enabled) }
                    },
                    onClearRecentSearches = {
                        scope.launch { app.preferences.clearRecentSearches() }
                    }
                )
            }

            composable(
                route = "see_all/{category}",
                arguments = listOf(navArgument("category") { type = NavType.StringType })
            ) { entry ->
                val catKey = entry.arguments?.getString("category").orEmpty()
                val category = FeedCategory.fromRoute(catKey)
                val vm = remember(category) { SeeAllViewModel(app.repository, category) }
                SeeAllScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onMediaClick = navigateToDetails
                )
            }

            composable(
                route = "details/{mediaType}/{id}",
                arguments = listOf(
                    navArgument("mediaType") { type = NavType.StringType },
                    navArgument("id") { type = NavType.IntType }
                )
            ) { entry ->
                val mediaType = MediaType.fromApi(entry.arguments?.getString("mediaType"))
                val id = entry.arguments?.getInt("id") ?: 0
                val vm = remember(mediaType, id) { DetailsViewModel(app.repository, mediaType, id) }
                DetailsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onMediaClick = navigateToDetails,
                    onWatchTrailer = navigateToTrailer
                )
            }

            composable(
                route = "trailer/{videoKey}/{title}",
                arguments = listOf(
                    navArgument("videoKey") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType }
                )
            ) { entry ->
                val videoKey = entry.arguments?.getString("videoKey").orEmpty()
                val title = Uri.decode(entry.arguments?.getString("title").orEmpty())
                TrailerPlayerScreen(
                    videoKey = videoKey,
                    title = title,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
