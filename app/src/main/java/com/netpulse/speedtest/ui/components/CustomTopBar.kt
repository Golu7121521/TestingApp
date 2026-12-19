package com.netpulse.speedtest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.R
import com.netpulse.speedtest.ui.theme.NetPulseTheme

@Composable
fun CustomTopBar(
    title: String,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = NetPulseTheme.colors
    val menuInteraction = remember { MutableInteractionSource() }
    val buttonShape = RoundedCornerShape(14.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Extreme upper-left custom three-line hamburger icon button
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(buttonShape)
                    .background(colors.surface)
                    .border(1.dp, colors.border, buttonShape)
                    .clickable(
                        interactionSource = menuInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = onMenuClick
                    )
            ) {
                NetPulseVectorIcon(
                    resId = R.drawable.ic_menu_hamburger,
                    contentDescription = "Open Navigation Menu",
                    tint = colors.textPrimary,
                    size = 24.dp
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(colors.accentCyan)
                )
                Spacer(modifier = Modifier.width(8.dp))
                NetPulseText(
                    text = title,
                    style = NetPulseTheme.typography.headline,
                    color = colors.textPrimary
                )
            }
        }

        if (trailingContent != null) {
            trailingContent()
        }
    }
}
