package com.netpulse.speedtest.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.netpulse.speedtest.BuildConfig
import com.netpulse.speedtest.R
import com.netpulse.speedtest.ui.theme.NetPulseTheme
import com.netpulse.speedtest.viewmodel.AppScreen

private data class DrawerMenuItem(
    val screen: AppScreen,
    val label: String,
    @DrawableRes val iconRes: Int
)

private val drawerItems = listOf(
    DrawerMenuItem(AppScreen.HOME, "Home", R.drawable.ic_nav_home),
    DrawerMenuItem(AppScreen.HISTORY, "Test History", R.drawable.ic_nav_history),
    DrawerMenuItem(AppScreen.DETAILS, "Test Details", R.drawable.ic_nav_details),
    DrawerMenuItem(AppScreen.SETTINGS, "Settings", R.drawable.ic_nav_settings),
    DrawerMenuItem(AppScreen.ABOUT, "About", R.drawable.ic_nav_about),
    DrawerMenuItem(AppScreen.PRIVACY, "Privacy Policy", R.drawable.ic_nav_privacy)
)

@Composable
fun CustomNavigationDrawer(
    isOpen: Boolean,
    currentScreen: AppScreen,
    onSelectScreen: (AppScreen) -> Unit,
    onClose: () -> Unit
) {
    val colors = NetPulseTheme.colors
    val motion = NetPulseTheme.motion
    val scrimInteraction = remember { MutableInteractionSource() }
    val drawerInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed overlay scrim
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(tween(motion.duration(240))),
            exit = fadeOut(tween(motion.duration(220)))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        onClick = onClose
                    )
            )
        }

        // Slide-in custom drawer panel
        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = tween(motion.duration(280))
            ) + fadeIn(tween(motion.duration(200))),
            exit = slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = tween(motion.duration(240))
            ) + fadeOut(tween(motion.duration(180)))
        ) {
            val drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(292.dp)
                    .clip(drawerShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(colors.surfaceElevated, colors.surface, colors.backgroundSecondary)
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = colors.borderAccent.copy(alpha = 0.35f),
                        shape = drawerShape
                    )
                    .clickable(
                        interactionSource = drawerInteraction,
                        indication = null,
                        onClick = {} // Consume taps inside drawer
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // Header Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        NetPulseText(
                            text = "NetPulse",
                            style = NetPulseTheme.typography.headline,
                            color = colors.textPrimary
                        )
                        NetPulseText(
                            text = "SPEED TEST",
                            style = NetPulseTheme.typography.label,
                            color = colors.accentCyan
                        )
                    }

                    val closeShape = RoundedCornerShape(12.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(closeShape)
                            .background(colors.surface)
                            .border(1.dp, colors.border, closeShape)
                            .clickable(
                                interactionSource = closeInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onClose
                            )
                    ) {
                        NetPulseVectorIcon(
                            resId = R.drawable.ic_close,
                            contentDescription = "Close Menu",
                            tint = colors.textSecondary,
                            size = 20.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    colors.accentCyan.copy(alpha = 0.5f),
                                    colors.border,
                                    colors.border.copy(alpha = 0f)
                                )
                            )
                        )
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    drawerItems.forEach { item ->
                        val isSelected = currentScreen == item.screen
                        val itemShape = RoundedCornerShape(16.dp)
                        val itemInteraction = remember(item.screen) { MutableInteractionSource() }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(itemShape)
                                .background(
                                    if (isSelected) {
                                        Brush.horizontalGradient(
                                            listOf(
                                                colors.accentBlue.copy(alpha = 0.24f),
                                                colors.accentPurple.copy(alpha = 0.14f)
                                            )
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                colors.surface.copy(alpha = 0f),
                                                colors.surface.copy(alpha = 0f)
                                            )
                                        )
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) {
                                        colors.accentCyan.copy(alpha = 0.45f)
                                    } else {
                                        colors.border.copy(alpha = 0f)
                                    },
                                    shape = itemShape
                                )
                                .clickable(
                                    interactionSource = itemInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onSelectScreen(item.screen) }
                                )
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            NetPulseVectorIcon(
                                resId = item.iconRes,
                                contentDescription = item.label,
                                tint = if (isSelected) colors.accentCyan else colors.textSecondary,
                                size = 21.dp
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            NetPulseText(
                                text = item.label,
                                style = if (isSelected) {
                                    NetPulseTheme.typography.subtitle
                                } else {
                                    NetPulseTheme.typography.bodyMedium
                                },
                                color = if (isSelected) colors.textPrimary else colors.textSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                NetPulseText(
                    text = "NetPulse v${BuildConfig.VERSION_NAME} • ARM64",
                    style = NetPulseTheme.typography.caption,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
