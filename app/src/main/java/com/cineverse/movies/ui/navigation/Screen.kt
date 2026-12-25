package com.cineverse.movies.ui.navigation

import android.net.Uri
import com.cineverse.movies.data.model.MediaType

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Movies : Screen("movies")
    data object TvShows : Screen("tv_shows")
    data object Favorites : Screen("favorites")
    data object Search : Screen("search")
    data object Settings : Screen("settings")

    data object MovieDetails : Screen("movie_details/{movieId}") {
        fun createRoute(movieId: Int): String = "movie_details/$movieId"
    }

    data object TvDetails : Screen("tv_details/{tvId}") {
        fun createRoute(tvId: Int): String = "tv_details/$tvId"
    }

    data object TrailerPlayer : Screen("trailer_player/{mediaType}/{mediaId}?title={title}") {
        fun createRoute(mediaType: MediaType, mediaId: Int, title: String): String {
            val encodedTitle = Uri.encode(title)
            return "trailer_player/${mediaType.apiValue}/$mediaId?title=$encodedTitle"
        }
    }
}
