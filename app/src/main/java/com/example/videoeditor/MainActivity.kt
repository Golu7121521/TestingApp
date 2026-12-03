@file:OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)

package com.example.videoeditor

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.aspectRatio
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { EditorScreen() }
            }
        }
    }
}

private val TABS = listOf("Trim", "Speed", "Basic", "Filters", "Stickers", "Text", "Music", "Cutout")
private val EMOJIS = listOf(
    "😀", "😂", "😍", "😎", "🔥", "❤️", "💯", "⭐", "✨", "🎉", "🎵", "👍", "👏", "🙌", "😭", "🥳",
    "💥", "🌈", "☀️", "🌙", "🍕", "🎬", "📸", "💎", "👑", "🚀", "🦄", "🐶", "🐱", "🌸", "⚡", "💖",
    "🎧", "🏆", "😜", "🤩", "😱", "🙏", "💪", "🎈"
)
private val TEXT_COLORS = listOf(
    "White" to android.graphics.Color.WHITE, "Yellow" to android.graphics.Color.YELLOW,
    "Red" to android.graphics.Color.RED, "Cyan" to android.graphics.Color.CYAN,
    "Green" to android.graphics.Color.GREEN, "Black" to android.graphics.Color.BLACK
)

private fun fmt(ms: Long): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

@Composable
fun Chip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    if (selected) Button(onClick, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(label) }
    else OutlinedButton(onClick, contentPadding = PaddingValues(horizontal = 12.dp)) { Text(label) }
}

@Composable
fun EditorScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = remember { EditorState() }
    var tab by remember { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val exo = remember { ExoPlayer.Builder(ctx).build().apply { repeatMode = Player.REPEAT_MODE_ONE } }
    DisposableEffect(Unit) { onDispose { exo.release() } }

    LaunchedEffect(Unit) {
        Cutout.dir(ctx).listFiles()?.sortedByDescending { it.lastModified() }?.let { s.cutouts.addAll(it) }
    }
    LaunchedEffect(s.uri, s.trimVersion) {
        val u = s.uri ?: return@LaunchedEffect
        val start = (s.trimStart * s.durationMs).toLong()
        val end = (s.trimEnd * s.durationMs).toLong()
        val mi = MediaItem.Builder().setUri(u).setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setStartPositionMs(start).setEndPositionMs(end).build()
        ).build()
        exo.setMediaItem(mi)
        exo.prepare()
        exo.playWhenReady = true
    }
    LaunchedEffect(s.rotation, s.filter) {
        exo.setVideoEffects(s.rotationEffects() + s.filter.effects())
    }
    LaunchedEffect(s.speed) { exo.setPlaybackSpeed(s.speed) }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) s.load(ctx, u)
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Video Editor", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = {
                pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            }) { Text(if (s.uri == null) "Select video" else "Change") }
            Spacer(Modifier.width(8.dp))
            Button(enabled = s.uri != null && !exporting, onClick = {
                scope.launch {
                    exporting = true; progress = 0f; exo.pause()
                    try {
                        Exporter.run(ctx, s) { progress = it }
                        Toast.makeText(ctx, "Saved to Movies/VideoEditor", Toast.LENGTH_LONG).show()
                    } catch (e: Exception) {
                        Toast.makeText(ctx, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
                    } finally { exporting = false; exo.play() }
                }
            }) { Text("Export") }
        }

        if (s.uri == null) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Tap \"Select video\" to start editing")
            }
        } else {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Preview(s, exo)
            }
            val sel = s.overlays.firstOrNull { it.id == s.selectedId }
            if (sel != null) {
                Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Size")
                    Slider(
                        value = sel.size, valueRange = 0.04f..0.6f,
                        onValueChange = { v -> s.update(sel.id) { it.copy(size = v) } },
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                    )
                    TextButton(onClick = { s.remove(sel.id) }) { Text("Delete") }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
                TABS.forEachIndexed { i, n -> Chip(n, tab == i) { tab = i }; Spacer(Modifier.width(6.dp)) }
            }
            Box(Modifier.fillMaxWidth().height(190.dp).padding(12.dp)) {
                when (tab) {
                    0 -> TrimPanel(s)
                    1 -> SpeedPanel(s)
                    2 -> BasicPanel(s)
                    3 -> FilterPanel(s)
                    4 -> StickerPanel(s)
                    5 -> TextPanel(s)
                    6 -> MusicPanel(s)
                    7 -> CutoutPanel(s)
                }
            }
        }
    }

    if (exporting) {
        AlertDialog(
            onDismissRequest = {}, confirmButton = {},
            title = { Text("Exporting video…") },
            text = {
                Column {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("${(progress * 100).toInt()}%  Please keep the app open.")
                }
            }
        )
    }
}

