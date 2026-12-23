package com.basicplayer

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { App(this) }
            }
        }
    }
}

@Composable
private fun App(activity: ComponentActivity) {
    var tab by remember { mutableIntStateOf(0) }
    var item by remember { mutableStateOf<Item?>(null) }
    var playing by remember { mutableStateOf<String?>(null) }
    var rows by remember { mutableStateOf<List<Row>?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) { rows = null; rows = Addons.home(activity) }

    val url = playing
    val selected = item
    if (url != null) {
        BackHandler { playing = null }
        VideoPlayer(activity, url)
    } else if (selected != null) {
        BackHandler { item = null }
        Details(selected) { playing = it }
    } else {
        Scaffold(bottomBar = {
            NavigationBar {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                NavigationBarItem(tab == 1, { tab = 1 }, { Icon(Icons.Default.Settings, null) }, label = { Text("Addons") })
            }
        }) { pad ->
            Box(Modifier.padding(pad)) {
                if (tab == 0) Home(rows) { item = it } else AddonScreen { reload++ }
            }
        }
    }
}

@Composable
private fun Home(rows: List<Row>?, open: (Item) -> Unit) {
    if (rows == null) return CircularProgressIndicator(Modifier.padding(24.dp))
    if (rows.isEmpty()) return Text("No catalogs yet. Add an addon in the Addons tab.", Modifier.padding(24.dp))
    LazyColumn {
        items(rows) { row ->
            Text(row.title, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 16.dp)) {
                items(row.items) {
                    AsyncImage(it.poster, it.name, Modifier.size(120.dp, 180.dp).clickable { open(it) }, contentScale = ContentScale.Crop)
                }
            }
        }
    }
}

@Composable
private fun Details(item: Item, play: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var videos by remember { mutableStateOf<List<Video>>(emptyList()) }
    var sources by remember { mutableStateOf<List<Source>>(emptyList()) }
    var status by remember { mutableStateOf("Loading…") }
    fun load(id: String) {
        scope.launch {
            status = "Loading…"
            sources = Addons.sources(context, item.type, id)
            status = if (sources.isEmpty()) "No playable links found" else "Choose a source"
        }
    }
    LaunchedEffect(item) {
        videos = if (item.type == "series") Addons.videos(item) else emptyList()
        if (videos.isEmpty()) load(item.id) else status = "Choose an episode"
    }
    LazyColumn(Modifier.fillMaxSize().safeDrawingPadding()) {
        item {
            Text(item.name, Modifier.padding(16.dp), style = MaterialTheme.typography.headlineSmall)
            Text(status, Modifier.padding(horizontal = 16.dp))
        }
        items(sources) { ListItem({ Text(it.title) }, Modifier.clickable { play(it.url) }) }
        items(videos) { ListItem({ Text(it.title) }, Modifier.clickable { load(it.id) }) }
    }
}

@Composable
private fun AddonScreen(changed: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var urls by remember { mutableStateOf(Addons.list(context)) }
    Column(Modifier.padding(16.dp)) {
        OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Addon manifest URL") }, singleLine = true)
        Button({
            scope.launch {
                message = "Adding…"
                runCatching { Addons.add(context, input) }
                    .onSuccess { input = ""; message = "Addon added"; urls = Addons.list(context); changed() }
                    .onFailure { message = "Could not add this addon. Check the URL." }
            }
        }) { Text("Add addon") }
        Text(message)
        LazyColumn {
            items(urls) { url ->
                ListItem(
                    { Text(url) },
                    trailingContent = {
                        IconButton({ Addons.remove(context, url); urls = Addons.list(context); changed() }) {
                            Icon(Icons.Default.Delete, "Remove")
                        }
                    }
                )
            }
        }
    }
}

/** Built-in Media3 controls: play/pause, seek bar, 10s skip. */
@Composable
private fun VideoPlayer(activity: ComponentActivity, url: String) {
    var error by remember { mutableStateOf("") }
    val player = remember(url) {
        ExoPlayer.Builder(activity).setSeekBackIncrementMs(10000).setSeekForwardIncrementMs(10000).build().apply {
            addListener(object : Player.Listener {
                override fun onPlayerError(e: PlaybackException) { error = "Cannot play this video" }
            })
            setMediaItem(MediaItem.fromUri(url))
            prepare()
            play()
        }
    }
    DisposableEffect(player) {
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) player.pause()
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            player.release()
        }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView({ PlayerView(it).apply { this.player = player; keepScreenOn = true } }, Modifier.fillMaxSize())
        Text(error, Modifier.padding(32.dp), color = Color.White)
    }
}
