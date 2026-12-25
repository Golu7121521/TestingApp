package com.cineverse.movies.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.cineverse.movies.data.model.MediaCardItem
import com.cineverse.movies.data.model.MediaType

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val compositeKey: String,
    val mediaId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseYear: String,
    val rating: Double,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toMediaCardItem(): MediaCardItem = MediaCardItem(
        id = mediaId,
        title = title,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseYear = releaseYear,
        rating = rating,
        mediaType = MediaType.fromApiValue(mediaType) ?: MediaType.MOVIE
    )

    companion object {
        fun keyFor(mediaType: MediaType, mediaId: Int): String = "${mediaType.apiValue}_$mediaId"
    }
}
