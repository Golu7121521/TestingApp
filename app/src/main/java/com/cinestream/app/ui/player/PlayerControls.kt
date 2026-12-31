package com.cinestream.app.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinestream.app.ui.theme.CineColors
import kotlin.math.roundToInt

private val PlayerGlass = Color(0xCC111622)
private val PlayerBorder = Color.White.copy(alpha = 0.16f)

@Composable
fun PlayerControls(
    title: String,
    episodeBadge: String?,
    subtitle: String,
    qualityBadge: String?,
    isOffline: Boolean,
    isPlaying: Boolean,
    showSpinner: Boolean,
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    seekSeconds: Int,
    speedLabel: String,
    resizeLabel: String,
    hasPrevious: Boolean,
    hasNext: Boolean,
    hasEpisodes: Boolean,
    canPip: Boolean,
    onClose: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onScrub: (Long) -> Unit,
    onScrubEnd: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onEpisodes: () -> Unit,
    onSpeed: () -> Unit,
    onQuality: () -> Unit,
    onAudio: () -> Unit,
    onSubtitles: () -> Unit,
    onResize: () -> Unit,
    onRotate: () -> Unit,
    onSources: () -> Unit,
    onLock: () -> Unit,
    onPip: () -> Unit
) {
    var showRemainingTime by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Top & Bottom cinema gradient scrims (center remains crisp and clear)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.34f)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.86f),
                            Color.Black.copy(alpha = 0.44f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.42f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.52f),
                            Color.Black.copy(alpha = 0.92f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            val compactHeight = maxHeight < 340.dp
            val heroSize = if (compactHeight) 58.dp else 72.dp

            // TOP BAR
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerCircleIcon(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    description = "Back",
                    onClick = onClose
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = if (compactHeight) 15.sp else 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!episodeBadge.isNullOrBlank()) {
                            TinyPlayerBadge(
                                text = episodeBadge,
                                color = CineColors.SkyAccent,
                                bg = CineColors.SkyAccent.copy(alpha = 0.18f)
                            )
                        }
                        if (isOffline) {
                            TinyPlayerBadge(
                                text = "OFFLINE",
                                color = CineColors.EmeraldBadge,
                                bg = CineColors.EmeraldBadge.copy(alpha = 0.18f)
                            )
                        } else if (!qualityBadge.isNullOrBlank()) {
                            TinyPlayerBadge(
                                text = qualityBadge,
                                color = Color.White,
                                bg = Color.White.copy(alpha = 0.14f)
                            )
                        }
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                color = CineColors.TextSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasEpisodes) {
                        PlayerCircleIcon(
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            description = "Episodes",
                            onClick = onEpisodes
                        )
                    }
                    if (canPip) {
                        PlayerCircleIcon(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            description = "Picture in Picture",
                            onClick = onPip
                        )
                    }
                    PlayerCircleIcon(
                        icon = Icons.Rounded.ScreenRotation,
                        description = "Rotate Screen",
                        onClick = onRotate
                    )
                    PlayerCircleIcon(
                        icon = Icons.Rounded.LockOpen,
                        description = "Lock Controls",
                        onClick = onLock
                    )
                }
            }

            // CENTER TRANSPORT CONTROLS (5 stable slots)
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (hasPrevious) {
                        TransportSkipOrb(
                            icon = Icons.Rounded.SkipPrevious,
                            label = "Prev",
                            onClick = onPrevious
                        )
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    TransportSkipOrb(
                        icon = when (seekSeconds) {
                            5 -> Icons.Rounded.Replay5
                            30 -> Icons.Rounded.Replay30
                            else -> Icons.Rounded.Replay10
                        },
                        label = "-${seekSeconds}s",
                        onClick = { onSeekBy(-seekSeconds * 1000L) }
                    )
                }
                Box(Modifier.weight(1.2f), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(heroSize)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        CineColors.Accent.copy(alpha = 0.88f),
                                        CineColors.AccentDeep.copy(alpha = 0.92f)
                                    )
                                )
                            )
                            .border(1.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                            .clickable(onClick = onPlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(heroSize * 0.56f)
                        )
                    }
                    if (showSpinner) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(heroSize + 10.dp)
                        )
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    TransportSkipOrb(
                        icon = when (seekSeconds) {
                            5 -> Icons.Rounded.Forward5
                            30 -> Icons.Rounded.Forward30
                            else -> Icons.Rounded.Forward10
                        },
                        label = "+${seekSeconds}s",
                        onClick = { onSeekBy(seekSeconds * 1000L) }
                    )
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (hasNext) {
                        TransportSkipOrb(
                            icon = Icons.Rounded.SkipNext,
                            label = "Next",
                            onClick = onNext
                        )
                    }
                }
            }

            // BOTTOM BAR: PRECISION CINEMA SEEKBAR + SCROLLABLE PILL DOCK
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = clock(positionMs),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.widthIn(min = 48.dp)
                    )
                    CinemaSeekBar(
                        positionMs = positionMs,
                        durationMs = durationMs,
                        bufferedMs = bufferedMs,
                        onScrub = onScrub,
                        onScrubEnd = onScrubEnd,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 10.dp)
                    )
                    val endClock = if (showRemainingTime && durationMs > 0L) {
                        "-${clock((durationMs - positionMs).coerceAtLeast(0L))}"
                    } else {
                        clock(durationMs)
                    }
                    Text(
                        text = endClock,
                        color = CineColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showRemainingTime = !showRemainingTime }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockPill(Icons.Rounded.ClosedCaption, "Subtitles", onClick = onSubtitles)
                    DockPill(Icons.Rounded.Audiotrack, "Audio", onClick = onAudio)
                    if (!isOffline) {
                        DockPill(Icons.Rounded.HighQuality, "Quality", onClick = onQuality)
                    }
                    DockPill(
                        icon = Icons.Rounded.Speed,
                        label = "Speed · $speedLabel",
                        highlighted = speedLabel != "1.0x",
                        onClick = onSpeed
                    )
                    DockPill(Icons.Rounded.AspectRatio, "Screen · $resizeLabel", onClick = onResize)
                    if (!isOffline) {
                        DockPill(Icons.Rounded.Layers, "Sources", onClick = onSources)
                    }
                    DockPill(Icons.Rounded.FastForward, "Skip +85s", onClick = { onSeekBy(85_000L) })
                    if (hasEpisodes) {
                        DockPill(Icons.AutoMirrored.Rounded.PlaylistPlay, "Episodes", onClick = onEpisodes)
                    }
                }
            }
        }
    }
}

