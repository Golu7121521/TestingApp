package com.premiumott.app.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.premiumott.app.di.AppContainer
import com.premiumott.app.di.InlineViewModelFactory
import com.premiumott.app.player.PlayerScreen
import com.premiumott.app.player.PlayerViewModel
import com.premiumott.app.presentation.addons.AddonsScreen
import com.premiumott.app.presentation.addons.AddonsViewModel
import com.premiumott.app.presentation.details.DetailsScreen
import com.premiumott.app.presentation.details.DetailsViewModel
import com.premiumott.app.presentation.discover.DiscoverScreen
import com.premiumott.app.presentation.discover.DiscoverViewModel
import com.premiumott.app.presentation.home.HomeScreen
import com.premiumott.app.presentation.home.HomeViewModel
import com.premiumott.app.presentation.library.LibraryScreen
import com.premiumott.app.presentation.library.LibraryViewModel
import com.premiumott.app.presentation.search.SearchScreen
import com.premiumott.app.presentation.search.SearchViewModel
import com.premiumott.app.presentation.settings.SettingsScreen
import com.premiumott.app.presentation.settings.SettingsViewModel
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@Composable
fun PremiumOttApp(container: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    var selectedGenreForDiscover by remember { mutableStateOf<String?>(null) }

    val showBottomBar = BottomTab.entries.any { it.route == currentRoute }

    // Top-level shared ViewModels preserve state smoothly across bottom tabs
    val homeViewModel: HomeViewModel = viewModel(
        factory = InlineViewModelFactory {
            HomeViewModel(container.addonRepository, container.catalogRepository, container.libraryRepository)
        }
    )
    val discoverViewModel: DiscoverViewModel = viewModel(
        factory = InlineViewModelFactory { DiscoverViewModel(container.catalogRepository) }
    )
    val searchViewModel: SearchViewModel = viewModel(
        factory = InlineViewModelFactory { SearchViewModel(container.catalogRepository, container.libraryRepository) }
    )
    val libraryViewModel: LibraryViewModel = viewModel(
        factory = InlineViewModelFactory { LibraryViewModel(container.libraryRepository) }
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = InlineViewModelFactory { SettingsViewModel(container.settingsDataStore, container.libraryRepository) }
    )

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = BottomTab.HOME.route,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(BottomTab.HOME.route) {
                HomeScreen(
                    viewModel = homeViewModel,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.type, item.id, item.title, item.posterUrl))
                    },
                    onContinueClick = { progress ->
                        if (!progress.streamUrl.isNullOrBlank()) {
                            navController.navigate(
                                Routes.player(
                                    id = progress.id,
                                    type = progress.type,
                                    title = progress.title,
                                    poster = progress.posterUrl,
                                    backdrop = progress.backdropUrl,
                                    streamUrl = progress.streamUrl,
                                    episodeId = progress.episodeId,
                                    episodeTitle = progress.episodeTitle
                                )
                            )
                        } else {
                            navController.navigate(Routes.details(progress.type, progress.id, progress.title, progress.posterUrl))
                        }
                    },
                    onGenreClick = { genre ->
                        selectedGenreForDiscover = genre
                        navController.navigate(BottomTab.DISCOVER.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    onOpenAddons = { navController.navigate(Routes.ADDONS) }
                )
            }

            composable(BottomTab.DISCOVER.route) {
                DiscoverScreen(
                    viewModel = discoverViewModel,
                    initialGenre = selectedGenreForDiscover,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.type, item.id, item.title, item.posterUrl))
                    }
                )
            }

            composable(BottomTab.SEARCH.route) {
                SearchScreen(
                    viewModel = searchViewModel,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.type, item.id, item.title, item.posterUrl))
                    }
                )
            }

            composable(BottomTab.LIBRARY.route) {
                LibraryScreen(
                    viewModel = libraryViewModel,
                    onMediaClick = { item ->
                        navController.navigate(Routes.details(item.type, item.id, item.title, item.posterUrl))
                    },
                    onContinueClick = { progress ->
                        if (!progress.streamUrl.isNullOrBlank()) {
                            navController.navigate(
                                Routes.player(
                                    id = progress.id,
                                    type = progress.type,
                                    title = progress.title,
                                    poster = progress.posterUrl,
                                    backdrop = progress.backdropUrl,
                                    streamUrl = progress.streamUrl,
                                    episodeId = progress.episodeId,
                                    episodeTitle = progress.episodeTitle
                                )
                            )
                        } else {
                            navController.navigate(Routes.details(progress.type, progress.id, progress.title, progress.posterUrl))
                        }
                    }
                )
            }

            composable(BottomTab.SETTINGS.route) {
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onOpenAddons = { navController.navigate(Routes.ADDONS) }
                )
            }

            composable(Routes.ADDONS) {
                val addonsViewModel: AddonsViewModel = viewModel(
                    factory = InlineViewModelFactory { AddonsViewModel(container.addonRepository) }
                )
                AddonsScreen(
                    viewModel = addonsViewModel,
                    onBack = {
                        homeViewModel.refresh()
                        discoverViewModel.loadCatalogs()
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = Routes.DETAILS,
                arguments = listOf(
                    navArgument("type") { type = NavType.StringType },
                    navArgument("id") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                    navArgument("poster") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val type = entry.arguments?.getString("type").orEmpty()
                val id = entry.arguments?.getString("id").orEmpty()
                val title = entry.arguments?.getString("title").orEmpty()
                val poster = entry.arguments?.getString("poster")?.takeIf { it.isNotBlank() }

                val detailsViewModel: DetailsViewModel = viewModel(
                    key = "details_${type}_$id",
                    factory = InlineViewModelFactory {
                        DetailsViewModel(
                            mediaType = type,
                            mediaId = id,
                            fallbackTitle = title,
                            fallbackPoster = poster,
                            catalogRepository = container.catalogRepository,
                            streamingRepository = container.streamingRepository,
                            libraryRepository = container.libraryRepository
                        )
                    }
                )
                DetailsScreen(
                    viewModel = detailsViewModel,
                    onBack = { navController.popBackStack() },
                    onPlayStream = { detail, stream, epId, epTitle ->
                        navController.navigate(
                            Routes.player(
                                id = detail.id,
                                type = detail.type,
                                title = detail.title,
                                poster = detail.posterUrl,
                                backdrop = detail.backdropUrl,
                                streamUrl = stream.streamUrl,
                                episodeId = epId,
                                episodeTitle = epTitle
                            )
                        )
                    },
                    onSimilarClick = { sim ->
                        navController.navigate(Routes.details(sim.type, sim.id, sim.title, sim.posterUrl))
                    }
                )
            }

            composable(
                route = Routes.PLAYER,
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType; defaultValue = "" },
                    navArgument("type") { type = NavType.StringType; defaultValue = "movie" },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                    navArgument("poster") { type = NavType.StringType; defaultValue = "" },
                    navArgument("backdrop") { type = NavType.StringType; defaultValue = "" },
                    navArgument("url") { type = NavType.StringType; defaultValue = "" },
                    navArgument("epId") { type = NavType.StringType; defaultValue = "" },
                    navArgument("epTitle") { type = NavType.StringType; defaultValue = "" }
                )
            ) { entry ->
                val args = entry.arguments
                val playerViewModel: PlayerViewModel = viewModel(
                    factory = InlineViewModelFactory {
                        PlayerViewModel(container.libraryRepository, container.settingsDataStore)
                    }
                )
                PlayerScreen(
                    mediaId = args?.getString("id").orEmpty(),
                    mediaType = args?.getString("type").orEmpty(),
                    title = args?.getString("title").orEmpty(),
                    posterUrl = args?.getString("poster")?.takeIf { it.isNotBlank() },
                    backdropUrl = args?.getString("backdrop")?.takeIf { it.isNotBlank() },
                    streamUrl = args?.getString("url").orEmpty(),
                    episodeId = args?.getString("epId")?.takeIf { it.isNotBlank() },
                    episodeTitle = args?.getString("epTitle")?.takeIf { it.isNotBlank() },
                    viewModel = playerViewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        if (showBottomBar) {
            Surface(
                color = OttSurface.copy(alpha = 0.96f),
                tonalElevation = 8.dp,
                shadowElevation = 16.dp,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(24.dp))
            ) {
                NavigationBar(
                    containerColor = OttSurface.copy(alpha = 0.96f),
                    tonalElevation = 0.dp
                ) {
                    BottomTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = {
                                Text(text = stringResource(tab.labelRes))
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = OttTextPrimary,
                                selectedTextColor = OttPrimaryAccent,
                                indicatorColor = OttSurfaceSecondary,
                                unselectedIconColor = OttTextSecondary,
                                unselectedTextColor = OttTextSecondary
                            )
                        )
                    }
                }
            }
        }
    }
}
