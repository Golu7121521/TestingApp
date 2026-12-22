package com.personal.moviebox.storage

import android.content.Context
import com.personal.moviebox.model.Movie
import org.json.JSONArray

object PlaylistManager {
    private const val PREF_NAME = "moviebox_playlist_v2"
    private const val KEY_JSON = "playlist_movies_json"

    fun isInPlaylist(context: Context, movieId: String): Boolean {
        return getPlaylistMovies(context).any { it.id == movieId }
    }

    fun togglePlaylist(context: Context, movie: Movie): Boolean {
        val current = getPlaylistMovies(context).toMutableList()
        val existingIndex = current.indexOfFirst { it.id == movie.id }
        val added = if (existingIndex >= 0) {
            current.removeAt(existingIndex)
            false
        } else {
            current.add(0, movie)
            true
        }
        saveList(context, current)
        return added
    }

    fun getPlaylistMovies(context: Context): List<Movie> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_JSON, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<Movie>()
            for (i in 0 until arr.length()) {
                list.add(Movie.fromJson(arr.getJSONObject(i)))
            }
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun saveList(context: Context, list: List<Movie>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, arr.toString())
            .apply()
    }
}
