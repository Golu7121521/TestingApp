package com.audiostudio.pro.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.audiostudio.pro.domain.model.AudioClip
import com.audiostudio.pro.domain.model.AudioTrackModel
import com.audiostudio.pro.domain.model.TimeSelection
import com.audiostudio.pro.ui.theme.StudioAmber
import com.audiostudio.pro.ui.theme.StudioCyan
import com.audiostudio.pro.utils.AudioTimeUtils

@Composable
fun MultitrackWaveformTimeline(
    tracks: List<AudioTrackModel>,
    totalDurationMs: Long,
    playheadMs: Long,
    selection: TimeSelection,
    zoomLevel: Float,
    selectedTrackId: String?,
    selectedClipId: String?,
    onSeek: (Long) -> Unit,
    onSelectClip: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val displayDurationMs = totalDurationMs.coerceAtLeast(10_000L)
    val baseWidthDp = 340f
    val timelineWidthDp = (baseWidthDp * zoomLevel).coerceIn(320f, 3200f)
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp)
    ) {
        // Scrollable Timeline Ruler + Tracks
        Column(modifier = Modifier.horizontalScroll(scrollState)) {
            // Time Marker Ruler
            TimelineRuler(
                displayDurationMs = displayDurationMs,
                playheadMs = playheadMs,
                widthDp = timelineWidthDp,
                onSeek = onSeek
            )

            tracks.forEach { track ->
                val isTrackSelected = track.id == selectedTrackId
                TrackWaveformLane(
                    track = track,
                    displayDurationMs = displayDurationMs,
                    playheadMs = playheadMs,
                    selection = selection,
                    isTrackSelected = isTrackSelected,
                    selectedClipId = selectedClipId,
                    widthDp = timelineWidthDp,
                    onSeek = onSeek,
                    onSelectClip = onSelectClip
                )
            }
        }
    }
}

@Composable
private fun TimelineRuler(
    displayDurationMs: Long,
    playheadMs: Long,
    widthDp: Float,
    onSeek: (Long) -> Unit
) {
    val tickCount = 10
    Box(
        modifier = Modifier
            .width(widthDp.dp)
            .height(26.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(displayDurationMs) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width).coerceIn(0f, 1f)
                    onSeek((frac * displayDurationMs).toLong())
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stepX = size.width / tickCount
            for (i in 0..tickCount) {
                val x = i * stepX
                drawLine(
                    color = Color(0xFF54627A),
                    start = Offset(x, size.height * 0.45f),
                    end = Offset(x, size.height),
                    strokeWidth = 2f
                )
            }
            val playX = (playheadMs.toFloat() / displayDurationMs.toFloat()).coerceIn(0f, 1f) * size.width
            drawLine(
                color = StudioAmber,
                start = Offset(playX, 0f),
                end = Offset(playX, size.height),
                strokeWidth = 3f
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            for (i in 0 until 5) {
                val tMs = (displayDurationMs * i) / 5
                Text(
                    text = AudioTimeUtils.formatDurationShort(tMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TrackWaveformLane(
    track: AudioTrackModel,
    displayDurationMs: Long,
    playheadMs: Long,
    selection: TimeSelection,
    isTrackSelected: Boolean,
    selectedClipId: String?,
    widthDp: Float,
    onSeek: (Long) -> Unit,
    onSelectClip: (String, String) -> Unit
) {
    val waveColor = Color(track.colorHex)
    val bgColor = if (isTrackSelected) Color(0xFF1A2233) else Color(0xFF11151E)

    Box(
        modifier = Modifier
            .padding(top = 6.dp)
            .width(widthDp.dp)
            .height(82.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .pointerInput(track.clips, displayDurationMs) {
                detectTapGestures { offset ->
                    val clickedMs = ((offset.x / size.width).coerceIn(0f, 1f) * displayDurationMs).toLong()
                    onSeek(clickedMs)
                    val hitClip = track.clips.firstOrNull { clickedMs in it.startPositionMs..it.endPositionMs }
                    if (hitClip != null) {
                        onSelectClip(track.id, hitClip.id)
                    } else if (track.clips.isNotEmpty()) {
                        onSelectClip(track.id, track.clips.first().id)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val midY = size.height / 2f
            // Center zero-line
            drawLine(
                color = Color(0xFF293244),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1f
            )

            // Draw selection highlight
            if (selection.isValid) {
                val selStartX = (selection.startMs.toFloat() / displayDurationMs).coerceIn(0f, 1f) * size.width
                val selEndX = (selection.endMs.toFloat() / displayDurationMs).coerceIn(0f, 1f) * size.width
                drawRect(
                    color = StudioCyan.copy(alpha = 0.22f),
                    topLeft = Offset(selStartX, 0f),
                    size = Size((selEndX - selStartX).coerceAtLeast(2f), size.height)
                )
            }

            // Draw real waveform peaks for every clip on this track
            for (clip in track.clips) {
                drawClipWaveform(
                    clip = clip,
                    displayDurationMs = displayDurationMs,
                    color = if (track.isMuted) Color.Gray else waveColor,
                    isSelected = clip.id == selectedClipId
                )
            }

            // Playhead vertical line
            val playX = (playheadMs.toFloat() / displayDurationMs.toFloat()).coerceIn(0f, 1f) * size.width
            drawLine(
                color = StudioAmber,
                start = Offset(playX, 0f),
                end = Offset(playX, size.height),
                strokeWidth = 3f
            )
        }

        Text(
            text = "${track.name}${if (track.isMuted) " [M]" else ""}${if (track.isSolo) " [S]" else ""}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawClipWaveform(
    clip: AudioClip,
    displayDurationMs: Long,
    color: Color,
    isSelected: Boolean
) {
    val startX = (clip.startPositionMs.toFloat() / displayDurationMs).coerceIn(0f, 1f) * size.width
    val endX = (clip.endPositionMs.toFloat() / displayDurationMs).coerceIn(0f, 1f) * size.width
    val clipWidth = (endX - startX).coerceAtLeast(4f)
    val midY = size.height / 2f

    // Clip container
    drawRect(
        color = color.copy(alpha = if (isSelected) 0.24f else 0.12f),
        topLeft = Offset(startX, 16f),
        size = Size(clipWidth, size.height - 20f)
    )

    val peaks = clip.waveformPeaks
    if (peaks.isEmpty()) return

    val srcDur = clip.sourceDurationMs.coerceAtLeast(1L)
    val startIdx = ((clip.trimStartMs.toFloat() / srcDur) * peaks.size).toInt().coerceIn(0, peaks.size - 1)
    val endIdx = ((clip.trimEndMs.toFloat() / srcDur) * peaks.size).toInt().coerceIn(startIdx + 1, peaks.size)
    val visibleCount = (endIdx - startIdx).coerceAtLeast(1)
    val barStep = clipWidth / visibleCount

    for (i in 0 until visibleCount) {
        val amp = peaks[startIdx + i].coerceIn(0.02f, 1f)
        val halfBar = amp * ((size.height - 28f) * 0.48f)
        val x = startX + i * barStep
        drawLine(
            color = color,
            start = Offset(x, midY - halfBar),
            end = Offset(x, midY + halfBar),
            strokeWidth = barStep.coerceIn(1.5f, 4f)
        )
    }
}
