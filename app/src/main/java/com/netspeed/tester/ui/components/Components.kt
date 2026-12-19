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
import androidx.compose.material3.Switch
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.widthIn
import com.netspeed.tester.data.Quality
import com.netspeed.tester.data.Rating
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

fun fmtMB(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)

@Composable
fun PhaseStepper(steps: List<TestPhase>, phase: TestPhase, running: Boolean, completed: Boolean) {
    val cs = MaterialTheme.colorScheme
    val idx = if (phase == TestPhase.DONE) steps.size else steps.indexOf(phase)
    val pulse by rememberInfiniteTransition(label = "step").animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "stepPulse"
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        steps.forEachIndexed { i, step ->
            val name = when (step) {
                TestPhase.PING -> "Ping"
                TestPhase.DOWNLOAD -> "Download"
                TestPhase.UPLOAD -> "Upload"
                else -> ""
            }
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
                    else Text(
                        "${i + 1}", style = MaterialTheme.typography.labelMedium,
                        color = if (active) Color.White else cs.onSurfaceVariant
                    )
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

@Composable
fun SegmentedControl(
    options: List<String>, selected: Int, onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f)
            .clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant.copy(alpha = 0.55f)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { i, text ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .background(if (sel) cs.primary else Color.Transparent)
                    .clickable(enabled = enabled) { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text, maxLines = 1, style = MaterialTheme.typography.labelLarge,
                    color = if (sel) Color.White else cs.onSurfaceVariant,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun QualityCard(q: Quality) {
    val cs = MaterialTheme.colorScheme
    val track = cs.surfaceVariant
    val ringColor = when {
        q.score >= 85 -> NetColors.Success
        q.score >= 65 -> cs.secondary
        q.score >= 40 -> NetColors.Amber
        else -> cs.error
    }
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val st = 10.dp.toPx()
                    val tl = Offset(st / 2, st / 2)
                    val sz = Size(size.width - st, size.height - st)
                    drawArc(track, -90f, 360f, false, tl, sz, style = Stroke(st))
                    drawArc(ringColor, -90f, 360f * q.score / 100f, false, tl, sz, style = Stroke(st, cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${q.score}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Text("/100", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text("Network quality", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                Text(q.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = ringColor)
            }
        }
        Spacer(Modifier.height(12.dp))
        q.useCases.forEach { uc ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(uc.name, style = MaterialTheme.typography.bodyMedium)
                when (uc.rating) {
                    Rating.GREAT -> Pill("Great", NetColors.Success)
                    Rating.OK -> Pill("Okay", NetColors.Amber)
                    Rating.POOR -> Pill("Poor", cs.error)
                }
            }
        }
    }
}
