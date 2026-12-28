package com.audiostudio.pro.audio

import com.audiostudio.pro.domain.model.AudioClip
import com.audiostudio.pro.domain.model.AudioProject
import com.audiostudio.pro.domain.model.AudioTrackModel
import com.audiostudio.pro.domain.model.EffectChainConfig
import com.audiostudio.pro.domain.model.TimeSelection
import com.audiostudio.pro.effects.RealTimeDspChain
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.PI

class TimelineEditorEngine {

    private val undoStack = ArrayDeque<AudioProject>()
    private val redoStack = ArrayDeque<AudioProject>()
    private var clipboardClip: AudioClip? = null
    private val maxHistory = 40

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val hasClipboard: Boolean get() = clipboardClip != null

    fun recordSnapshot(current: AudioProject) {
        if (undoStack.size >= maxHistory) undoStack.removeFirst()
        undoStack.addLast(current)
        redoStack.clear()
    }

    fun undo(current: AudioProject): AudioProject? {
        val prev = undoStack.removeLastOrNull() ?: return null
        redoStack.addLast(current)
        return prev
    }

    fun redo(current: AudioProject): AudioProject? {
        val next = redoStack.removeLastOrNull() ?: return null
        undoStack.addLast(current)
        return next
    }

    fun clearHistory() {
        undoStack.clear()
        redoStack.clear()
    }

