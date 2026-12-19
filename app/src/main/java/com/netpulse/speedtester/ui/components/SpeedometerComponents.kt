package com.netpulse.speedtester.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netpulse.speedtester.TestPhase
import com.netpulse.speedtester.ui.theme.BorderSubtle
import com.netpulse.speedtester.ui.theme.CyanAccent
import com.netpulse.speedtester.ui.theme.CyanGlow
import com.netpulse.speedtester.ui.theme.EmeraldAccent
import com.netpulse.speedtester.ui.theme.PurpleAccent
import com.netpulse.speedtester.ui.theme.PurpleGlow
import com.netpulse.speedtester.ui.theme.RoseAccent
import com.netpulse.speedtester.ui.theme.SurfaceCard
import com.netpulse.speedtester.ui.theme.TextMuted
import com.netpulse.speedtester.ui.theme.TextPrimary
import com.netpulse.speedtester.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Non-linear scale stops matching modern speed testers
private val SCALE_STOPS = listOf(0.0, 5.0, 10.0, 25.0, 50.0, 100.0, 250.0, 500.0, 1000.0)

fun speedToFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    if (mbps >= SCALE_STOPS.last()) return 1f
    val segments = SCALE_STOPS.size - 1
    for (i in 0 until segments) {
        val low = SCALE_STOPS[i]
        val high = SCALE_STOPS[i + 1]
        if (mbps in low..high) {
            val localFrac = ((mbps - low) / (high - low)).toFloat()
            return (i + localFrac) / segments.toFloat()
        }
    }
    return 1f
}

@Composable
fun SpeedometerGauge(
    speedMbps: Double,
    phase: TestPhase,
    modifier: Modifier = Modifier
) {
    val targetFraction = speedToFraction(speedMbps)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "gaugeFraction"
    )

    val activeColor = when (phase) {
        TestPhase.UPLOAD -> PurpleAccent
        TestPhase.PING -> EmeraldAccent
        TestPhase.ERROR -> RoseAccent
        else -> CyanAccent
    }

    val activeGlow = when (phase) {
        TestPhase.UPLOAD -> PurpleGlow
        TestPhase.PING -> EmeraldAccent
        TestPhase.ERROR -> RoseAccent
        else -> CyanGlow
    }

    Box(
        modifier = modifier.size(270.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 18.dp.toPx()
            val glowWidth = 28.dp.toPx()
            val inset = glowWidth / 2f + 8.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val startAngle = 145f
            val totalSweep = 250f
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcSize.width / 2f

            // Background track
            drawArc(
                color = Color(0xFF1A253A),
                startAngle = startAngle,
                sweepAngle = totalSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Subtle inner dashed tick ring
            val totalTicks = 32
            for (i in 0..totalTicks) {
                val frac = i.toFloat() / totalTicks
                val angleDeg = startAngle + frac * totalSweep
                val rad = angleDeg * PI / 180.0
                val isMajor = i % 4 == 0
                val outerR = radius - 18.dp.toPx()
                val innerR = outerR - if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                val startPt = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat()
                )
                val endPt = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                )
                val tickActive = frac <= animatedFraction
                drawLine(
                    color = if (tickActive) activeColor.copy(alpha = 0.9f) else Color(0xFF2B3B59),
                    start = startPt,
                    end = endPt,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Active glow arc
            val sweepAngle = totalSweep * animatedFraction
            if (sweepAngle > 0.5f) {
                drawArc(
                    color = activeGlow.copy(alpha = 0.25f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = glowWidth, cap = StrokeCap.Round)
                )

                // Active gradient arc
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(activeGlow, activeColor, activeColor),
                        center = center
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Glowing tip indicator dot
            val tipAngleRad = (startAngle + sweepAngle) * PI / 180.0
            val tipPos = Offset(
                center.x + (radius * cos(tipAngleRad)).toFloat(),
                center.y + (radius * sin(tipAngleRad)).toFloat()
            )
            drawCircle(
                color = activeColor.copy(alpha = 0.35f),
                radius = 12.dp.toPx(),
                center = tipPos
            )
            drawCircle(
                color = Color.White,
                radius = 5.dp.toPx(),
                center = tipPos
            )
        }

        // Digital readout in center
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .background(activeColor.copy(alpha = 0.14f), RoundedCornerShape(50))
                    .border(1.dp, activeColor.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = phase.label,
                    color = activeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = String.format(Locale.US, "%.1f", speedMbps),
                color = TextPrimary,
                fontSize = 52.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-1.5).sp
            )

            Text(
                text = "Mbps",
                color = TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun LiveSpeedGraph(
    samples: List<Float>,
    accentColor: Color,
    title: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SurfaceCard, RoundedCornerShape(18.dp))
            .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            val peak = samples.maxOrNull() ?: 0f
            Text(
                text = "PEAK ${String.format(Locale.US, "%.1f", peak)} Mbps",
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val w = size.width
            val h = size.height

            // Horizontal subtle grid lines
            for (i in 1..3) {
                val y = h * (i / 4f)
                drawLine(
                    color = Color(0xFF1E293B),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx()
                )
            }

            if (samples.size < 2) return@Canvas

            val maxVal = (samples.maxOrNull() ?: 10f).coerceAtLeast(10f)
            val stepX = w / (samples.size - 1).coerceAtLeast(1)

            val linePath = Path()
            val fillPath = Path()

            samples.forEachIndexed { idx, value ->
                val x = idx * stepX
                val y = h - ((value / maxVal).coerceIn(0f, 1f) * (h - 6.dp.toPx())) - 3.dp.toPx()
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }

            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(accentColor.copy(alpha = 0.35f), Color.Transparent)
                )
            )

            drawPath(
                path = linePath,
                color = accentColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
