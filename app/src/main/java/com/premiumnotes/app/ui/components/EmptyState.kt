package com.premiumnotes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Empty-state illustration drawn with Canvas, followed by a title and explanation. */
@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val muted = MaterialTheme.colorScheme.outline
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp)
            .semantics { contentDescription = "$title. $body" },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(modifier = Modifier.size(120.dp)) {
            drawRoundRect(
                color = accent.copy(alpha = 0.12f),
                size = size,
                cornerRadius = CornerRadius(28.dp.toPx())
            )
            drawRoundRect(
                color = accent,
                topLeft = Offset(size.width * 0.28f, size.height * 0.24f),
                size = Size(size.width * 0.44f, size.height * 0.52f),
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(width = 3.dp.toPx())
            )
            for (i in 0..2) {
                val y = size.height * (0.40f + i * 0.12f)
                drawLine(
                    color = muted,
                    start = Offset(size.width * 0.36f, y),
                    end = Offset(size.width * 0.64f, y),
                    strokeWidth = 3.dp.toPx()
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 20.dp),
            textAlign = TextAlign.Center
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
            textAlign = TextAlign.Center
        )
    }
}
