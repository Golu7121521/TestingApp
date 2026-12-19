package com.netspeed.tester.ui.components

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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netspeed.tester.data.SpeedUnit
import com.netspeed.tester.network.TestPhase
import com.netspeed.tester.ui.theme.NetColors
import java.util.Locale
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

fun fmtMs(v: Double?): String = v?.let { String.format(Locale.US, "%.0f", it) } ?: "—"
fun fmtMs1(v: Double?): String = v?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
fun fmtSec(ms: Long?): String = ms?.let { String.format(Locale.US, "%.1f", it / 1000.0) } ?: "—"

// ---------- Cards ----------

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(cs.surface.copy(alpha = 0.78f))
            .border(
                1.dp,
                Brush.linearGradient(listOf(cs.outline.copy(alpha = 0.6f), cs.outline.copy(alpha = 0.12f))),
                shape
            )
            .padding(16.dp),
        content = content
    )
}

@Composable
fun GradientCard(
    from: Color, to: Color, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(from.copy(alpha = 0.30f), to.copy(alpha = 0.07f))))
            .border(1.dp, Brush.linearGradient(listOf(from.copy(alpha = 0.7f), to.copy(alpha = 0.12f))), shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
        modifier = modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
fun IconBubble(icon: ImageVector, tint: Color, size: Int = 40) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.32f).dp)).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size((size * 0.55f).dp)) }
}

@Composable
fun StatTile(
    label: String, value: String, unit: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier
) {
    AppCard(modifier) {
        IconBubble(icon, tint, 34)
        Spacer(Modifier.height(10.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(12.dp))
        Text(
            value, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false)
        )
    }
}

@Composable
fun LiveDot(color: Color) {
    val alpha by rememberInfiniteTransition(label = "dot").animateFloat(
        0.3f, 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "dotAlpha"
    )
    Box(Modifier.size(9.dp).clip(CircleShape).background(color.copy(alpha = alpha)))
}

// ---------- Headers & dialogs ----------

@Composable
fun ScreenHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
            Spacer(Modifier.width(4.dp))
        }
        Text(
            title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f)
        )
        actions()
    }
}

@Composable
fun HeaderIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(42.dp).clip(CircleShape).background(cs.surface.copy(alpha = 0.8f))
            .border(1.dp, cs.outline.copy(alpha = 0.4f), CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, description, modifier = Modifier.size(22.dp)) }
}

@Composable
fun TextDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text(title) },
        text = { Box(Modifier.verticalScroll(rememberScrollState())) { Text(body, style = MaterialTheme.typography.bodyMedium) } }
    )
}

@Composable
fun OptionTile(
    title: String,
    subtitle: String?,
    selected: Boolean,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape)
            .background(if (selected) cs.primary.copy(alpha = 0.20f) else cs.surfaceVariant.copy(alpha = 0.5f))
            .border(1.5.dp, if (selected) cs.primary else Color.Transparent, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(14.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (selected) cs.primary else cs.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
        }
        Text(title, fontWeight = FontWeight.Bold, color = if (selected) cs.primary else cs.onSurface)
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
        }
    }
}

// ---------- Speed visuals ----------

/** Maps speed to 0..1 on a logarithmic scale (0 – 250 MB/s) so low and high speeds are both readable. */
fun gaugeFraction(bytesPerSecond: Double): Float {
    if (bytesPerSecond <= 0) return 0f
    val ref = 0.5 * 1_048_576.0
    val cap = 250.0 * 1_048_576.0
    return (ln(1 + bytesPerSecond / ref) / ln(1 + cap / ref)).toFloat().coerceIn(0f, 1f)
}

