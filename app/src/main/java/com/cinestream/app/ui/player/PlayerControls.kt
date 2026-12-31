package com.cinestream.app.ui.player

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cinestream.app.ui.theme.CineColors

private val Glass = Color.White.copy(alpha = 0.12f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerControls(
    title: String, subtitle: String, isPlaying: Boolean, showSpinner: Boolean,
    positionMs: Long, durationMs: Long, bufferedMs: Long, seekSeconds: Int,
    speedLabel: String, resizeLabel: String,
    hasPrevious: Boolean, hasNext: Boolean, canPip: Boolean,
    onClose: () -> Unit, onPlayPause: () -> Unit, onSeekBy: (Long) -> Unit,
    onScrub: (Long) -> Unit, onScrubEnd: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit,
    onSpeed: () -> Unit, onQuality: () -> Unit, onAudio: () -> Unit, onSubtitles: () -> Unit,
    onResize: () -> Unit, onRotate: () -> Unit, onSources: () -> Unit,
    onLock: () -> Unit, onPip: () -> Unit
) {
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(
                0f to Color.Black.copy(0.8f), 0.3f to Color.Black.copy(0.15f),
                0.6f to Color.Black.copy(0.15f), 1f to Color.Black.copy(0.9f)
            )
        ).displayCutoutPadding()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Round(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onClick = onClose)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = CineColors.TextSecondary, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Round(Icons.Rounded.LockOpen, "Lock controls", onClick = onLock)
            if (canPip) {
                Spacer(Modifier.width(10.dp))
                Round(Icons.Rounded.PictureInPictureAlt, "Picture in picture", onClick = onPip)
            }
        }

        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            if (hasPrevious) Round(Icons.Rounded.SkipPrevious, "Previous episode", onClick = onPrevious)
            Seek(Icons.Rounded.Replay, "-$seekSeconds") { onSeekBy(-seekSeconds * 1000L) }
            Box(
                Modifier.size(76.dp).clip(CircleShape).background(CineColors.Accent)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (isPlaying) "Pause" else "Play",
                    tint = Color(0xFF1A1200), modifier = Modifier.size(44.dp)
                )
                if (showSpinner) CircularProgressIndicator(Modifier.size(76.dp), color = Color.White)
            }
            Seek(Icons.Rounded.Refresh, "+$seekSeconds") { onSeekBy(seekSeconds * 1000L) }
            if (hasNext) Round(Icons.Rounded.SkipNext, "Next episode", onClick = onNext)
        }

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            val max = durationMs.coerceAtLeast(1L).toFloat()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${clock(positionMs)} / ${clock(durationMs)}", color = Color.White,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Chip(Icons.Rounded.FastForward, "Skip 85s") { onSeekBy(85_000L) }
            }
            Slider(
                value = positionMs.toFloat().coerceIn(0f, max),
                onValueChange = { onScrub(it.toLong()) },
                onValueChangeFinished = onScrubEnd,
                valueRange = 0f..max,
                thumb = { Box(Modifier.size(16.dp).clip(CircleShape).background(CineColors.Accent)) },
                track = {
                    Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                        fun bar(fraction: Float, color: Color) = drawRoundRect(
                            color, size = Size(size.width * fraction.coerceIn(0f, 1f), size.height),
                            cornerRadius = CornerRadius(size.height)
                        )
                        bar(1f, Color.White.copy(0.2f))
                        bar(bufferedMs / max, Color.White.copy(0.35f))
                        bar(positionMs / max, CineColors.Accent)
                    }
                }
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Chip(Icons.Rounded.ClosedCaption, "Subtitles", onSubtitles)
                Chip(Icons.Rounded.Audiotrack, "Audio", onAudio)
                Chip(Icons.Rounded.HighQuality, "Quality", onQuality)
                Chip(Icons.Rounded.Layers, "Sources", onSources)
                Chip(Icons.Rounded.Speed, speedLabel, onSpeed)
                Chip(Icons.Rounded.AspectRatio, resizeLabel, onResize)
                Chip(Icons.Rounded.ScreenRotation, "Rotate", onRotate)
            }
        }
    }
}

@Composable
fun LockedOverlay(onUnlock: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = 28.dp), contentAlignment = Alignment.BottomCenter) {
        Chip(Icons.Rounded.Lock, "Tap to unlock", onUnlock)
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp).clip(CircleShape).background(Glass).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, label, tint = Color.White) }
}

@Composable
private fun Seek(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        Modifier.clip(CircleShape).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, "Seek $label seconds", tint = Color.White, modifier = Modifier.size(36.dp))
        Text("${label}s", color = Color.White, fontSize = 11.sp)
    }
}

@Composable
private fun Chip(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Glass).clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Right-side panel used for every player option list. */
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
            Box(Modifier.fillMaxSize().pointerDismiss(onDismissRequest))
            Surface(
                color = containerColor.copy(alpha = 0.97f),
                shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp),
                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(340.dp)
            ) {
                Column(Modifier.safeDrawingPadding().padding(20.dp)) {
                    title()
                    Spacer(Modifier.height(12.dp))
                    Box(Modifier.weight(1f).verticalScroll(rememberScrollState())) { text() }
                    Box(Modifier.align(Alignment.End)) { confirmButton() }
                }
            }
        }
    }
}

private fun Modifier.pointerDismiss(onClick: () -> Unit) = clickable(
    interactionSource = null, indication = null, onClick = onClick
)

private fun clock(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
    else "%02d:%02d".format(s / 60, s % 60)
}
