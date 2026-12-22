package com.personal.moviebox.storage

import android.content.Context
import com.personal.moviebox.api.LocalMovieApi
import com.personal.moviebox.model.Movie

object PlaylistManager {
    private const val PREF_NAME = "moviebox_playlist_prefs"
    private const val KEY_IDS = "playlist_movie_ids"

    fun isInPlaylist(context: Context, movieId: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val set = prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()
        return set.contains(movieId)
    }

    fun togglePlaylist(context: Context, movieId: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val added = if (current.contains(movieId)) {
            current.remove(movieId)
            false
        } else {
            current.add(movieId)
            true
        }
        prefs.edit().putStringSet(KEY_IDS, current).apply()
        return added
    }

    fun getPlaylistMovies(context: Context): List<Movie> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val ids = prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()
        return LocalMovieApi.getAllMovies().filter { ids.contains(it.id) }
    }
}
