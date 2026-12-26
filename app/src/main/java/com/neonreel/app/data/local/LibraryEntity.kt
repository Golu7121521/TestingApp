package com.neonreel.app.data.local

import androidx.room.Entity
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType

@Entity(
    tableName = "library_items",
    primaryKeys = ["id", "mediaType"]
)
data class LibraryEntity(
    val id: Int,
    val mediaType: String,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String?,
    val rating: Double,
    val isWatchlist: Boolean,
    val isFavorite: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = id,
        mediaType = MediaType.fromApi(mediaType),
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        rating = rating
    )
}
