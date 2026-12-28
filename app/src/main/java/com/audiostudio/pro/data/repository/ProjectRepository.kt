package com.audiostudio.pro.data.repository

import com.audiostudio.pro.audio.WaveformGenerator
import com.audiostudio.pro.data.local.AudioStudioDao
import com.audiostudio.pro.data.local.ClipEntity
import com.audiostudio.pro.data.local.ProjectEntity
import com.audiostudio.pro.data.local.RecentFileEntity
import com.audiostudio.pro.data.local.TrackEntity
import com.audiostudio.pro.domain.model.AudioClip
import com.audiostudio.pro.domain.model.AudioMetadata
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.AudioTrackModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ProjectRepository(
    private val dao: AudioStudioDao,
    private val waveformGenerator: WaveformGenerator
) {

    fun observeProjectSummaries(): Flow<List<AudioProject>> {
        return dao.observeProjects().map { list ->
            list.map { entity ->
                AudioProject(
                    id = entity.id,
                    name = entity.name,
                    sampleRate = entity.sampleRate,
                    createdAt = entity.createdAt,
                    updatedAt = entity.updatedAt
                )
            }
        }
    }

    fun observeRecentFiles(): Flow<List<AudioMetadata>> {
        return dao.observeRecentFiles().map { list ->
            list.map {
                AudioMetadata(
                    fileName = it.fileName,
                    format = it.format,
                    durationMs = it.durationMs,
                    sampleRate = it.sampleRate,
                    channelCount = it.channelCount,
                    fileSizeBytes = it.fileSizeBytes,
                    localWavPath = it.localWavPath
                )
            }
        }
    }

    suspend fun recordRecentFile(metadata: AudioMetadata) = withContext(Dispatchers.IO) {
        dao.upsertRecentFile(
            RecentFileEntity(
                id = UUID.randomUUID().toString(),
                fileName = metadata.fileName,
                format = metadata.format,
                durationMs = metadata.durationMs,
                sampleRate = metadata.sampleRate,
                channelCount = metadata.channelCount,
                fileSizeBytes = metadata.fileSizeBytes,
                localWavPath = metadata.localWavPath,
                importedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun createProject(name: String, sampleRate: Int = 44100): AudioProject =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val projectId = UUID.randomUUID().toString()
            val defaultTrack = AudioTrackModel(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = "Track 1",
                orderIndex = 0,
                colorHex = 0xFF00E5FF
            )
            val project = AudioProject(
                id = projectId,
                name = name.ifBlank { "Untitled Project" },
                sampleRate = sampleRate,
                createdAt = now,
                updatedAt = now,
                tracks = listOf(defaultTrack)
            )
            saveProject(project, markDirty = false)
            project
        }

    suspend fun loadProject(projectId: String): AudioProject? = withContext(Dispatchers.IO) {
        val entity = dao.getProjectById(projectId) ?: return@withContext null
        val trackEntities = dao.getTracksForProject(projectId)
        val tracks = trackEntities.map { t ->
            val clips = dao.getClipsForTrack(t.id).map { c ->
                val peaks = if (File(c.sourceFilePath).exists()) {
                    waveformGenerator.extractPeaks(File(c.sourceFilePath), bucketCount = 160)
                } else {
                    emptyList()
                }
                AudioClip(
                    id = c.id,
                    trackId = c.trackId,
                    name = c.name,
                    sourceFilePath = c.sourceFilePath,
                    startPositionMs = c.startPositionMs,
                    trimStartMs = c.trimStartMs,
                    trimEndMs = c.trimEndMs,
                    sourceDurationMs = c.sourceDurationMs,
                    sampleRate = c.sampleRate,
                    channels = c.channels,
                    waveformPeaks = peaks
                )
            }
            AudioTrackModel(
                id = t.id,
                projectId = t.projectId,
                name = t.name,
                orderIndex = t.orderIndex,
                volume = t.volume,
                pan = t.pan,
                isMuted = t.isMuted,
                isSolo = t.isSolo,
                colorHex = t.colorHex,
                clips = clips
            )
        }
        AudioProject(
            id = entity.id,
            name = entity.name,
            sampleRate = entity.sampleRate,
            createdAt = entity.createdAt,
            updatedAt = entity.updatedAt,
            tracks = tracks
        )
    }

    suspend fun saveProject(project: AudioProject, markDirty: Boolean = false) =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val projectEntity = ProjectEntity(
                id = project.id,
                name = project.name,
                sampleRate = project.sampleRate,
                createdAt = project.createdAt,
                updatedAt = now,
                hasUnsavedRecovery = markDirty
            )
            val trackEntities = project.tracks.mapIndexed { idx, t ->
                TrackEntity(
                    id = t.id,
                    projectId = project.id,
                    name = t.name,
                    orderIndex = idx,
                    volume = t.volume,
                    pan = t.pan,
                    isMuted = t.isMuted,
                    isSolo = t.isSolo,
                    colorHex = t.colorHex
                )
            }
            val clipEntities = project.tracks.flatMap { t ->
                t.clips.map { c ->
                    ClipEntity(
                        id = c.id,
                        trackId = t.id,
                        name = c.name,
                        sourceFilePath = c.sourceFilePath,
                        startPositionMs = c.startPositionMs,
                        trimStartMs = c.trimStartMs,
                        trimEndMs = c.trimEndMs,
                        sourceDurationMs = c.sourceDurationMs,
                        sampleRate = c.sampleRate,
                        channels = c.channels
                    )
                }
            }
            dao.saveFullProject(projectEntity, trackEntities, clipEntities)
        }

    suspend fun renameProject(projectId: String, newName: String) = withContext(Dispatchers.IO) {
        dao.renameProject(projectId, newName.trim(), System.currentTimeMillis())
    }

    suspend fun duplicateProject(projectId: String): AudioProject? = withContext(Dispatchers.IO) {
        val original = loadProject(projectId) ?: return@withContext null
        val newProjectId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        val duplicatedTracks = original.tracks.map { track ->
            val newTrackId = UUID.randomUUID().toString()
            track.copy(
                id = newTrackId,
                projectId = newProjectId,
                clips = track.clips.map { clip ->
                    clip.copy(
                        id = UUID.randomUUID().toString(),
                        trackId = newTrackId
                    )
                }
            )
        }
        val copy = original.copy(
            id = newProjectId,
            name = "${original.name} (Copy)",
            createdAt = now,
            updatedAt = now,
            tracks = duplicatedTracks
        )
        saveProject(copy, markDirty = false)
        copy
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(projectId)
    }

    suspend fun getRecoverableProjectId(): String? = withContext(Dispatchers.IO) {
        dao.getRecoverableProject()?.id
    }

    suspend fun clearRecoveryFlag(projectId: String) = withContext(Dispatchers.IO) {
        dao.markProjectRecoveryState(projectId, false, System.currentTimeMillis())
    }
}
