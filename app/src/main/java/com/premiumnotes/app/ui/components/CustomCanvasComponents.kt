package com.premiumnotes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun DecorativeCanvasBackground(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    val secondary = MaterialTheme.colorScheme.secondary.copy(alpha = 0.07f)

    Canvas(modifier = modifier.fillMaxSize()) {
        drawCircle(
            color = primary,
            radius = size.minDimension * 0.45f,
            center = Offset(size.width * 0.92f, size.height * 0.08f)
        )
        drawCircle(
            color = secondary,
            radius = size.minDimension * 0.32f,
            center = Offset(size.width * 0.08f, size.height * 0.85f)
        )
    }
}

@Composable
fun NoteColorSwatch(
    color: Color,
    isSelected: Boolean,
    label: String,
    onClick: () -> Unit,
    size: Dp = 36.dp
) {
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
    Canvas(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = "Select note color $label" }
            .clickable(onClick = onClick)
    ) {
        val radius = this.size.minDimension / 2f
        drawCircle(color = color, radius = radius - 4.dp.toPx())
        drawCircle(
            color = borderColor,
            radius = radius - 2.dp.toPx(),
            style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.dp.toPx())
        )
        if (isSelected) {
            drawCircle(
                color = borderColor,
                radius = 4.dp.toPx()
            )
        }
    }
}

@Composable
fun ReminderProgressRing(
    completed: Int,
    total: Int,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val sweep = if (total > 0) (completed.toFloat() / total.toFloat()) * 360f else 0f

    Canvas(modifier = modifier.size(72.dp)) {
        val strokeWidth = 8.dp.toPx()
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

        drawArc(
            color = track,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
        drawArc(
            color = primary,
            startAngle = -90f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun EmptyStateIllustration(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(120.dp)) {
            drawCircle(
                color = surfaceVariant,
                radius = size.minDimension * 0.46f
            )
            val cardW = size.width * 0.52f
            val cardH = size.height * 0.62f
            val left = (size.width - cardW) / 2f
            val top = (size.height - cardH) / 2f
            drawRoundRect(
                color = Color.White,
                topLeft = Offset(left, top),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(12.dp.toPx())
            )
            drawRoundRect(
                color = primary.copy(alpha = 0.25f),
                topLeft = Offset(left, top),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = Stroke(width = 2.dp.toPx())
            )
            val lineStart = left + 12.dp.toPx()
            val lineEnd = left + cardW - 12.dp.toPx()
            drawLine(
                color = primary,
                start = Offset(lineStart, top + 18.dp.toPx()),
                end = Offset(lineEnd - 10.dp.toPx(), top + 18.dp.toPx()),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = secondary.copy(alpha = 0.7f),
                start = Offset(lineStart, top + 30.dp.toPx()),
                end = Offset(lineEnd, top + 30.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = primary.copy(alpha = 0.4f),
                start = Offset(lineStart, top + 42.dp.toPx()),
                end = Offset(lineEnd - 18.dp.toPx(), top + 42.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