@Composable
fun Preview(s: EditorState, exo: ExoPlayer) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.aspectRatio(s.dispW.toFloat() / s.dispH).background(Color.Black)) {
        val bw = constraints.maxWidth.toFloat()
        val bh = constraints.maxHeight.toFloat()
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { c -> PlayerView(c).apply { useController = false; this.player = exo } }
        )
        s.overlays.forEach { o ->
            key(o.id) {
                val selected = s.selectedId == o.id
                val m = Modifier
                    .offset { IntOffset((o.x * bw).roundToInt(), (o.y * bh).roundToInt()) }
                    .graphicsLayer { translationX = -size.width / 2f; translationY = -size.height / 2f }
                    .then(if (selected) Modifier.border(1.dp, Color.White) else Modifier)
                    .pointerInput(o.id, bw, bh) {
                        detectDragGestures(onDragStart = { s.selectedId = o.id }) { change, drag ->
                            change.consume()
                            s.update(o.id) {
                                it.copy(
                                    x = (it.x + drag.x / bw).coerceIn(0f, 1f),
                                    y = (it.y + drag.y / bh).coerceIn(0f, 1f)
                                )
                            }
                        }
                    }
                    .pointerInput(o.id) { detectTapGestures { s.selectedId = o.id } }
                if (o.kind == Kind.IMAGE) {
                    val bmp = remember(o.content) { BitmapFactory.decodeFile(o.content) }
                    if (bmp != null) {
                        val hDp = with(density) { (o.size * bh).toDp() }
                        val wDp = hDp * (bmp.width.toFloat() / bmp.height)
                        val img = remember(bmp) { bmp.asImageBitmap() }
                        Image(img, null, m.size(wDp, hDp))
                    }
                } else {
                    Text(
                        o.content, modifier = m, softWrap = false,
                        color = Color(o.color), fontWeight = FontWeight.Bold,
                        fontSize = with(density) { (o.size * bh).toSp() },
                        style = TextStyle(shadow = if (o.kind == Kind.TEXT) Shadow(Color.Black, blurRadius = 6f) else null)
                    )
                }
            }
        }
    }
}

@Composable
fun TrimPanel(s: EditorState) {
    Column {
        Text("Start ${fmt((s.trimStart * s.durationMs).toLong())}  —  End ${fmt((s.trimEnd * s.durationMs).toLong())}")
        RangeSlider(
            value = s.trimStart..s.trimEnd,
            onValueChange = { r -> if (r.endInclusive - r.start > 0.02f) { s.trimStart = r.start; s.trimEnd = r.endInclusive } },
            onValueChangeFinished = { s.trimVersion++ },
            valueRange = 0f..1f
        )
        Text("Drag the handles to cut the video.", fontSize = 12.sp)
    }
}

@Composable
fun SpeedPanel(s: EditorState) {
    Column {
        Text("Playback speed: ${s.speed}x")
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf(0.5f, 0.75f, 1f, 1.5f, 2f, 3f).forEach { v ->
                Chip("${v}x", s.speed == v) { s.speed = v }; Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
fun BasicPanel(s: EditorState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            Chip("Rotate 90°") { s.rotation = (s.rotation + 90) % 360 }
            Spacer(Modifier.width(8.dp))
            Chip(if (s.muteOriginal) "Original audio: OFF" else "Original audio: ON", s.muteOriginal) {
                s.muteOriginal = !s.muteOriginal
            }
        }
        Text("Rotation: ${s.rotation}°", fontSize = 12.sp)
    }
}

@Composable
fun FilterPanel(s: EditorState) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Filter.values().forEach { f -> Chip(f.label, s.filter == f) { s.filter = f }; Spacer(Modifier.width(6.dp)) }
    }
}

