package com.audiostudio.pro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AudioStudioDao {

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: String): ProjectEntity?

    @Query("SELECT * FROM projects WHERE hasUnsavedRecovery = 1 ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getRecoverableProject(): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Query("UPDATE projects SET name = :newName, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun renameProject(projectId: String, newName: String, updatedAt: Long)

    @Query("UPDATE projects SET hasUnsavedRecovery = :dirty, updatedAt = :updatedAt WHERE id = :projectId")
    suspend fun markProjectRecoveryState(projectId: String, dirty: Boolean, updatedAt: Long)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("SELECT * FROM tracks WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getTracksForProject(projectId: String): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>)

    @Query("DELETE FROM tracks WHERE projectId = :projectId")
    suspend fun deleteTracksForProject(projectId: String)

    @Query("SELECT * FROM clips WHERE trackId = :trackId ORDER BY startPositionMs ASC")
    suspend fun getClipsForTrack(trackId: String): List<ClipEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertClips(clips: List<ClipEntity>)

    @Transaction
    suspend fun saveFullProject(
        project: ProjectEntity,
        tracks: List<TrackEntity>,
        clips: List<ClipEntity>
    ) {
        upsertProject(project)
        deleteTracksForProject(project.id)
        if (tracks.isNotEmpty()) {
            upsertTracks(tracks)
        }
        if (clips.isNotEmpty()) {
            upsertClips(clips)
        }
    }

    @Query("SELECT * FROM recent_files ORDER BY importedAt DESC LIMIT 25")
    fun observeRecentFiles(): Flow<List<RecentFileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentFile(file: RecentFileEntity)

    @Query("DELETE FROM recent_files WHERE id = :id")
    suspend fun deleteRecentFile(id: String)
}
