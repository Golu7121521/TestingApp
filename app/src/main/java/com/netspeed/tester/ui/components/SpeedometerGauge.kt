package com.netspeed.tester.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.netspeed.tester.model.SpeedUnit
import com.netspeed.tester.model.TestPhase
import com.netspeed.tester.ui.theme.BrightBlueAccent
import com.netspeed.tester.ui.theme.CyanSecondary
import com.netspeed.tester.ui.theme.ElectricBlue
import com.netspeed.tester.ui.theme.SuccessGreen
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

@Composable
fun SpeedometerGauge(
    bytesPerSecond: Double,
    unit: SpeedUnit,
    phase: TestPhase,
    modifier: Modifier = Modifier
) {
    // Logarithmic scale based on MB/s so both 0.5 MB/s and 100 MB/s animate smoothly
    val mbPerSec = (bytesPerSecond / 1_048_576.0).coerceAtLeast(0.0)
    val normalizedTarget = if (mbPerSec <= 0.0) {
        0f
    } else {
        (ln(1.0 + mbPerSec) / ln(1.0 + 125.0)).toFloat().coerceIn(0f, 1f)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = normalizedTarget,
        animationSpec = tween(durationMillis = 350, easing = FastOutSlowInEasing),
        label = "speedometer_sweep"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val accentColor = when (phase) {
        TestPhase.UPLOAD -> CyanSecondary
        TestPhase.COMPLETED -> SuccessGreen
        else -> ElectricBlue
    }

    Box(
        modifier = modifier.size(256.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val inset = strokeWidth / 2f + 10.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val startAngle = 140f
            val totalSweep = 260f

            // Background track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Active gradient arc
            val activeSweep = totalSweep * animatedFraction
            if (activeSweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ElectricBlue, BrightBlueAccent, CyanSecondary, accentColor)
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Indicator dot at current gauge angle
            val angleRad = Math.toRadians((startAngle + activeSweep).toDouble())
            val radius = arcSize.width / 2f
            val center = Offset(size.width / 2f, size.height / 2f)
            val dotX = center.x + (radius * cos(angleRad)).toFloat()
            val dotY = center.y + (radius * sin(angleRad)).toFloat()

            drawCircle(
                color = accentColor.copy(alpha = 0.28f),
                radius = 13.dp.toPx(),
                center = Offset(dotX, dotY)
            )
            drawCircle(
                color = accentColor,
                radius = 7.dp.toPx(),
                center = Offset(dotX, dotY)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = SpeedUnit.formatSpeed(bytesPerSecond, unit),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = unit.label,
                style = MaterialTheme.typography.titleMedium,
                color = CyanSecondary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = phase.statusText,
                style = MaterialTheme.typography.labelMedium,
                color = when (phase) {
                    TestPhase.COMPLETED -> SuccessGreen
                    TestPhase.ERROR -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}