@Composable
fun StickerPanel(s: EditorState) {
    Column {
        if (s.cutouts.isNotEmpty()) {
            Text("My cutouts", fontSize = 12.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(s.cutouts.toList()) { f ->
                    val bmp = remember(f.path) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }
                    if (bmp != null) Image(
                        bmp, null,
                        Modifier.height(44.dp).clickable {
                            s.add(Overlay(System.nanoTime(), Kind.IMAGE, f.path, size = 0.4f))
                        }
                    )
                }
            }
        }
        LazyVerticalGrid(columns = GridCells.Adaptive(48.dp)) {
            items(EMOJIS) { e ->
                Text(
                    e, fontSize = 28.sp,
                    modifier = Modifier.clickable { s.add(Overlay(System.nanoTime(), Kind.EMOJI, e, size = 0.15f)) }
                )
            }
        }
    }
}

@Composable
fun TextPanel(s: EditorState) {
    var text by remember { mutableStateOf("") }
    var color by remember { mutableIntStateOf(android.graphics.Color.WHITE) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            label = { Text("Your text") }, modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            TEXT_COLORS.forEach { (_, c) ->
                Box(
                    Modifier.padding(end = 8.dp).size(30.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(Color(c))
                        .border(if (c == color) 3.dp else 1.dp, Color.Gray, androidx.compose.foundation.shape.CircleShape)
                        .clickable { color = c }
                )
            }
            Button(enabled = text.isNotBlank(), onClick = {
                s.add(Overlay(System.nanoTime(), Kind.TEXT, text.trim(), color = color, size = 0.08f))
                text = ""
            }) { Text("Add text") }
        }
    }
}

@Composable
fun MusicPanel(s: EditorState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var playingId by remember { mutableStateOf<String?>(null) }
    val mp = remember { arrayOfNulls<MediaPlayer>(1) }
    DisposableEffect(Unit) { onDispose { mp[0]?.release(); mp[0] = null } }
    fun stop() { mp[0]?.release(); mp[0] = null; playingId = null }

    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            var name = "Device audio"
            ctx.contentResolver.query(u, null, null, null, null)?.use { c ->
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0 && c.moveToFirst()) name = c.getString(i)
            }
            s.track = null; s.musicUri = u; s.musicName = name
        }
    }

    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Selected: ${s.musicName}", fontWeight = FontWeight.Bold)
        Row {
            Chip("No music") { s.track = null; s.musicUri = null; s.musicName = "None" }
            Spacer(Modifier.width(6.dp))
            Chip("Pick from device") { pickAudio.launch(arrayOf("audio/*")) }
        }
        Text("Built-in royalty-free tracks", fontSize = 12.sp)
        MusicGen.tracks.forEach { t ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.name, Modifier.weight(1f))
                TextButton(onClick = {
                    if (playingId == t.id) stop() else scope.launch {
                        val f = withContext(Dispatchers.IO) {
                            File(ctx.cacheDir, "prev_${t.id}.wav").also { if (!it.exists()) MusicGen.write(it, t, 20000) }
                        }
                        stop()
                        mp[0] = MediaPlayer().apply { setDataSource(f.path); prepare(); isLooping = true; start() }
                        playingId = t.id
                    }
                }) { Text(if (playingId == t.id) "Stop" else "Play") }
                Chip("Use", s.track?.id == t.id) { s.track = t; s.musicUri = null; s.musicName = t.name }
            }
        }
    }
}

@Composable
fun CutoutPanel(s: EditorState) {
    val ctx = LocalContext.current
    var status by remember { mutableStateOf("Pick a photo of a person to remove its background.") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { u ->
        if (u != null) {
            status = "Processing…"
            Cutout.remove(ctx, u) { f, err ->
                if (f != null) {
                    s.cutouts.add(0, f)
                    s.add(Overlay(System.nanoTime(), Kind.IMAGE, f.path, size = 0.4f))
                    status = "Done! The cutout was added to your video as a sticker."
                } else status = "Failed: $err"
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = {
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text("Pick photo & remove background") }
        Text(status, fontSize = 13.sp)
    }
}
