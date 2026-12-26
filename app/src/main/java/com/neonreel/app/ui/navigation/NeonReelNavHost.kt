package com.neonreel.app.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.neonreel.app.di.AppContainer
import com.neonreel.app.domain.model.HomeCategory
import com.neonreel.app.domain.model.MediaType
import com.neonreel.app.ui.screens.category.CategoryListScreen
import com.neonreel.app.ui.screens.category.CategoryListViewModel
import com.neonreel.app.ui.screens.details.DetailsScreen
import com.neonreel.app.ui.screens.details.DetailsViewModel
import com.neonreel.app.ui.screens.home.HomeScreen
import com.neonreel.app.ui.screens.home.HomeViewModel
import com.neonreel.app.ui.screens.library.LibraryScreen
import com.neonreel.app.ui.screens.library.LibraryViewModel
import com.neonreel.app.ui.screens.search.SearchScreen
import com.neonreel.app.ui.screens.search.SearchViewModel
import com.neonreel.app.ui.screens.settings.SettingsScreen
import com.neonreel.app.ui.screens.settings.SettingsViewModel
import com.neonreel.app.ui.screens.trailer.TrailerPlayerScreen
import com.neonreel.app.ui.screens.trailer.TrailerViewModel

private enum class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("tab_home", "Home", Icons.Rounded.Home),
    SEARCH("tab_search", "Search", Icons.Rounded.Search),
    LIBRARY("tab_library", "Library", Icons.Rounded.Bookmarks),
    SETTINGS("tab_settings", "Settings", Icons.Rounded.Settings)
}

private object Routes {
    const val CATEGORY = "category/{categoryKey}"
    const val DETAILS = "details/{mediaType}/{mediaId}"
    const val TRAILER = "trailer/{mediaType}/{mediaId}/{title}"

    fun category(category: HomeCategory): String = "category/${category.routeKey}"
    fun details(mediaType: MediaType, mediaId: Int): String = "details/${mediaType.routeValue}/$mediaId"
    fun trailer(mediaType: MediaType, mediaId: Int, title: String): String =
        "trailer/${mediaType.routeValue}/$mediaId/${Uri.encode(title)}"
}

@Composable
fun NeonReelApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val topLevelRoutes = BottomTab.entries.map { it.route }.toSet()
    val showBottomBar = currentDestination?.route in topLevelRoutes

    val navigateToTab: (BottomTab) -> Unit = { tab ->
        navController.navigate(tab.route) {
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
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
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
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(BottomTab.HOME.route) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.factory(container.mediaRepository)
                )
                HomeScreen(
                    viewModel = vm,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.mediaType, item.id))
                    },
                    onWatchTrailer = { item ->
                        navController.navigate(Routes.trailer(item.mediaType, item.id, item.title))
                    },
                    onSeeAllCategory = { category ->
                        navController.navigate(Routes.category(category))
                    }
                )
            }

            composable(BottomTab.SEARCH.route) {
                val vm: SearchViewModel = viewModel(
                    factory = SearchViewModel.factory(
                        repository = container.mediaRepository,
                        prefs = container.userPreferencesRepository
                    )
                )
                SearchScreen(
                    viewModel = vm,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.mediaType, item.id))
                    }
                )
            }

            composable(BottomTab.LIBRARY.route) {
                val vm: LibraryViewModel = viewModel(
                    factory = LibraryViewModel.factory(container.mediaRepository)
                )
                LibraryScreen(
                    viewModel = vm,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.mediaType, item.id))
                    },
                    onExploreClick = { navigateToTab(BottomTab.HOME) }
                )
            }

            composable(BottomTab.SETTINGS.route) {
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.factory(container.userPreferencesRepository)
                )
                SettingsScreen(viewModel = vm)
            }

            composable(
                route = Routes.CATEGORY,
                arguments = listOf(navArgument("categoryKey") { type = NavType.StringType })
            ) { entry ->
                val categoryKey = entry.arguments?.getString("categoryKey")
                val category = HomeCategory.fromRouteKey(categoryKey)
                val vm: CategoryListViewModel = viewModel(
                    key = "category_${category.routeKey}",
                    factory = CategoryListViewModel.factory(category, container.mediaRepository)
                )
                CategoryListScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.mediaType, item.id))
                    }
                )
            }

            composable(
                route = Routes.DETAILS,
                arguments = listOf(
                    navArgument("mediaType") { type = NavType.StringType },
                    navArgument("mediaId") { type = NavType.IntType }
                )
            ) { entry ->
                val mediaType = MediaType.fromRoute(entry.arguments?.getString("mediaType"))
                val mediaId = entry.arguments?.getInt("mediaId") ?: 0
                val vm: DetailsViewModel = viewModel(
                    key = "details_${mediaType.routeValue}_$mediaId",
                    factory = DetailsViewModel.factory(mediaId, mediaType, container.mediaRepository)
                )
                DetailsScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onWatchTrailer = { detail ->
                        navController.navigate(Routes.trailer(detail.mediaType, detail.id, detail.title))
                    },
                    onSimilarClick = { similar ->
                        navController.navigate(Routes.details(similar.mediaType, similar.id))
                    }
                )
            }

            composable(
                route = Routes.TRAILER,
                arguments = listOf(
                    navArgument("mediaType") { type = NavType.StringType },
                    navArgument("mediaId") { type = NavType.IntType },
                    navArgument("title") { type = NavType.StringType }
                )
            ) { entry ->
                val mediaType = MediaType.fromRoute(entry.arguments?.getString("mediaType"))
                val mediaId = entry.arguments?.getInt("mediaId") ?: 0
                val decodedTitle = Uri.decode(entry.arguments?.getString("title").orEmpty())
                    .ifBlank { "Trailer" }
                val vm: TrailerViewModel = viewModel(
                    key = "trailer_${mediaType.routeValue}_$mediaId",
                    factory = TrailerViewModel.factory(
                        mediaId = mediaId,
                        mediaType = mediaType,
                        repository = container.mediaRepository,
                        prefs = container.userPreferencesRepository
                    )
                )
                TrailerPlayerScreen(
                    title = decodedTitle,
                    viewModel = vm,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