@Composable
fun Speedometer(
    bytesPerSecond: Double, unit: SpeedUnit, label: String, running: Boolean, modifier: Modifier = Modifier
) {
    val fraction by animateFloatAsState(
        targetValue = gaugeFraction(bytesPerSecond),
        animationSpec = tween(450, easing = FastOutSlowInEasing),
        label = "gauge"
    )
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.5f, 1f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "pulseValue"
    )
    val cs = MaterialTheme.colorScheme
    val primary = cs.primary
    val secondary = cs.secondary
    val track = cs.surfaceVariant
    val dim = cs.onSurfaceVariant

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val ctr = center
            val tickLen = 11.dp.toPx()
            val stroke = 18.dp.toPx()
            val tickOuter = s / 2 - 4.dp.toPx()
            val arcR = tickOuter - tickLen - 10.dp.toPx() - stroke / 2
            val arcSize = Size(arcR * 2, arcR * 2)
            val topLeft = Offset(ctr.x - arcR, ctr.y - arcR)

            // inner glow
            val glowAlpha = if (running) 0.26f * pulse else 0.12f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(primary.copy(alpha = glowAlpha), Color.Transparent), center = ctr, radius = arcR
                ),
                radius = arcR, center = ctr
            )

            // ticks
            for (i in 0..60) {
                val ang = Math.toRadians(150.0 + 4.0 * i)
                val long = i % 5 == 0
                val len = if (long) tickLen else tickLen * 0.55f
                val active = i / 60f <= fraction + 0.0001f && fraction > 0.001f
                val color = if (active) lerp(primary, secondary, i / 60f) else dim.copy(alpha = 0.28f)
                val c = cos(ang).toFloat()
                val sn = sin(ang).toFloat()
                drawLine(
                    color,
                    Offset(ctr.x + (tickOuter - len) * c, ctr.y + (tickOuter - len) * sn),
                    Offset(ctr.x + tickOuter * c, ctr.y + tickOuter * sn),
                    strokeWidth = if (long) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val style = Stroke(width = stroke, cap = StrokeCap.Round)
            drawArc(track.copy(alpha = 0.6f), 150f, 240f, false, topLeft, arcSize, style = style)

            if (fraction > 0.001f) {
                rotate(150f, pivot = ctr) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(
                                0f to primary.copy(alpha = 0.28f), 0.667f to secondary.copy(alpha = 0.28f),
                                1f to secondary.copy(alpha = 0.28f)
                            ),
                            center = ctr
                        ),
                        startAngle = 0f, sweepAngle = 240f * fraction, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(width = stroke * 1.9f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(0f to primary, 0.667f to secondary, 1f to secondary),
                            center = ctr
                        ),
                        startAngle = 0f, sweepAngle = 240f * fraction, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = style
                    )
                }
            }

            val a = Math.toRadians((150f + 240f * fraction).toDouble())
            val knob = Offset(ctr.x + (arcR * cos(a)).toFloat(), ctr.y + (arcR * sin(a)).toFloat())
            drawCircle(Color.White, radius = 10.dp.toPx(), center = knob)
            drawCircle(primary, radius = 5.5.dp.toPx(), center = knob)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Pill(label, secondary)
            Spacer(Modifier.height(4.dp))
            Text(
                unit.format(bytesPerSecond), fontSize = 54.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                color = cs.onSurface
            )
            Text(unit.label, style = MaterialTheme.typography.titleMedium, color = secondary, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun speedPath(samples: List<Float>, w: Float, h: Float, maxV: Float, close: Boolean): Path {
    val stepX = w / (samples.size - 1)
    fun yOf(v: Float): Float = h - (v / maxV) * h * 0.88f - h * 0.06f
    val p = Path()
    samples.forEachIndexed { i, v ->
        val x = i * stepX
        val y = yOf(v)
        if (i == 0) {
            p.moveTo(x, y)
        } else {
            val px = (i - 1) * stepX
            val py = yOf(samples[i - 1])
            val mx = (px + x) / 2f
            p.cubicTo(mx, py, mx, y, x, y)
        }
    }
    if (close) {
        p.lineTo(w, h)
        p.lineTo(0f, h)
        p.close()
    }
    return p
}

@Composable
fun SpeedGraph(samples: List<Float>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (samples.size < 2) {
            drawLine(color.copy(alpha = 0.25f), Offset(0f, h - 2f), Offset(w, h - 2f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
        } else {
            val maxV = (samples.maxOrNull() ?: 1f).coerceAtLeast(1f)
            drawPath(
                speedPath(samples, w, h, maxV, true),
                Brush.verticalGradient(listOf(color.copy(alpha = 0.38f), Color.Transparent))
            )
            drawPath(
                speedPath(samples, w, h, maxV, false), color,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun PhaseStepper(phase: TestPhase, running: Boolean, completed: Boolean) {
    val cs = MaterialTheme.colorScheme
    val steps = listOf("Ping", "Download", "Upload")
    val idx = when (phase) {
        TestPhase.PING -> 0
        TestPhase.DOWNLOAD -> 1
        TestPhase.UPLOAD -> 2
        TestPhase.DONE -> 3
        TestPhase.IDLE -> -1
    }
    val pulse by rememberInfiniteTransition(label = "step").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "stepPulse"
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        steps.forEachIndexed { i, name ->
            val done = completed || (running && idx > i)
            val active = running && idx == i
            Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(
                        when {
                            done -> NetColors.Success
                            active -> cs.primary.copy(alpha = pulse)
                            else -> cs.surfaceVariant
                        }
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    else Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else cs.onSurfaceVariant)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    name, style = MaterialTheme.typography.labelSmall,
                    color = if (active || done) cs.onSurface else cs.onSurfaceVariant,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                )
            }
            if (i < steps.lastIndex) {
                Box(
                    Modifier.weight(1f).padding(top = 13.dp).height(2.dp).clip(RoundedCornerShape(1.dp))
                        .background(if (completed || (running && idx > i)) NetColors.Success else cs.surfaceVariant)
                )
            }
        }
    }
}