    fun copySelection(project: AudioProject, trackId: String, selection: TimeSelection): Boolean {
        val track = project.tracks.find { it.id == trackId } ?: return false
        val target = findClipAtOrOverlapping(track, selection) ?: return false
        val subStart = if (selection.isValid) {
            (selection.startMs - target.startPositionMs).coerceIn(0L, target.effectiveDurationMs)
        } else 0L
        val subEnd = if (selection.isValid) {
            (selection.endMs - target.startPositionMs).coerceIn(subStart, target.effectiveDurationMs)
        } else target.effectiveDurationMs
        if (subEnd <= subStart) return false

        clipboardClip = target.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = target.trimStartMs + subStart,
            trimEndMs = target.trimStartMs + subEnd
        )
        return true
    }

    fun cutSelection(project: AudioProject, trackId: String, selection: TimeSelection): AudioProject {
        copySelection(project, trackId, selection)
        return deleteSelection(project, trackId, selection)
    }

    fun pasteAtPlayhead(project: AudioProject, trackId: String, playheadMs: Long): AudioProject {
        val clip = clipboardClip ?: return project
        val pasted = clip.copy(
            id = UUID.randomUUID().toString(),
            trackId = trackId,
            name = "${clip.name} (Pasted)",
            startPositionMs = playheadMs.coerceAtLeast(0L)
        )
        return updateTrack(project, trackId) { track ->
            track.copy(clips = (track.clips + pasted).sortedBy { it.startPositionMs })
        }
    }

    fun deleteSelection(project: AudioProject, trackId: String, selection: TimeSelection): AudioProject {
        if (!selection.isValid) return project
        return updateTrack(project, trackId) { track ->
            val updatedClips = mutableListOf<AudioClip>()
            for (clip in track.clips) {
                val cStart = clip.startPositionMs
                val cEnd = clip.endPositionMs
                when {
                    // Disjoint
                    cEnd <= selection.startMs || cStart >= selection.endMs -> updatedClips.add(clip)
                    // Entirely inside selection -> deleted
                    cStart >= selection.startMs && cEnd <= selection.endMs -> Unit
                    // Selection cuts middle -> split into two clips
                    selection.startMs > cStart && selection.endMs < cEnd -> {
                        val leftLen = selection.startMs - cStart
                        val rightOffset = selection.endMs - cStart
                        updatedClips.add(
                            clip.copy(
                                trimEndMs = clip.trimStartMs + leftLen
                            )
                        )
                        updatedClips.add(
                            clip.copy(
                                id = UUID.randomUUID().toString(),
                                startPositionMs = selection.endMs,
                                trimStartMs = clip.trimStartMs + rightOffset
                            )
                        )
                    }
                    // Overlaps start of clip
                    selection.endMs > cStart && selection.endMs < cEnd -> {
                        val delta = selection.endMs - cStart
                        updatedClips.add(
                            clip.copy(
                                startPositionMs = selection.endMs,
                                trimStartMs = clip.trimStartMs + delta
                            )
                        )
                    }
                    // Overlaps end of clip
                    selection.startMs > cStart && selection.startMs < cEnd -> {
                        val keepLen = selection.startMs - cStart
                        updatedClips.add(
                            clip.copy(trimEndMs = clip.trimStartMs + keepLen)
                        )
                    }
                }
            }
            track.copy(clips = updatedClips.sortedBy { it.startPositionMs })
        }
    }

    fun splitClipAtPlayhead(project: AudioProject, trackId: String, playheadMs: Long): AudioProject {
        return updateTrack(project, trackId) { track ->
            val updated = mutableListOf<AudioClip>()
            for (clip in track.clips) {
                if (playheadMs > clip.startPositionMs + 50 && playheadMs < clip.endPositionMs - 50) {
                    val splitOffset = playheadMs - clip.startPositionMs
                    val left = clip.copy(trimEndMs = clip.trimStartMs + splitOffset)
                    val right = clip.copy(
                        id = UUID.randomUUID().toString(),
                        name = "${clip.name} (Part 2)",
                        startPositionMs = playheadMs,
                        trimStartMs = clip.trimStartMs + splitOffset
                    )
                    updated.add(left)
                    updated.add(right)
                } else {
                    updated.add(clip)
                }
            }
            track.copy(clips = updated.sortedBy { it.startPositionMs })
        }
    }

    fun trimClipStartToPlayhead(project: AudioProject, trackId: String, playheadMs: Long): AudioProject {
        return updateTrack(project, trackId) { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (playheadMs > clip.startPositionMs && playheadMs < clip.endPositionMs - 50) {
                        val delta = playheadMs - clip.startPositionMs
                        clip.copy(
                            startPositionMs = playheadMs,
                            trimStartMs = clip.trimStartMs + delta
                        )
                    } else clip
                }
            )
        }
    }

    fun trimClipEndToPlayhead(project: AudioProject, trackId: String, playheadMs: Long): AudioProject {
        return updateTrack(project, trackId) { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (playheadMs > clip.startPositionMs + 50 && playheadMs < clip.endPositionMs) {
                        val newLen = playheadMs - clip.startPositionMs
                        clip.copy(trimEndMs = clip.trimStartMs + newLen)
                    } else clip
                }
            )
        }
    }

    fun duplicateClip(project: AudioProject, trackId: String, clipId: String): AudioProject {
        return updateTrack(project, trackId) { track ->
            val target = track.clips.find { it.id == clipId } ?: return@updateTrack track
            val dup = target.copy(
                id = UUID.randomUUID().toString(),
                name = "${target.name} (Copy)",
                startPositionMs = target.endPositionMs
            )
            track.copy(clips = (track.clips + dup).sortedBy { it.startPositionMs })
        }
    }

    fun repositionClip(project: AudioProject, trackId: String, clipId: String, newStartMs: Long): AudioProject {
        return updateTrack(project, trackId) { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) clip.copy(startPositionMs = newStartMs.coerceAtLeast(0L))
                    else clip
                }.sortedBy { it.startPositionMs }
            )
        }
    }

    /**
     * Mixes all active tracks in chunks into a single stereo WAV file without loading entire files into RAM.
     */
    fun renderProjectMixdownToWav(
        project: AudioProject,
        effectConfig: EffectChainConfig,
        outputWav: File,
        targetSampleRate: Int = project.sampleRate,
        targetChannels: Int = 2,
        targetBitDepth: Int = 16,
        isCancelled: () -> Boolean = { false },
        onProgress: (Float) -> Unit = {}
    ): Result<File> = runCatching {
        val totalDurationMs = project.totalDurationMs
        require(totalDurationMs > 0) { "Project timeline has no audio clips to render." }

        val anySolo = project.tracks.any { it.isSolo }
        val activeTracks = project.tracks.filter { track ->
            if (anySolo) track.isSolo else !track.isMuted
        }
        require(activeTracks.isNotEmpty()) { "All tracks are muted. Unmute at least one track." }

        val clipHeaders = mutableMapOf<String, WavHeaderInfo>()
        for (track in activeTracks) {
            for (clip in track.clips) {
                val f = File(clip.sourceFilePath)
                if (f.exists()) {
                    WavFileCodec.parseHeader(f)?.let { clipHeaders[clip.id] = it }
                }
            }
        }

        val totalFrames = ((totalDurationMs * targetSampleRate) / 1000L).coerceAtLeast(1L)
        val chunkFrames = 4096
        val dspChain = RealTimeDspChain(targetSampleRate)
        val bytesPerSample = if (targetBitDepth == 24) 3 else 2
        val totalPcmBytes = totalFrames * targetChannels * bytesPerSample

        outputWav.parentFile?.mkdirs()
        BufferedOutputStream(FileOutputStream(outputWav), 32768).use { bos ->
            bos.write(WavFileCodec.buildWavHeader(totalPcmBytes, targetSampleRate, targetChannels, targetBitDepth))

            var currentFrame = 0L
            val mixBuffer = FloatArray(chunkFrames * 2)
            val monoOut = FloatArray(chunkFrames)

            while (currentFrame < totalFrames) {
                if (isCancelled()) error("Export cancelled by user.")
                val framesThisChunk = chunkFrames.toLong().coerceAtMost(totalFrames - currentFrame).toInt()
                mixBuffer.fill(0f, 0, framesThisChunk * 2)

                val chunkStartMs = (currentFrame * 1000L) / targetSampleRate
                val chunkEndMs = ((currentFrame + framesThisChunk) * 1000L) / targetSampleRate

                for (track in activeTracks) {
                    val panAngle = ((track.pan.coerceIn(-1f, 1f) + 1f) * 0.25f) * PI
                    val gainL = (cos(panAngle) * track.volume).toFloat()
                    val gainR = (sin(panAngle) * track.volume).toFloat()

                    for (clip in track.clips) {
                        if (clip.endPositionMs <= chunkStartMs || clip.startPositionMs >= chunkEndMs) continue
                        val header = clipHeaders[clip.id] ?: continue
                        val clipFile = File(clip.sourceFilePath)

                        val clipStartFrame = (clip.startPositionMs * targetSampleRate) / 1000L
                        val clipEndFrame = (clip.endPositionMs * targetSampleRate) / 1000L
                        val overlapStart = maxOf(currentFrame, clipStartFrame)
                        val overlapEnd = minOf(currentFrame + framesThisChunk, clipEndFrame)
                        val overlapFrames = (overlapEnd - overlapStart).toInt()
                        if (overlapFrames <= 0) continue

                        val srcOffsetFrames = ((clip.trimStartMs * header.sampleRate) / 1000L) +
                            (((overlapStart - clipStartFrame) * header.sampleRate) / targetSampleRate)
                        val srcFramesNeeded = ((overlapFrames.toLong() * header.sampleRate) / targetSampleRate)
                            .toInt().coerceAtLeast(1)

                        val clipAudio = WavFileCodec.readPcm16RangeAsFloatStereo(
                            clipFile, header, srcOffsetFrames, srcFramesNeeded
                        )

                        val destOffset = (overlapStart - currentFrame).toInt()
                        for (i in 0 until overlapFrames) {
                            val srcIdx = ((i.toLong() * srcFramesNeeded) / overlapFrames)
                                .toInt().coerceIn(0, srcFramesNeeded - 1)
                            mixBuffer[(destOffset + i) * 2] += clipAudio[srcIdx * 2] * gainL
                            mixBuffer[(destOffset + i) * 2 + 1] += clipAudio[srcIdx * 2 + 1] * gainR
                        }
                    }
                }

                dspChain.processBuffer(mixBuffer, framesThisChunk, effectConfig)

                if (targetChannels == 1) {
                    for (i in 0 until framesThisChunk) {
                        monoOut[i] = ((mixBuffer[i * 2] + mixBuffer[i * 2 + 1]) * 0.5f).coerceIn(-1f, 1f)
                    }
                    WavFileCodec.writeFloatBufferToStream(bos, monoOut, framesThisChunk, targetBitDepth)
                } else {
                    WavFileCodec.writeFloatBufferToStream(bos, mixBuffer, framesThisChunk * 2, targetBitDepth)
                }

                currentFrame += framesThisChunk
                onProgress((currentFrame.toFloat() / totalFrames).coerceIn(0f, 1f))
            }
            bos.flush()
        }
        outputWav
    }

    private fun updateTrack(
        project: AudioProject,
        trackId: String,
        transform: (AudioTrackModel) -> AudioTrackModel
    ): AudioProject {
        return project.copy(
            updatedAt = System.currentTimeMillis(),
            tracks = project.tracks.map { if (it.id == trackId) transform(it) else it }
        )
    }

    private fun findClipAtOrOverlapping(track: AudioTrackModel, selection: TimeSelection): AudioClip? {
        if (!selection.isValid) return track.clips.firstOrNull()
        return track.clips.firstOrNull { clip ->
            clip.endPositionMs > selection.startMs && clip.startPositionMs < selection.endMs
        }
    }
}
