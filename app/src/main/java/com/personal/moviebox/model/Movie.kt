package com.personal.moviebox.model

import org.json.JSONObject
import java.io.Serializable

data class Movie(
    val id: String,
    val title: String,
    val year: String,
    val genre: String,
    val rating: String,
    val duration: String,
    val description: String,
    val posterUrl: String,
    val imdbId: String = "",
    val trailerKey: String = ""
) : Serializable {

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("year", year)
        put("genre", genre)
        put("rating", rating)
        put("duration", duration)
        put("description", description)
        put("posterUrl", posterUrl)
        put("imdbId", imdbId)
        put("trailerKey", trailerKey)
    }

    companion object {
        fun fromJson(obj: JSONObject): Movie = Movie(
            id = obj.optString("id"),
            title = obj.optString("title", "Unknown"),
            year = obj.optString("year", ""),
            genre = obj.optString("genre", "Movie"),
            rating = obj.optString("rating", "0.0"),
            duration = obj.optString("duration", ""),
            description = obj.optString("description", ""),
            posterUrl = obj.optString("posterUrl", ""),
            imdbId = obj.optString("imdbId", ""),
            trailerKey = obj.optString("trailerKey", "")
        )
    }
}
