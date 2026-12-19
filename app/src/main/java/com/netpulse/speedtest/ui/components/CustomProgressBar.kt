package com.netpulse.speedtest.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun CustomCanvasProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = motion.duration(220)),
        label = "progressBar"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
    ) {
        val radius = CornerRadius(size.height / 2f, size.height / 2f)
        // Background track
        drawRoundRect(
            color = colors.gaugeTrack,
            cornerRadius = radius,
            size = size
        )

        val fillWidth = size.width * animatedProgress
        if (fillWidth > 0f) {
            val brush = Brush.horizontalGradient(
                colors = listOf(colors.accentCyan, colors.accentBlue, colors.accentPurple),
                startX = 0f,
                endX = size.width
            )
            // Soft glow halo
            drawRoundRect(
                color = colors.accentCyan.copy(alpha = 0.25f),
                topLeft = Offset(0f, -2f),
                size = Size(fillWidth, size.height + 4f),
                cornerRadius = radius
            )
            // Crisp active bar
            drawRoundRect(
                brush = brush,
                size = Size(fillWidth, size.height),
                cornerRadius = radius
            )
        }
    }
}
