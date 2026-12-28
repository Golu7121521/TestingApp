package com.audiostudio.pro

import com.audiostudio.pro.audio.TimelineEditorEngine
import com.audiostudio.pro.domain.model.AudioClip
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.AudioTrackModel
import com.audiostudio.pro.domain.model.TimeSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineEditorEngineTest {

    private fun sampleProject(): AudioProject {
        val clip = AudioClip(
            id = "clip-1",
            trackId = "track-1",
            name = "Lead",
            sourceFilePath = "/tmp/sample.wav",
            startPositionMs = 0L,
            trimStartMs = 0L,
            trimEndMs = 10_000L,
            sourceDurationMs = 10_000L
        )
        val track = AudioTrackModel(
            id = "track-1",
            projectId = "proj-1",
            name = "Track 1",
            clips = listOf(clip)
        )
        return AudioProject(id = "proj-1", name = "Test", tracks = listOf(track))
    }

    @Test
    fun splitClipAtPlayhead_createsTwoAdjacentClips() {
        val engine = TimelineEditorEngine()
        val updated = engine.splitClipAtPlayhead(sampleProject(), "track-1", 4_000L)
        val clips = updated.tracks.first().clips
        assertEquals(2, clips.size)
        assertEquals(0L, clips[0].startPositionMs)
        assertEquals(4_000L, clips[0].effectiveDurationMs)
        assertEquals(4_000L, clips[1].startPositionMs)
        assertEquals(6_000L, clips[1].effectiveDurationMs)
    }

    @Test
    fun cutCopyPasteAndUndoRedo_workDeterministically() {
        val engine = TimelineEditorEngine()
        val initial = sampleProject()
        engine.recordSnapshot(initial)

        val cutProj = engine.cutSelection(initial, "track-1", TimeSelection(2_000L, 5_000L))
        assertTrue(engine.hasClipboard)
        assertEquals(2, cutProj.tracks.first().clips.size)

        val pastedProj = engine.pasteAtPlayhead(cutProj, "track-1", 10_000L)
        assertEquals(3, pastedProj.tracks.first().clips.size)

        val undone = engine.undo(pastedProj)!!
        assertEquals(1, undone.tracks.first().clips.size)
        assertTrue(engine.canRedo)

        val redone = engine.redo(undone)!!
        assertEquals(3, redone.tracks.first().clips.size)
        assertFalse(engine.canRedo)
    }

    @Test
    fun trimAndDuplicateClip_adjustBoundsProperly() {
        val engine = TimelineEditorEngine()
        val trimmed = engine.trimClipStartToPlayhead(sampleProject(), "track-1", 2_000L)
        val clip = trimmed.tracks.first().clips.first()
        assertEquals(2_000L, clip.startPositionMs)
        assertEquals(8_000L, clip.effectiveDurationMs)

        val duped = engine.duplicateClip(trimmed, "track-1", clip.id)
        assertEquals(2, duped.tracks.first().clips.size)
        assertEquals(10_000L, duped.tracks.first().clips[1].startPositionMs)
    }
}
