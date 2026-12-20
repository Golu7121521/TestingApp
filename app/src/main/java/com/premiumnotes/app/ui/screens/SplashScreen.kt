package com.premiumnotes.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.premiumnotes.app.R
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val scale = remember { Animatable(0.8f) }
    val alpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        scale.animateTo(1f, tween(600))
        alpha.animateTo(1f, tween(400))
        delay(700)
        onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .semantics { contentDescription = "Premium Notes splash screen" },
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LogoMark(
            scale = scale.value,
            modifier = Modifier.graphicsLayer { this.alpha = alpha.value }
        )
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(top = 24.dp)
                .graphicsLayer { this.alpha = alpha.value }
        )
        Text(
            text = stringResource(R.string.splash_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 8.dp)
                .graphicsLayer { this.alpha = alpha.value }
        )
    }
}

@Composable
private fun LogoMark(scale: Float, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier.size(120.dp)) {
        val s = size.minDimension * scale
        val left = (size.width - s) / 2f
        val top = (size.height - s) / 2f
        drawRoundRect(
            color = primary,
            topLeft = Offset(left, top),
            size = Size(s, s),
            cornerRadius = CornerRadius(s * 0.25f)
        )
        val lineLeft = left + s * 0.25f
        val lineRight = left + s * 0.75f
        listOf(0.35f, 0.5f, 0.65f).forEachIndexed { index, fraction ->
            val y = top + s * fraction
            val end = if (index == 2) left + s * 0.55f else lineRight
            drawLine(
                color = onPrimary,
                start = Offset(lineLeft, y),
                end = Offset(end, y),
                strokeWidth = s * 0.06f
            )
        }
    }
}
