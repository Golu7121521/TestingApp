package com.personal.moviebox.storage

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import com.personal.moviebox.model.Movie
import org.json.JSONArray

object DownloadTracker {
    private const val PREF_NAME = "moviebox_downloads_v2"
    private const val KEY_JSON = "downloaded_movies_json"

    fun startDownload(context: Context, movie: Movie, customUrl: String? = null): Long {
        val downloadUrl = if (!customUrl.isNullOrBlank()) customUrl else movie.posterUrl
        val ext = if (!customUrl.isNullOrBlank() && customUrl.endsWith(".mp4")) "mp4" else "jpg"
        val safeName = movie.title.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val fileName = "${safeName}.$ext"

        val request = DownloadManager.Request(Uri.parse(downloadUrl))
            .setTitle(movie.title)
            .setDescription("Downloading from MovieBox...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "MovieBox/$fileName")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = dm.enqueue(request)

        saveDownloadedMovie(context, movie)
        return downloadId
    }

    private fun saveDownloadedMovie(context: Context, movie: Movie) {
        val current = getDownloadedMovies(context).toMutableList()
        if (current.none { it.id == movie.id }) {
            current.add(0, movie)
            saveList(context, current)
        }
    }

    fun removeDownloadedMovie(context: Context, movieId: String) {
        val current = getDownloadedMovies(context).filterNot { it.id == movieId }
        saveList(context, current)
    }

    fun getDownloadedMovies(context: Context): List<Movie> {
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
