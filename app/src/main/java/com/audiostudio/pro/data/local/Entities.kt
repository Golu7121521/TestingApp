package com.audiostudio.pro.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val sampleRate: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val hasUnsavedRecovery: Boolean = false
)

@Entity(
    tableName = "tracks",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val orderIndex: Int,
    val volume: Float,
    val pan: Float,
    val isMuted: Boolean,
    val isSolo: Boolean,
    val colorHex: Long
)

@Entity(
    tableName = "clips",
    foreignKeys = [
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("trackId")]
)
data class ClipEntity(
    @PrimaryKey val id: String,
    val trackId: String,
    val name: String,
    val sourceFilePath: String,
    val startPositionMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val sourceDurationMs: Long,
    val sampleRate: Int,
    val channels: Int
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val format: String,
    val durationMs: Long,
    val sampleRate: Int,
    val channelCount: Int,
    val fileSizeBytes: Long,
    val localWavPath: String,
    val importedAt: Long
)
