package com.neonreel.app.data.local

import androidx.room.Entity
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType

@Entity(
    tableName = "library_items",
    primaryKeys = ["tmdbId", "mediaType"]
)
data class LibraryItemEntity(
    val tmdbId: Int,
    val mediaType: String,
    val title: String,
    val posterPath: String?,
    val backdropPath: String?,
    val overview: String,
    val voteAverage: Double,
    val releaseDate: String?,
    val releaseYear: String?,
    val isWatchlist: Boolean,
    val isFavorite: Boolean,
    val updatedAt: Long
) {
    fun toMediaItem(): MediaItem = MediaItem(
        id = tmdbId,
        mediaType = MediaType.fromRoute(mediaType),
        title = title,
        overview = overview,
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate,
        releaseYear = releaseYear,
        voteAverage = voteAverage
    )
}
