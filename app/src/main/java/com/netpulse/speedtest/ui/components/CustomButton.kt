package com.netpulse.speedtest.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun StartTestButton(
    isTesting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isTesting) 0.95f else 1f,
        animationSpec = tween(durationMillis = motion.duration(130)),
        label = "startButtonScale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "glowPulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = if (isTesting) 0.55f else 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = if (motion.reducedMotion) 10000 else if (isTesting) 900 else 1800,
                easing = FastOutSlowInEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val shape = RoundedCornerShape(NetPulseTheme.radii.pill)
    val fillBrush = if (isTesting) {
        Brush.horizontalGradient(
            listOf(
                colors.surfaceElevated,
                colors.accentBlue.copy(alpha = 0.35f),
                colors.surfaceElevated
            )
        )
    } else {
        colors.primaryButtonGradient
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .scale(pressScale)
            .drawBehind {
                val glowColor = if (isTesting) colors.accentCyan else colors.accentBlue
                drawRoundRect(
                    color = glowColor.copy(alpha = if (motion.reducedMotion) 0.22f else pulseAlpha * 0.65f),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                    size = size
                )
            }
            .padding(4.dp)
            .defaultMinSize(minWidth = 210.dp, minHeight = 56.dp)
            .clip(shape)
            .background(fillBrush)
            .border(
                width = 1.5.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        colors.accentCyan.copy(alpha = if (isTesting) 0.85f else 0.6f),
                        colors.accentPurple.copy(alpha = if (isTesting) 0.85f else 0.6f)
                    )
                ),
                shape = shape
            )
            .clickable(
                enabled = !isTesting,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 32.dp, vertical = 16.dp)
    ) {
        NetPulseText(
            text = if (isTesting) "TESTING..." else "START TEST",
            style = NetPulseTheme.typography.button,
            color = if (isTesting) colors.accentCyan else colors.onAccent
        )
    }
}

enum class CustomButtonVariant {
    PRIMARY,
    SECONDARY,
    DANGER
}

@Composable
fun CustomActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: CustomButtonVariant = CustomButtonVariant.PRIMARY,
    enabled: Boolean = true
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.96f else 1f,
        animationSpec = tween(motion.duration(120)),
        label = "actionBtnScale"
    )

    val shape = RoundedCornerShape(NetPulseTheme.radii.md)
    val bgBrush = when (variant) {
        CustomButtonVariant.PRIMARY -> colors.primaryButtonGradient
        CustomButtonVariant.SECONDARY -> Brush.horizontalGradient(
            listOf(colors.surfaceElevated, colors.surfaceElevated)
        )
        CustomButtonVariant.DANGER -> Brush.horizontalGradient(
            listOf(colors.error, colors.error.copy(alpha = 0.82f))
        )
    }
    val borderColor = when (variant) {
        CustomButtonVariant.PRIMARY -> colors.accentCyan.copy(alpha = 0.4f)
        CustomButtonVariant.SECONDARY -> colors.border
        CustomButtonVariant.DANGER -> colors.error.copy(alpha = 0.6f)
    }
    val textColor = when (variant) {
        CustomButtonVariant.PRIMARY -> colors.onAccent
        CustomButtonVariant.SECONDARY -> colors.textPrimary
        CustomButtonVariant.DANGER -> colors.onAccent
    }

    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderColor, shape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        NetPulseText(
            text = text,
            style = NetPulseTheme.typography.subtitle,
            color = if (enabled) textColor else textColor.copy(alpha = 0.5f)
        )
    }
}