@Composable
private fun CinemaSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onScrub: (Long) -> Unit,
    onScrubEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val safeDuration = durationMs.coerceAtLeast(1L)
    val progress = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val buffered = (bufferedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val trackHeight by animateDpAsState(targetValue = if (dragging) 7.dp else 4.dp, label = "seekTrack")
    val thumbRadius by animateDpAsState(targetValue = if (dragging) 9.dp else 6.dp, label = "seekThumb")

    Box(
        modifier = modifier
            .height(34.dp)
            .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                    onScrub((frac * safeDuration).toLong())
                    onScrubEnd()
                }
            }
            .pointerInput(safeDuration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        onScrub((frac * safeDuration).toLong())
                    },
                    onDragEnd = {
                        dragging = false
                        onScrubEnd()
                    },
                    onDragCancel = {
                        dragging = false
                        onScrubEnd()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        onScrub((frac * safeDuration).toLong())
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        if (dragging) {
            val bubbleX = (progress * trackWidthPx).roundToInt().coerceIn(28, (trackWidthPx - 28).toInt().coerceAtLeast(28))
            Surface(
                color = CineColors.Accent,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.offset { IntOffset(bubbleX - 32, -34) }
            ) {
                Text(
                    text = clock(positionMs),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Canvas(modifier = Modifier.fillMaxWidth().height(20.dp)) {
            val th = trackHeight.toPx()
            val yCenter = size.height / 2f
            val yTop = yCenter - th / 2f
            val corner = CornerRadius(th / 2f, th / 2f)

            // Base track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, yTop),
                size = Size(size.width, th),
                cornerRadius = corner
            )
            // Buffered track
            if (buffered > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f),
                    topLeft = Offset(0f, yTop),
                    size = Size(size.width * buffered, th),
                    cornerRadius = corner
                )
            }
            // Played gradient
            if (progress > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(CineColors.Accent, CineColors.AccentBright)),
                    topLeft = Offset(0f, yTop),
                    size = Size(size.width * progress, th),
                    cornerRadius = corner
                )
            }
            // Thumb glow & dot
            val thumbX = (size.width * progress).coerceIn(0f, size.width)
            drawCircle(
                color = CineColors.AccentBright.copy(alpha = 0.35f),
                radius = thumbRadius.toPx() * 1.6f,
                center = Offset(thumbX, yCenter)
            )
            drawCircle(
                color = Color.White,
                radius = thumbRadius.toPx(),
                center = Offset(thumbX, yCenter)
            )
        }
    }
}

