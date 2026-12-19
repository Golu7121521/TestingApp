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
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
fun TelemetrySpeedometer(
    bytesPerSecond: Double,
    unit: SpeedUnit,
    phase: TestPhase,
    modifier: Modifier = Modifier
) {
    val mbPerSec = (bytesPerSecond / 1_048_576.0).coerceAtLeast(0.0)
    val normalizedTarget = if (mbPerSec <= 0.0) {
        0f
    } else {
        (ln(1.0 + mbPerSec) / ln(1.0 + 125.0)).toFloat().coerceIn(0f, 1f)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = normalizedTarget,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "telemetry_gauge_sweep"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val tickBaseColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
    val activeColor = when (phase) {
        TestPhase.UPLOAD -> CyanSecondary
        TestPhase.COMPLETED -> SuccessGreen
        else -> ElectricBlue
    }

    Box(
        modifier = modifier.size(276.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val startAngle = 135f
            val totalSweep = 270f

            // Subtle ambient halo behind dial
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(activeColor.copy(alpha = 0.16f), Color.Transparent),
                    center = center,
                    radius = size.minDimension * 0.48f
                ),
                radius = size.minDimension * 0.48f,
                center = center
            )

            // Outer precision tick marks (45 ticks)
            val tickCount = 44
            val outerTickRadius = size.minDimension * 0.48f
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount.toFloat()
                val angleDeg = startAngle + (totalSweep * frac)
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 4 == 0
                val tickLen = if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                val innerR = outerTickRadius - tickLen
                val isLit = frac <= animatedFraction && animatedFraction > 0.01f

                val startPt = Offset(
                    center.x + (innerR * cos(angleRad)).toFloat(),
                    center.y + (innerR * sin(angleRad)).toFloat()
                )
                val endPt = Offset(
                    center.x + (outerTickRadius * cos(angleRad)).toFloat(),
                    center.y + (outerTickRadius * sin(angleRad)).toFloat()
                )

                drawLine(
                    color = if (isLit) activeColor else tickBaseColor,
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Inner main arc track
            val strokeWidth = 14.dp.toPx()
            val arcInset = 28.dp.toPx()
            val arcSize = Size(size.width - arcInset * 2, size.height - arcInset * 2)
            val topLeft = Offset(arcInset, arcInset)

            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Glowing active sweep arc
            val activeSweep = totalSweep * animatedFraction
            if (activeSweep > 0.5f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(ElectricBlue, BrightBlueAccent, CyanSecondary, activeColor)
                    ),
                    startAngle = startAngle,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Glowing indicator tip on arc
            val tipRad = Math.toRadians((startAngle + activeSweep).toDouble())
            val arcRadius = arcSize.width / 2f
            val tipOffset = Offset(
                center.x + (arcRadius * cos(tipRad)).toFloat(),
                center.y + (arcRadius * sin(tipRad)).toFloat()
            )
            drawCircle(
                color = activeColor.copy(alpha = 0.25f),
                radius = 12.dp.toPx(),
                center = tipOffset
            )
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = tipOffset
            )
        }

        // Digital Telemetry Readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = when (phase) {
                    TestPhase.DOWNLOAD -> "DOWNLOAD"
                    TestPhase.UPLOAD -> "UPLOAD"
                    TestPhase.PING -> "LATENCY"
                    TestPhase.COMPLETED -> "PEAK / AVG"
                    else -> "NETSPEED"
                },
                style = MaterialTheme.typography.labelMedium,
                color = activeColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = SpeedUnit.formatSpeed(bytesPerSecond, unit),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = unit.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun LiveThroughputSparkline(
    samplesBytesPerSec: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        if (samplesBytesPerSec.size < 2) {
            drawLine(
                color = lineColor.copy(alpha = 0.2f),
                start = Offset(0f, size.height * 0.75f),
                end = Offset(size.width, size.height * 0.75f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            return@Canvas
        }

        val maxVal = (samplesBytesPerSec.maxOrNull() ?: 1.0).coerceAtLeast(1.0)
        val stepX = size.width / (samplesBytesPerSec.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samplesBytesPerSec.forEachIndexed { index, value ->
            val x = index * stepX
            val normalizedY = (value / maxVal).toFloat().coerceIn(0f, 1f)
            val y = size.height - (normalizedY * size.height * 0.85f) - size.height * 0.08f
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }

        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
