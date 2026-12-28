package com.premiumott.app.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "library_items")
data class LibraryItemEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseYear: String?,
    val rating: String?,
    val inWatchlist: Boolean,
    val isFavorite: Boolean,
    val updatedAt: Long
)
