package com.personal.moviebox.storage

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.personal.moviebox.api.LocalMovieApi
import com.personal.moviebox.model.Movie

object DownloadTracker {
    private const val PREF_NAME = "moviebox_download_prefs"
    private const val KEY_DOWNLOADED_IDS = "downloaded_movie_ids"

    fun startDownload(context: Context, movie: Movie): Long {
        val fileName = "${movie.title.replace(" ", "_")}.mp4"
        val request = DownloadManager.Request(Uri.parse(movie.downloadUrl))
            .setTitle(movie.title)
            .setDescription("Downloading full movie...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_MOVIES, "MovieBox/$fileName")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = dm.enqueue(request)

        saveDownloadedMovieId(context, movie.id)
        return downloadId
    }

    private fun saveDownloadedMovieId(context: Context, movieId: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_DOWNLOADED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add(movieId)
        prefs.edit().putStringSet(KEY_DOWNLOADED_IDS, current).apply()
    }

    fun removeDownloadedMovie(context: Context, movieId: String) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_DOWNLOADED_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.remove(movieId)
        prefs.edit().putStringSet(KEY_DOWNLOADED_IDS, current).apply()
    }

    fun getDownloadedMovies(context: Context): List<Movie> {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val ids = prefs.getStringSet(KEY_DOWNLOADED_IDS, emptySet()) ?: emptySet()
        return LocalMovieApi.getAllMovies().filter { ids.contains(it.id) }
    }
}
