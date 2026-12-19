package com.netspeed.tester.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.netspeed.tester.data.SpeedUnit
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

@Composable
fun AppCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), content = content)
    }
}

@Composable
fun ResultCard(
    title: String, value: String, unit: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier
) {
    AppCard(modifier) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(unit, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.size(12.dp))
        Text(
            value, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false)
        )
    }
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

/** Maps speed to 0..1 on a logarithmic scale (0 – 250 MB/s) so low and high speeds are both readable. */
fun gaugeFraction(bytesPerSecond: Double): Float {
    if (bytesPerSecond <= 0) return 0f
    val ref = 0.5 * 1_048_576.0
    val cap = 250.0 * 1_048_576.0
    return (ln(1 + bytesPerSecond / ref) / ln(1 + cap / ref)).toFloat().coerceIn(0f, 1f)
}

@Composable
fun Speedometer(
    bytesPerSecond: Double, unit: SpeedUnit, caption: String, modifier: Modifier = Modifier
) {
    val fraction by animateFloatAsState(
        targetValue = gaugeFraction(bytesPerSecond),
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "gauge"
    )
    val track = MaterialTheme.colorScheme.surfaceVariant
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    Box(modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(12.dp)) {
            val stroke = 22.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2, stroke / 2)
            val style = Stroke(width = stroke, cap = StrokeCap.Round)
            drawArc(track, 150f, 240f, false, topLeft, arcSize, style = style)
            if (fraction > 0.001f) {
                rotate(150f, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            colorStops = arrayOf(0f to primary, 0.667f to secondary, 1f to secondary),
                            center = center
                        ),
                        startAngle = 0f, sweepAngle = 240f * fraction, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = style
                    )
                }
            }
            // indicator knob at the arc end
            val angle = Math.toRadians((150f + 240f * fraction).toDouble())
            val r = arcSize.width / 2
            val knob = Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat())
            drawCircle(Color.White, radius = 9.dp.toPx(), center = knob)
            drawCircle(primary, radius = 5.dp.toPx(), center = knob)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                unit.format(bytesPerSecond),
                fontSize = 52.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(unit.label, style = MaterialTheme.typography.titleMedium, color = secondary)
            Spacer(Modifier.height(6.dp))
            Text(
                caption, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 40.dp)
            )
        }
    }
}
