package com.premiumott.app.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val streamUrl: String?,
    val episodeId: String?,
    val episodeTitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long
)