@Composable
private fun PlayerCircleIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(PlayerGlass)
            .border(1.dp, PlayerBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, description, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TransportSkipOrb(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(PlayerGlass)
                .border(1.dp, PlayerBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(label, color = Color.White.copy(alpha = 0.88f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DockPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (highlighted) CineColors.Accent.copy(alpha = 0.25f) else PlayerGlass)
            .border(
                width = 1.dp,
                color = if (highlighted) CineColors.AccentBright.copy(alpha = 0.65f) else PlayerBorder,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) CineColors.AccentBright else Color.White,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun TinyPlayerBadge(text: String, color: Color, bg: Color) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.border(0.7.dp, color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}

@Composable
fun LockedOverlay(onUnlock: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(bottom = 26.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(PlayerGlass)
                .border(1.dp, CineColors.AccentBright.copy(alpha = 0.55f), CircleShape)
                .clickable(onClick = onUnlock)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Lock, null, tint = CineColors.AccentBright, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Screen Locked • Tap to Unlock",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DoubleTapRippleHud(
    secondsText: String,
    isForward: Boolean
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.45f)
                .align(if (isForward) Alignment.CenterEnd else Alignment.CenterStart)
                .clip(
                    if (isForward) RoundedCornerShape(topStart = 220.dp, bottomStart = 220.dp)
                    else RoundedCornerShape(topEnd = 220.dp, bottomEnd = 220.dp)
                )
                .background(Color.White.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = if (isForward) Icons.Rounded.FastForward else Icons.Rounded.FastRewind,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = secondsText,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun VerticalGestureMeterHud(
    isBrightness: Boolean,
    progress: Float,
    label: String
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = if (isBrightness) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Column(
            modifier = Modifier
                .width(54.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(PlayerGlass)
                .border(1.dp, PlayerBorder, RoundedCornerShape(24.dp))
                .padding(vertical = 14.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = when {
                    isBrightness -> Icons.Rounded.BrightnessHigh
                    progress <= 0.01f -> Icons.AutoMirrored.Rounded.VolumeOff
                    else -> Icons.AutoMirrored.Rounded.VolumeUp
                },
                contentDescription = null,
                tint = if (isBrightness) CineColors.GoldBadge else CineColors.SkyAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .height(110.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(progress.coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(if (isBrightness) CineColors.GoldBadge else CineColors.SkyAccent)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun HorizontalSeekHud(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(PlayerGlass)
                .border(1.dp, PlayerBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.FastForward, null, tint = CineColors.AccentBright, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Right-side frosted glass panel used for every player option drawer. */
@Composable
fun PlayerPanel(
    onDismissRequest: () -> Unit,
    containerColor: Color,
    title: @Composable () -> Unit,
    text: @Composable () -> Unit,
    confirmButton: @Composable () -> Unit
) {
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.35f))
                    .pointerDismiss(onDismissRequest)
            )
            Surface(
                color = containerColor.copy(alpha = 0.96f),
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .widthIn(max = 350.dp)
                    .fillMaxWidth(0.86f)
                    .border(
                        width = 1.dp,
                        color = CineColors.GlassBorder,
                        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
                    )
            ) {
                Column(Modifier.safeDrawingPadding().padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) { title() }
                        IconButton(onClick = onDismissRequest, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Close, "Close", tint = CineColors.TextSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { text() }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.align(Alignment.End)) { confirmButton() }
                }
            }
        }
    }
}

private fun Modifier.pointerDismiss(onClick: () -> Unit) = clickable(
    interactionSource = MutableInteractionSource(),
    indication = null,
    onClick = onClick
)

private fun clock(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    else "%02d:%02d".format(s / 60, s % 60)
}
