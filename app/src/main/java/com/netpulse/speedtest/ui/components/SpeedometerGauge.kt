package com.netpulse.speedtest.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.data.SpeedTestPhase
import com.netpulse.speedtest.domain.Formatters
import com.netpulse.speedtest.ui.theme.NetPulseTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

private const val START_ANGLE_DEG = 140f
private const val SWEEP_ANGLE_DEG = 260f

/**
 * Maps real Mbps (0..1000+) smoothly onto 0f..1f using a logarithmic curve
 * so both mobile (5-50 Mbps) and fiber (100-1000 Mbps) speeds are expressive and readable.
 */
private fun speedToGaugeFraction(mbps: Double): Float {
    if (mbps <= 0.0) return 0f
    val clamped = mbps.coerceIn(0.0, 1000.0)
    val maxLog = ln(1001.0)
    return (ln(clamped + 1.0) / maxLog).toFloat().coerceIn(0f, 1f)
}

@Composable
fun SpeedometerGauge(
    speedMbps: Double,
    phase: SpeedTestPhase,
    isTesting: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion

    val targetFraction = when (phase) {
        SpeedTestPhase.IDLE -> 0f
        SpeedTestPhase.PING -> 0.08f
        else -> speedToGaugeFraction(speedMbps)
    }

    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(
            durationMillis = motion.duration(360),
            easing = FastOutSlowInEasing
        ),
        label = "gaugeFraction"
    )

    val animatedDisplaySpeed by animateFloatAsState(
        targetValue = speedMbps.toFloat(),
        animationSpec = tween(
            durationMillis = motion.duration(260),
            easing = FastOutSlowInEasing
        ),
        label = "displaySpeed"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "ambientGauge")
    val ambientPulse by infiniteTransition.animateFloat(
        initialValue = 0.14f,
        targetValue = 0.34f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (motion.reducedMotion) 10000 else 1500,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientPulse"
    )

    val phaseColor = when (phase) {
        SpeedTestPhase.IDLE -> colors.textSecondary
        SpeedTestPhase.PING -> colors.accentPurple
        SpeedTestPhase.DOWNLOAD -> colors.accentCyan
        SpeedTestPhase.UPLOAD -> colors.accentBlue
        SpeedTestPhase.COMPLETED -> colors.success
        SpeedTestPhase.ERROR -> colors.error
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .sizeIn(maxWidth = 310.dp, maxHeight = 310.dp)
            .aspectRatio(1f)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val canvasSize = size.minDimension
            val center = Offset(size.width / 2f, size.height / 2f)
            val strokeWidth = canvasSize * 0.062f
            val radius = (canvasSize - strokeWidth * 2.6f) / 2f
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            // Ambient radial glow behind gauge
            val glowAlpha = if (isTesting && !motion.reducedMotion) ambientPulse else 0.14f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        phaseColor.copy(alpha = glowAlpha),
                        colors.accentBlue.copy(alpha = glowAlpha * 0.45f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = canvasSize * 0.48f
                ),
                radius = canvasSize * 0.48f,
                center = center
            )

            // Outer subtle decorative ring
            drawArc(
                color = colors.border.copy(alpha = 0.45f),
                startAngle = START_ANGLE_DEG,
                sweepAngle = SWEEP_ANGLE_DEG,
                useCenter = false,
                topLeft = Offset(arcTopLeft.x - strokeWidth * 0.7f, arcTopLeft.y - strokeWidth * 0.7f),
                size = Size(arcSize.width + strokeWidth * 1.4f, arcSize.height + strokeWidth * 1.4f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // Main background arc track
            drawArc(
                color = colors.gaugeTrack,
                startAngle = START_ANGLE_DEG,
                sweepAngle = SWEEP_ANGLE_DEG,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )

            // Precision tick marks around inner circumference
            val tickCount = 32
            val innerTickRadius = radius - strokeWidth * 0.95f
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount.toFloat()
                val angleDeg = START_ANGLE_DEG + SWEEP_ANGLE_DEG * frac
                val angleRad = angleDeg * (PI / 180.0)
                val isMajor = i % 4 == 0
                val tickLen = if (isMajor) strokeWidth * 0.58f else strokeWidth * 0.30f
                val isLit = frac <= animatedFraction && animatedFraction > 0.01f

                val startOffset = Offset(
                    x = center.x + (innerTickRadius * cos(angleRad)).toFloat(),
                    y = center.y + (innerTickRadius * sin(angleRad)).toFloat()
                )
                val endOffset = Offset(
                    x = center.x + ((innerTickRadius - tickLen) * cos(angleRad)).toFloat(),
                    y = center.y + ((innerTickRadius - tickLen) * sin(angleRad)).toFloat()
                )

                drawLine(
                    color = if (isLit) {
                        colors.accentCyan.copy(alpha = if (isMajor) 0.95f else 0.65f)
                    } else {
                        colors.gaugeTick.copy(alpha = if (isMajor) 0.7f else 0.35f)
                    },
                    start = startOffset,
                    end = endOffset,
                    strokeWidth = if (isMajor) 2.4.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Active glowing gradient arc
            val activeSweep = (SWEEP_ANGLE_DEG * animatedFraction).coerceAtLeast(if (isTesting) 4f else 0f)
            if (activeSweep > 0f) {
                val activeBrush = Brush.sweepGradient(
                    colorStops = arrayOf(
                        0.0f to colors.accentCyan,
                        0.45f to colors.accentBlue,
                        0.85f to colors.accentPurple,
                        1.0f to colors.accentCyan
                    ),
                    center = center
                )

                // Soft glow under active arc
                drawArc(
                    color = phaseColor.copy(alpha = 0.28f),
                    startAngle = START_ANGLE_DEG,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth * 1.55f, cap = StrokeCap.Round)
                )

                // Primary gradient arc
                drawArc(
                    brush = activeBrush,
                    startAngle = START_ANGLE_DEG,
                    sweepAngle = activeSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Animated needle pointing to current speed angle
            val needleAngleDeg = START_ANGLE_DEG + SWEEP_ANGLE_DEG * animatedFraction
            val needleAngleRad = needleAngleDeg * (PI / 180.0)
            val needleOuterRadius = radius - strokeWidth * 0.15f
            val needleStartRadius = radius * 0.42f

            val needleStart = Offset(
                x = center.x + (needleStartRadius * cos(needleAngleRad)).toFloat(),
                y = center.y + (needleStartRadius * sin(needleAngleRad)).toFloat()
            )
            val needleTip = Offset(
                x = center.x + (needleOuterRadius * cos(needleAngleRad)).toFloat(),
                y = center.y + (needleOuterRadius * sin(needleAngleRad)).toFloat()
            )

            // Needle glow
            drawLine(
                color = colors.accentCyan.copy(alpha = 0.45f),
                start = needleStart,
                end = needleTip,
                strokeWidth = 7.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Crisp needle pointer
            drawLine(
                color = colors.textPrimary,
                start = needleStart,
                end = needleTip,
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Glowing tip indicator dot
            drawCircle(
                color = colors.accentCyan,
                radius = 5.dp.toPx(),
                center = needleTip
            )
        }

        // Center Speed Typography & Status Pill
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(top = 12.dp)
        ) {
            val formattedValue = if (phase == SpeedTestPhase.IDLE && speedMbps == 0.0) {
                "0.00"
            } else {
                Formatters.formatSpeed(animatedDisplaySpeed.toDouble())
            }

            NetPulseText(
                text = formattedValue,
                style = NetPulseTheme.typography.displaySpeed,
                color = colors.textPrimary
            )

            NetPulseText(
                text = "Mbps",
                style = NetPulseTheme.typography.subtitle,
                color = colors.accentCyan
            )

            Spacer(modifier = Modifier.height(14.dp))

            val pillShape = RoundedCornerShape(NetPulseTheme.radii.pill)
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(phaseColor.copy(alpha = 0.14f))
                    .border(1.dp, phaseColor.copy(alpha = 0.45f), pillShape)
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                NetPulseText(
                    text = phase.displayLabel,
                    style = NetPulseTheme.typography.label,
                    color = phaseColor
                )
            }
        }
    }
}
