package com.cineverse.movies.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.di.AppContainer
import com.cineverse.movies.ui.screens.details.MovieDetailsScreen
import com.cineverse.movies.ui.screens.details.MovieDetailsViewModel
import com.cineverse.movies.ui.screens.details.TvDetailsScreen
import com.cineverse.movies.ui.screens.details.TvDetailsViewModel
import com.cineverse.movies.ui.screens.favorites.FavoritesScreen
import com.cineverse.movies.ui.screens.favorites.FavoritesViewModel
import com.cineverse.movies.ui.screens.home.HomeScreen
import com.cineverse.movies.ui.screens.home.HomeViewModel
import com.cineverse.movies.ui.screens.movies.MoviesScreen
import com.cineverse.movies.ui.screens.movies.MoviesViewModel
import com.cineverse.movies.ui.screens.player.TrailerPlayerScreen
import com.cineverse.movies.ui.screens.player.TrailerPlayerViewModel
import com.cineverse.movies.ui.screens.search.SearchScreen
import com.cineverse.movies.ui.screens.search.SearchViewModel
import com.cineverse.movies.ui.screens.settings.SettingsScreen
import com.cineverse.movies.ui.screens.settings.SettingsViewModel
import com.cineverse.movies.ui.screens.tv.TvShowsScreen
import com.cineverse.movies.ui.screens.tv.TvShowsViewModel

@Composable
fun CineVerseNavHost(
    navController: NavHostController,
    appContainer: AppContainer,
    bottomBarPadding: Dp
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        enterTransition = { fadeIn(tween(240)) },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { fadeOut(tween(180)) }
    ) {
        composable(Screen.Home.route) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.factory(appContainer.repository))
            HomeScreen(
                viewModel = vm,
                bottomBarPadding = bottomBarPadding,
                onMovieClick = { id -> navController.navigate(Screen.MovieDetails.createRoute(id)) },
                onTvClick = { id -> navController.navigate(Screen.TvDetails.createRoute(id)) },
                onWatchTrailerClick = { id, title ->
                    navController.navigate(Screen.TrailerPlayer.createRoute(MediaType.MOVIE, id, title))
                },
                onSearchClick = { navController.navigate(Screen.Search.route) },
                onSettingsClick = { navController.navigate(Screen.Settings.route) }
            )
        }

        composable(Screen.Movies.route) {
            val vm: MoviesViewModel = viewModel(factory = MoviesViewModel.factory(appContainer.repository))
            MoviesScreen(
                viewModel = vm,
                bottomBarPadding = bottomBarPadding,
                onMovieClick = { id -> navController.navigate(Screen.MovieDetails.createRoute(id)) },
                onSearchClick = { navController.navigate(Screen.Search.route) }
            )
        }

        composable(Screen.TvShows.route) {
            val vm: TvShowsViewModel = viewModel(factory = TvShowsViewModel.factory(appContainer.repository))
            TvShowsScreen(
                viewModel = vm,
                bottomBarPadding = bottomBarPadding,
                onTvClick = { id -> navController.navigate(Screen.TvDetails.createRoute(id)) },
                onSearchClick = { navController.navigate(Screen.Search.route) }
            )
        }

        composable(Screen.Favorites.route) {
            val vm: FavoritesViewModel = viewModel(factory = FavoritesViewModel.factory(appContainer.repository))
            FavoritesScreen(
                viewModel = vm,
                bottomBarPadding = bottomBarPadding,
                onMovieClick = { id -> navController.navigate(Screen.MovieDetails.createRoute(id)) },
                onTvClick = { id -> navController.navigate(Screen.TvDetails.createRoute(id)) },
                onExploreClick = {
                    navController.navigate(Screen.Home.route) {
                        launchSingleTop = true
                    }
                },
                onSettingsClick = { navController.navigate(Screen.Settings.route) }
            )
        }

        composable(
            route = Screen.MovieDetails.route,
            arguments = listOf(navArgument("movieId") { type = NavType.IntType }),
            enterTransition = { slideInHorizontally(tween(260)) { it / 5 } + fadeIn(tween(260)) },
            popExitTransition = { slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(220)) }
        ) { entry ->
            val movieId = entry.arguments?.getInt("movieId") ?: return@composable
            val vm: MovieDetailsViewModel = viewModel(
                key = "movie_$movieId",
                factory = MovieDetailsViewModel.factory(movieId, appContainer.repository)
            )
            MovieDetailsScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() },
                onMovieClick = { id -> navController.navigate(Screen.MovieDetails.createRoute(id)) },
                onWatchTrailerClick = { title ->
                    navController.navigate(Screen.TrailerPlayer.createRoute(MediaType.MOVIE, movieId, title))
                }
            )
        }

        composable(
            route = Screen.TvDetails.route,
            arguments = listOf(navArgument("tvId") { type = NavType.IntType }),
            enterTransition = { slideInHorizontally(tween(260)) { it / 5 } + fadeIn(tween(260)) },
            popExitTransition = { slideOutHorizontally(tween(220)) { it / 5 } + fadeOut(tween(220)) }
        ) { entry ->
            val tvId = entry.arguments?.getInt("tvId") ?: return@composable
            val vm: TvDetailsViewModel = viewModel(
                key = "tv_$tvId",
                factory = TvDetailsViewModel.factory(tvId, appContainer.repository)
            )
            TvDetailsScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() },
                onTvClick = { id -> navController.navigate(Screen.TvDetails.createRoute(id)) },
                onWatchTrailerClick = { title ->
                    navController.navigate(Screen.TrailerPlayer.createRoute(MediaType.TV, tvId, title))
                }
            )
        }

        composable(
            route = Screen.TrailerPlayer.route,
            arguments = listOf(
                navArgument("mediaType") { type = NavType.StringType },
                navArgument("mediaId") { type = NavType.IntType },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { entry ->
            val mediaType = MediaType.fromApiValue(entry.arguments?.getString("mediaType")) ?: MediaType.MOVIE
            val mediaId = entry.arguments?.getInt("mediaId") ?: return@composable
            val title = entry.arguments?.getString("title").orEmpty()
            val vm: TrailerPlayerViewModel = viewModel(
                key = "trailer_${mediaType.apiValue}_$mediaId",
                factory = TrailerPlayerViewModel.factory(mediaType, mediaId, appContainer.repository)
            )
            TrailerPlayerScreen(
                title = title,
                viewModel = vm,
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.Search.route) {
            val vm: SearchViewModel = viewModel(factory = SearchViewModel.factory(appContainer.repository))
            SearchScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() },
                onMovieClick = { id -> navController.navigate(Screen.MovieDetails.createRoute(id)) },
                onTvClick = { id -> navController.navigate(Screen.TvDetails.createRoute(id)) }
            )
        }

        composable(Screen.Settings.route) {
            val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(appContainer))
            SettingsScreen(
                viewModel = vm,
                onBackClick = { navController.popBackStack() }
            )
        }
    }
}
