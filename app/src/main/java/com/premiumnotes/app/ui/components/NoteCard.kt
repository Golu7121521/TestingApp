package com.premiumnotes.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.premiumnotes.app.domain.model.Note

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    val background = Color(note.colorArgb.toInt())
    val onBackground = if (background.luminance() > 0.5f) Color(0xFF1C1B1F) else Color(0xFFF2F0F4)
    val title = note.title.ifBlank { "Untitled" }
    val description = "Note: $title. ${if (note.isPinned) "Pinned. " else ""}"

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .semantics { contentDescription = description }
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (note.content.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = onBackground.copy(alpha = 0.8f),
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (note.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = onBackground,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Small color dot drawn with Canvas, used for note colors and category markers. */
@Composable
fun ColorDot(colorArgb: Long, modifier: Modifier = Modifier, selected: Boolean = false) {
    Canvas(modifier = modifier.size(if (selected) 36.dp else 30.dp)) {
        val radius = size.minDimension / 2f
        drawCircle(color = Color(colorArgb.toInt()), radius = radius, center = Offset(radius, radius))
        if (selected) {
            drawCircle(
                color = Color(0xFF3F4FC4),
                radius = radius,
                center = Offset(radius, radius),
                style = Stroke(width = 3.dp.toPx())
            )
        }
    }
}
