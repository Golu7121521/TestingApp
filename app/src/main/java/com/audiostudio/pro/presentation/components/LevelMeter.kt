package com.audiostudio.pro.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import com.audiostudio.pro.ui.theme.StudioAmber
import com.audiostudio.pro.ui.theme.StudioCoral
import com.audiostudio.pro.ui.theme.StudioCyan
import com.audiostudio.pro.ui.theme.StudioEmerald
import java.util.Locale

@Composable
fun InputLevelMeter(
    levelDb: Float,
    modifier: Modifier = Modifier
) {
    val normalized = ((levelDb + 60f) / 60f).coerceIn(0f, 1f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Input Level", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.weight(1f))
            Text(
                text = String.format(Locale.US, "%.1f dBFS", levelDb),
                style = MaterialTheme.typography.labelMedium,
                color = if (levelDb > -3f) StudioCoral else StudioCyan
            )
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF0B0D12))
        ) {
            val segments = 32
            val segW = size.width / segments
            val activeCount = (normalized * segments).toInt()
            for (i in 0 until segments) {
                val color = when {
                    i >= activeCount -> Color(0xFF202736)
                    i > segments * 0.85 -> StudioCoral
                    i > segments * 0.65 -> StudioAmber
                    else -> StudioEmerald
                }
                drawRect(
                    color = color,
                    topLeft = Offset(i * segW + 2f, 2f),
                    size = Size((segW - 4f).coerceAtLeast(2f), size.height - 4f)
                )
            }
        }
    }
}

@Composable
fun LiveRecordingWaveform(
    peaks: List<Float>,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(110.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
        val midY = size.height / 2f
        drawLine(
            color = Color(0xFF2D3648),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.5f
        )
        if (peaks.isEmpty()) return@Canvas
        val barWidth = (size.width / 140f).coerceAtLeast(2f)
        peaks.forEachIndexed { idx, amp ->
            val h = amp.coerceIn(0.03f, 1f) * (size.height * 0.45f)
            val x = idx * barWidth
            drawLine(
                color = StudioCoral,
                start = Offset(x, midY - h),
                end = Offset(x, midY + h),
                strokeWidth = (barWidth * 0.7f).coerceAtLeast(1.5f)
            )
        }
    }
}
