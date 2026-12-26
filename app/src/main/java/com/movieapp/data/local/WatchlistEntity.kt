package com.movieapp.data.local

import androidx.room.Entity

@Entity(
    tableName = "watchlist",
    primaryKeys = ["id", "mediaType"]
)
data class WatchlistEntity(
    val id: Int,
    val mediaType: String,
    val title: String,
    val overview: String,
    val posterPath: String?,
    val backdropPath: String?,
    val releaseDate: String,
    val voteAverage: Double,
    val addedAt: Long
)
