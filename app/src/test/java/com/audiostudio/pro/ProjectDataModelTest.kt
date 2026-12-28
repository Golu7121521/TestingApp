package com.audiostudio.pro

import com.audiostudio.pro.domain.model.AudioClip
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.AudioTrackModel
import com.audiostudio.pro.utils.AudioTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectDataModelTest {

    @Test
    fun projectTotalDuration_computesMaxAcrossAllTracks() {
        val track1 = AudioTrackModel(
            id = "t1",
            projectId = "p1",
            name = "Drums",
            clips = listOf(
                AudioClip(
                    trackId = "t1",
                    name = "Loop",
                    sourceFilePath = "/tmp/a.wav",
                    startPositionMs = 1_000L,
                    trimStartMs = 0L,
                    trimEndMs = 4_000L,
                    sourceDurationMs = 4_000L
                )
            )
        )
        val track2 = AudioTrackModel(
            id = "t2",
            projectId = "p1",
            name = "Vocal",
            clips = listOf(
                AudioClip(
                    trackId = "t2",
                    name = "Verse",
                    sourceFilePath = "/tmp/b.wav",
                    startPositionMs = 3_000L,
                    trimStartMs = 1_000L,
                    trimEndMs = 9_000L,
                    sourceDurationMs = 10_000L
                )
            )
        )
        val project = AudioProject(id = "p1", name = "Mix", tracks = listOf(track1, track2))
        assertEquals(11_000L, project.totalDurationMs)
    }

    @Test
    fun timeUtils_formatsTimecodesAndFileSizes() {
        assertEquals("01:05.25", AudioTimeUtils.formatTimecode(65_250L))
        assertEquals("02:30", AudioTimeUtils.formatDurationShort(150_000L))
        assertEquals("1.00 MB", AudioTimeUtils.formatFileSize(1024L * 1024L))
    }
}
