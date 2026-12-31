package com.cinestream.app.ui.player

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

private val Glass = Color.White.copy(alpha = 0.16f)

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
    var more by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black.copy(0.55f)).safeDrawingPadding()) {
        val play = if (maxWidth < 400.dp || maxHeight < 340.dp) 56.dp else 72.dp
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, color = CineColors.TextSecondary, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onLock) { Icon(Icons.Rounded.LockOpen, "Lock controls", tint = Color.White) }
        }

        // Five equal slots; a missing previous/next keeps its space so nothing shifts.
        Row(Modifier.align(Alignment.Center).fillMaxWidth().widthIn(max = 560.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Slot { if (hasPrevious) Control(Icons.Rounded.SkipPrevious, "Previous episode", onPrevious) }
            Slot { Control(Icons.Rounded.FastRewind, "Back $seekSeconds seconds") { onSeekBy(-seekSeconds * 1000L) } }
            Slot {
                FilledIconButton(onPlayPause, Modifier.size(play)) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (isPlaying) "Pause" else "Play", Modifier.size(play * 0.6f))
                }
                if (showSpinner) CircularProgressIndicator(Modifier.size(play), color = Color.White)
            }
            Slot { Control(Icons.Rounded.FastForward, "Forward $seekSeconds seconds") { onSeekBy(seekSeconds * 1000L) } }
            Slot { if (hasNext) Control(Icons.Rounded.SkipNext, "Next episode", onNext) }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
            val max = durationMs.coerceAtLeast(1L).toFloat()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(clock(positionMs), color = Color.White, fontSize = 12.sp)
                Slider(
                    value = positionMs.toFloat().coerceIn(0f, max),
                    onValueChange = { onScrub(it.toLong()) },
                    onValueChangeFinished = onScrubEnd,
                    valueRange = 0f..max,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp)
                )
                Text(clock(durationMs), color = Color.White, fontSize = 12.sp)
            }
            Row(Modifier.fillMaxWidth()) {
                Tool(Icons.Rounded.ClosedCaption, "Subtitles", Modifier.weight(1f), onSubtitles)
                Tool(Icons.Rounded.Audiotrack, "Audio", Modifier.weight(1f), onAudio)
                Tool(Icons.Rounded.HighQuality, "Quality", Modifier.weight(1f), onQuality)
                Tool(Icons.Rounded.Layers, "Sources", Modifier.weight(1f), onSources)
                Box(Modifier.weight(1f)) {
                    Tool(Icons.Rounded.MoreHoriz, "More", Modifier.fillMaxWidth()) { more = true }
                    DropdownMenu(more, { more = false }) {
                        fun pick(action: () -> Unit) { more = false; action() }
                        DropdownMenuItem({ Text("Speed $speedLabel") }, { pick(onSpeed) })
                        DropdownMenuItem({ Text("Screen: $resizeLabel") }, { pick(onResize) })
                        DropdownMenuItem({ Text("Rotate") }, { pick(onRotate) })
                        DropdownMenuItem({ Text("Skip 85 seconds") }, { pick { onSeekBy(85_000L) } })
                        if (canPip) DropdownMenuItem({ Text("Picture in picture") }, { pick(onPip) })
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.Slot(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.weight(1f), contentAlignment = Alignment.Center, content = content)
}

@Composable
private fun Control(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick, Modifier.size(52.dp)) { Icon(icon, label, Modifier.size(32.dp), Color.White) }
}

@Composable
private fun Tool(icon: ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clickable(onClick = onClick).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(22.dp), Color.White)
        Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
fun LockedOverlay(onUnlock: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(bottom = 28.dp), contentAlignment = Alignment.BottomCenter) {
        Chip(Icons.Rounded.Lock, "Tap to unlock", onUnlock)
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
