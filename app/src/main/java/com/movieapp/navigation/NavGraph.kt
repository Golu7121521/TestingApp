package com.movieapp.navigation

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.movieapp.domain.model.MediaType
import com.movieapp.domain.repository.MediaRepository
import com.movieapp.ui.common.GenericViewModelFactory
import com.movieapp.ui.detail.DetailScreen
import com.movieapp.ui.detail.DetailViewModel
import com.movieapp.ui.home.HomeScreen
import com.movieapp.ui.home.HomeViewModel
import com.movieapp.ui.movies.MoviesScreen
import com.movieapp.ui.movies.MoviesViewModel
import com.movieapp.ui.search.SearchScreen
import com.movieapp.ui.search.SearchViewModel
import com.movieapp.ui.seeall.SeeAllScreen
import com.movieapp.ui.seeall.SeeAllViewModel
import com.movieapp.ui.theme.CinemaRed
import com.movieapp.ui.theme.DeepDark
import com.movieapp.ui.theme.SurfaceCharcoal
import com.movieapp.ui.theme.TextGray
import com.movieapp.ui.theme.TextWhite
import com.movieapp.ui.watchlist.WatchlistScreen
import com.movieapp.ui.watchlist.WatchlistViewModel
import com.movieapp.ui.webseries.WebSeriesScreen
import com.movieapp.ui.webseries.WebSeriesViewModel

enum class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    MOVIES("movies", "Movies", Icons.Rounded.Movie),
    WEB_SERIES("web_series", "Web Series", Icons.Rounded.LiveTv),
    SEARCH("search", "Search", Icons.Rounded.Search),
    WATCHLIST("watchlist", "Watchlist", Icons.Rounded.Bookmark)
}

enum class SeeAllCategory(val title: String) {
    TRENDING_MOVIES("Trending Movies"),
    TRENDING_WEB_SERIES("Trending Web Series"),
    POPULAR_MOVIES("Popular Movies"),
    TOP_RATED_WEB_SERIES("Top Rated Web Series"),
    NOW_PLAYING_MOVIES("Now Playing in Theaters"),
    UPCOMING_MOVIES("Upcoming Movies")
}

private object AppRoutes {
    const val DETAIL = "detail/{mediaType}/{mediaId}"
    const val SEE_ALL_CATEGORY = "see_all/category/{category}"
    const val SEE_ALL_GENRE = "see_all/genre/{genreId}/{genreName}"

    fun detail(id: Int, type: MediaType): String = "detail/${type.routeValue}/$id"
    fun seeAllCategory(category: SeeAllCategory): String = "see_all/category/${category.name}"
    fun seeAllGenre(genreId: Int, genreName: String): String =
        "see_all/genre/$genreId/${Uri.encode(genreName)}"
}

@Composable
fun CineStreamNavHost(
    repository: MediaRepository
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val bottomTabRoutes = BottomNavTab.entries.map { it.route }.toSet()
    val showBottomBar = currentDestination?.route in bottomTabRoutes

    Scaffold(
        containerColor = DeepDark,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = SurfaceCharcoal,
                    contentColor = TextWhite
                ) {
                    BottomNavTab.entries.forEach { tab ->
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
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = CinemaRed,
                                selectedTextColor = CinemaRed,
                                unselectedIconColor = TextGray,
                                unselectedTextColor = TextGray,
                                indicatorColor = CinemaRed.copy(alpha = 0.14f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = BottomNavTab.HOME.route,
            modifier = Modifier.padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            composable(BottomNavTab.HOME.route) {
                val vm: HomeViewModel = viewModel(
                    factory = GenericViewModelFactory { HomeViewModel(repository) }
                )
                HomeScreen(
                    viewModel = vm,
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    },
                    onSeeAllClick = { category ->
                        navController.navigate(AppRoutes.seeAllCategory(category))
                    },
                    onGenreClick = { genre ->
                        navController.navigate(AppRoutes.seeAllGenre(genre.id, genre.name))
                    }
                )
            }

            composable(BottomNavTab.MOVIES.route) {
                val vm: MoviesViewModel = viewModel(
                    factory = GenericViewModelFactory { MoviesViewModel(repository) }
                )
                MoviesScreen(
                    viewModel = vm,
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    }
                )
            }

            composable(BottomNavTab.WEB_SERIES.route) {
                val vm: WebSeriesViewModel = viewModel(
                    factory = GenericViewModelFactory { WebSeriesViewModel(repository) }
                )
                WebSeriesScreen(
                    viewModel = vm,
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    }
                )
            }

            composable(BottomNavTab.SEARCH.route) {
                val vm: SearchViewModel = viewModel(
                    factory = GenericViewModelFactory { SearchViewModel(repository) }
                )
                SearchScreen(
                    viewModel = vm,
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    }
                )
            }

            composable(BottomNavTab.WATCHLIST.route) {
                val vm: WatchlistViewModel = viewModel(
                    factory = GenericViewModelFactory { WatchlistViewModel(repository) }
                )
                WatchlistScreen(
                    viewModel = vm,
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    }
                )
            }

            composable(
                route = AppRoutes.DETAIL,
                arguments = listOf(
                    navArgument("mediaType") { type = NavType.StringType },
                    navArgument("mediaId") { type = NavType.IntType }
                )
            ) { backStackEntry ->
                val typeArg = backStackEntry.arguments?.getString("mediaType").orEmpty()
                val idArg = backStackEntry.arguments?.getInt("mediaId") ?: 0
                val mediaType = MediaType.fromRoute(typeArg)

                val vm: DetailViewModel = viewModel(
                    key = "detail_${mediaType.routeValue}_$idArg",
                    factory = GenericViewModelFactory {
                        DetailViewModel(repository, idArg, mediaType)
                    }
                )
                DetailScreen(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onMediaClick = { nextId, nextType ->
                        navController.navigate(AppRoutes.detail(nextId, nextType))
                    }
                )
            }

            composable(
                route = AppRoutes.SEE_ALL_CATEGORY,
                arguments = listOf(
                    navArgument("category") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val catName = backStackEntry.arguments?.getString("category").orEmpty()
                val category = runCatching { SeeAllCategory.valueOf(catName) }
                    .getOrDefault(SeeAllCategory.TRENDING_MOVIES)

                val vm: SeeAllViewModel = viewModel(
                    key = "see_all_cat_$catName",
                    factory = GenericViewModelFactory {
                        SeeAllViewModel(
                            repository = repository,
                            category = category,
                            genreId = null,
                            genreName = null
                        )
                    }
                )
                SeeAllScreen(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    }
                )
            }

            composable(
                route = AppRoutes.SEE_ALL_GENRE,
                arguments = listOf(
                    navArgument("genreId") { type = NavType.IntType },
                    navArgument("genreName") { type = NavType.StringType }
                )
            ) { backStackEntry ->
                val genreId = backStackEntry.arguments?.getInt("genreId") ?: 28
                val genreName = backStackEntry.arguments?.getString("genreName").orEmpty()

                val vm: SeeAllViewModel = viewModel(
                    key = "see_all_genre_$genreId",
                    factory = GenericViewModelFactory {
                        SeeAllViewModel(
                            repository = repository,
                            category = null,
                            genreId = genreId,
                            genreName = genreName
                        )
                    }
                )
                SeeAllScreen(
                    viewModel = vm,
                    onBackClick = { navController.popBackStack() },
                    onMediaClick = { id, type ->
                        navController.navigate(AppRoutes.detail(id, type))
                    }
                )
            }
        }
    }
}
