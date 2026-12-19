package com.netpulse.speedtest.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.netpulse.speedtest.R
import com.netpulse.speedtest.ui.theme.NetPulseTheme
import com.netpulse.speedtest.viewmodel.NetPulseDialogState

@Composable
fun NetPulseCustomDialog(
    state: NetPulseDialogState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
    }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.90f,
        animationSpec = tween(motion.duration(220)),
        label = "dialogScale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(motion.duration(200)),
        label = "dialogAlpha"
    )

    val (iconRes, accentColor, confirmVariant) = when (state) {
        is NetPulseDialogState.ClearHistoryConfirm -> Triple(
            R.drawable.ic_trash,
            colors.error,
            CustomButtonVariant.DANGER
        )
        is NetPulseDialogState.NetworkError -> Triple(
            R.drawable.ic_network,
            colors.warning,
            CustomButtonVariant.PRIMARY
        )
        is NetPulseDialogState.TestFailure -> Triple(
            R.drawable.ic_warning,
            colors.error,
            CustomButtonVariant.PRIMARY
        )
        is NetPulseDialogState.Info -> Triple(
            R.drawable.ic_nav_about,
            colors.accentCyan,
            CustomButtonVariant.PRIMARY
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
            usePlatformDefaultWidth = false
        )
    ) {
        val dialogShape = RoundedCornerShape(NetPulseTheme.radii.xl)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .scale(scale)
                .alpha(alpha)
                .clip(dialogShape)
                .background(colors.surfaceTranslucent)
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            accentColor.copy(alpha = 0.65f),
                            colors.border,
                            colors.accentPurple.copy(alpha = 0.45f)
                        )
                    ),
                    shape = dialogShape
                )
                .padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
            ) {
                NetPulseVectorIcon(
                    resId = iconRes,
                    contentDescription = null,
                    tint = accentColor,
                    size = 26.dp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            NetPulseText(
                text = state.title,
                style = NetPulseTheme.typography.title,
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            NetPulseText(
                text = state.message,
                style = NetPulseTheme.typography.body,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (state.secondaryLabel != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    CustomActionButton(
                        text = state.secondaryLabel,
                        onClick = onDismiss,
                        variant = CustomButtonVariant.SECONDARY,
                        modifier = Modifier.weight(1f)
                    )
                    CustomActionButton(
                        text = state.primaryLabel,
                        onClick = onConfirm,
                        variant = confirmVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                CustomActionButton(
                    text = state.primaryLabel,
                    onClick = onConfirm,
                    variant = confirmVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
