package com.netpulse.speedtest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun CustomPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = NetPulseTheme.radii.lg,
    contentPadding: Dp = NetPulseTheme.spacing.md,
    backgroundColor: Color = NetPulseTheme.colors.surface,
    borderBrush: Brush = NetPulseTheme.colors.cardBorderGradient,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val colors = NetPulseTheme.colors
    val interactionSource = remember { MutableInteractionSource() }

    val baseModifier = modifier
        .shadow(
            elevation = if (colors.isDark) 10.dp else 4.dp,
            shape = shape,
            ambientColor = colors.accentBlue.copy(alpha = if (colors.isDark) 0.16f else 0.08f),
            spotColor = colors.accentCyan.copy(alpha = if (colors.isDark) 0.14f else 0.08f)
        )
        .clip(shape)
        .background(backgroundColor)
        .border(width = 1.dp, brush = borderBrush, shape = shape)
        .let { mod ->
            if (onClick != null) {
                mod.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
            } else {
                mod
            }
        }
        .padding(contentPadding)

    Box(modifier = baseModifier, content = content)
}
