package com.netspeed.tester.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.ui.theme.NetColors
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/**
 * Gauge scale in MB/s. Piecewise-linear between tiers, so slow connections still move the needle
 * and very fast 5G / fibre connections (up to 1000 MB/s ≈ 8 Gbps) fit on the dial.
 */
val GAUGE_TIERS_MBPS = doubleArrayOf(0.0, 1.0, 5.0, 10.0, 25.0, 50.0, 100.0, 250.0, 500.0, 1000.0)

fun gaugeFraction(bytesPerSecond: Double): Float {
    if (bytesPerSecond <= 0.0) return 0f
    val mb = bytesPerSecond / 1_048_576.0
    val n = GAUGE_TIERS_MBPS.size - 1
    if (mb >= GAUGE_TIERS_MBPS[n]) return 1f
    for (i in 0 until n) {
        val a = GAUGE_TIERS_MBPS[i]
        val b = GAUGE_TIERS_MBPS[i + 1]
        if (mb <= b) return ((i + (mb - a) / (b - a)) / n).toFloat().coerceIn(0f, 1f)
    }
    return 1f
}

private fun compact(v: Double): String {
    if (v >= 1_000_000) return String.format(Locale.US, "%.1f", v / 1_000_000).removeSuffix(".0") + "M"
    if (v >= 1000) return String.format(Locale.US, "%.1f", v / 1000).removeSuffix(".0") + "k"
    if (v >= 10 || v == 0.0) return String.format(Locale.US, "%.0f", v)
    return String.format(Locale.US, "%.1f", v).removeSuffix(".0")
}

@OptIn(ExperimentalTextApi::class)
@Composable
fun Speedometer(
    currentBps: Double,
    avgBps: Double?,
    peakBps: Double?,
    progress: Float?,
    valueText: String,
    unitText: String,
    label: String,
    running: Boolean,
    unit: SpeedUnit,
    modifier: Modifier = Modifier
) {
    val needleRaw by animateFloatAsState(
        targetValue = gaugeFraction(currentBps),
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow),
        label = "needle"
    )
    val needle = needleRaw.coerceIn(-0.02f, 1.02f)
    val avgF by animateFloatAsState(avgBps?.let { gaugeFraction(it) } ?: 0f, tween(500), label = "avg")
    val peakF by animateFloatAsState(peakBps?.let { gaugeFraction(it) } ?: 0f, tween(500), label = "peak")
    val progF by animateFloatAsState(progress ?: 0f, tween(200), label = "prog")
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.5f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "pulseValue"
    )
    val measurer = rememberTextMeasurer()
    val labelStyle = remember { TextStyle(fontSize = 9.sp, fontWeight = FontWeight.Medium) }
    val tierLabels = remember(unit) { GAUGE_TIERS_MBPS.map { compact(unit.convert(it * 1_048_576.0)) } }

    val cs = MaterialTheme.colorScheme
    val primary = cs.primary
    val secondary = cs.secondary
    val violet = NetColors.Violet
    val amber = NetColors.Amber
    val track = cs.surfaceVariant
    val dim = cs.onSurfaceVariant
    val onSurface = cs.onSurface
    val surfaceColor = cs.surface
    val hasAvg = avgBps != null && avgBps > 0.0
    val hasPeak = peakBps != null && peakBps > 0.0

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val ctr = center
            val start = 135f
            val sweep = 270f
            val ringR = s / 2 - 4.dp.toPx()
            val segOuter = ringR - 12.dp.toPx()
            val segLen = 16.dp.toPx()
            val labelR = segOuter - segLen - 12.dp.toPx()
            val needleLen = labelR - 14.dp.toPx()

            // ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(primary.copy(alpha = if (running) 0.22f * pulse else 0.10f), Color.Transparent),
                    center = ctr, radius = ringR
                ),
                radius = ringR, center = ctr
            )

            // outer progress ring
            val ringTopLeft = Offset(ctr.x - ringR, ctr.y - ringR)
            val ringSize = Size(ringR * 2, ringR * 2)
            val ringStyle = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track.copy(alpha = 0.5f), start, sweep, false, ringTopLeft, ringSize, style = ringStyle)
            if (progF > 0.001f) {
                drawArc(secondary, start, sweep * progF, false, ringTopLeft, ringSize, style = ringStyle)
            }

            // segmented scale
            val segCount = 54
            for (i in 0 until segCount) {
                val t = i / (segCount - 1f)
                val rad = Math.toRadians((start + sweep * t).toDouble())
                val cx = cos(rad).toFloat()
                val sx = sin(rad).toFloat()
                val active = needle > 0.001f && t <= needle
                val col = if (active) {
                    if (t < 0.5f) lerp(primary, secondary, t * 2f) else lerp(secondary, violet, (t - 0.5f) * 2f)
                } else dim.copy(alpha = 0.2f)
                drawLine(
                    col,
                    Offset(ctr.x + (segOuter - segLen) * cx, ctr.y + (segOuter - segLen) * sx),
                    Offset(ctr.x + segOuter * cx, ctr.y + segOuter * sx),
                    strokeWidth = 4.5.dp.toPx(), cap = StrokeCap.Round
                )
            }

            // scale labels
            val n = tierLabels.size - 1
            tierLabels.forEachIndexed { i, text ->
                val rad = Math.toRadians((start + sweep * i / n).toDouble())
                val layout = measurer.measure(text, labelStyle)
                val x = ctr.x + labelR * cos(rad).toFloat() - layout.size.width / 2f
                val y = ctr.y + labelR * sin(rad).toFloat() - layout.size.height / 2f
                drawText(layout, color = dim, topLeft = Offset(x, y))
            }

            // avg / peak markers
            fun marker(f: Float, color: Color) {
                val rad = Math.toRadians((start + sweep * f).toDouble())
                val r = segOuter + 6.dp.toPx()
                val pos = Offset(ctr.x + r * cos(rad).toFloat(), ctr.y + r * sin(rad).toFloat())
                drawCircle(surfaceColor, radius = 5.5.dp.toPx(), center = pos)
                drawCircle(color, radius = 3.5.dp.toPx(), center = pos)
            }
            if (hasAvg) marker(avgF, onSurface)
            if (hasPeak) marker(peakF, amber)

            // needle
            val ang = Math.toRadians((start + sweep * needle).toDouble())
            val dx = cos(ang).toFloat()
            val dy = sin(ang).toFloat()
            val px = -dy
            val py = dx
            val tip = Offset(ctr.x + needleLen * dx, ctr.y + needleLen * dy)
            val bw = 5.dp.toPx()
            val tail = 14.dp.toPx()
            val needlePath = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(ctr.x + px * bw, ctr.y + py * bw)
                lineTo(ctr.x - dx * tail, ctr.y - dy * tail)
                lineTo(ctr.x - px * bw, ctr.y - py * bw)
                close()
            }
            drawPath(needlePath, Brush.linearGradient(listOf(primary, secondary), start = ctr, end = tip))
            drawCircle(primary.copy(alpha = 0.28f), radius = 18.dp.toPx(), center = ctr)
            drawCircle(surfaceColor, radius = 11.dp.toPx(), center = ctr)
            drawCircle(primary, radius = 6.dp.toPx(), center = ctr)
        }

        Column(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Pill(label, secondary)
            Spacer(Modifier.height(2.dp))
            Text(valueText, fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(unitText, style = MaterialTheme.typography.titleSmall, color = secondary, fontWeight = FontWeight.SemiBold)
        }
    }
}
