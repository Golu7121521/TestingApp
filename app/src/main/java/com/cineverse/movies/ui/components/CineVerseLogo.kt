package com.cineverse.movies.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineGold
import com.cineverse.movies.ui.theme.CineTextPrimary

@Composable
fun CineVerseLogo(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Canvas(modifier = Modifier.size(30.dp)) {
            val strokeWidth = size.minDimension * 0.14f
            val inset = strokeWidth / 2f
            drawArc(
                color = CineCrimson,
                startAngle = 40f,
                sweepAngle = 280f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(size.width - strokeWidth, size.height - strokeWidth),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            val playPath = Path().apply {
                val cx = size.width * 0.54f
                val cy = size.height * 0.50f
                val r = size.minDimension * 0.22f
                moveTo(cx - r * 0.65f, cy - r)
                lineTo(cx + r, cy)
                lineTo(cx - r * 0.65f, cy + r)
                close()
            }
            drawPath(path = playPath, color = CineGold)
        }

        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = CineTextPrimary, fontWeight = FontWeight.ExtraBold)) {
                    append("Cine")
                }
                withStyle(SpanStyle(color = CineCrimson, fontWeight = FontWeight.ExtraBold)) {
                    append("Verse")
                }
            },
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 21.sp,
                letterSpacing = (-0.4).sp
            )
        )
    }
}
