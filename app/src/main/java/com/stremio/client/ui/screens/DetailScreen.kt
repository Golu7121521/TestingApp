package com.stremio.client.ui.screens

import com.stremio.client.ui.viewmodel.PlaybackRequest
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.client.data.download.VideoDownloader
import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.model.StreamSource
import com.stremio.client.data.model.VideoItem
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    addonBaseUrl: String,
    type: String,
    metaId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onPlayStream: (streamUrl: String, title: String, fileIdx: Int?, headers: Map<String, String>) -> Unit
) {
    val state by viewModel.detailState.collectAsState()
    val streamingServerUrl by viewModel.streamingServerUrl.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(addonBaseUrl, type, metaId) {
        viewModel.loadDetail(addonBaseUrl, type, metaId)
    }

    val meta = state.meta

    fun play(source: StreamSource) {
        val external = source.stream.externalUrl
        val r = resolveStream(source, streamingServerUrl, meta?.name)
        if (r != null) onPlayStream(r.streamUrl, r.title, r.fileIdx, r.headers)
        else if (source.stream.isExternalLinkStream && external != null) openExternalUri(context, external)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (state.isLoadingMeta) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (meta != null) {
                    item { Backdrop(meta) }

                    item {
                        val first = state.streams.firstOrNull {
                            it.stream.isDirectHttpStream || it.stream.isTorrentStream || it.stream.isExternalLinkStream
                        }
                        Button(
                            onClick = { first?.let { play(it) } },
                            enabled = first != null,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(52.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    state.isLoadingStreams -> "Finding streams…"
                                    first == null -> "Not available"
                                    else -> "Play"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!meta.description.isNullOrBlank()) {
                        item { Synopsis(meta.description) }
                    }

                    if (meta.cast.isNotEmpty() || meta.director.isNotEmpty()) {
                        item {
                            Column(Modifier.padding(horizontal = 16.dp)) {
                                if (meta.director.isNotEmpty()) {
                                    Credit("Director", meta.director.joinToString(", "))
                                }
                                if (meta.cast.isNotEmpty()) {
                                    Credit("Cast", meta.cast.take(6).joinToString(", "))
                                }
                            }
                        }
                    }

                    if (meta.videos.isNotEmpty()) {
                        item {
                            Episodes(
                                videos = meta.videos,
                                selectedId = state.selectedEpisodeId,
                                onSelect = { viewModel.selectEpisode(type, it) }
                            )
                        }
                    }
                }

                item {
                    Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("Available Streams", Modifier.weight(1f))
                        IconButton(onClick = { viewModel.reloadStreams(type) }, enabled = !state.isLoadingStreams) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload links")
                        }
                    }
                }

                if (state.isLoadingStreams) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (state.streams.isEmpty()) {
                    item {
                        Text(
                            text = "No streams found from your installed addons.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                } else {
                    items(state.streams) { source ->
                        val stream = source.stream
                        val displayTitle = meta?.name ?: stream.displayName

                        Box(Modifier.padding(horizontal = 16.dp)) {
                            StreamSourceRow(
                                source = source,
                                onClick = { play(source) },
                                onDownload = when {
                                    stream.isDirectHttpStream -> {
                                        { VideoDownloader.downloadDirectVideo(context, stream.url!!, displayTitle) }
                                    }
                                    stream.isTorrentStream -> {
                                        {
                                            val magnetUri = stream.buildMagnetUri(displayTitle)
                                            if (magnetUri != null) {
                                                VideoDownloader.downloadTorrentVideo(context, magnetUri, stream.fileIdx)
                                            }
                                        }
                                    }
                                    else -> null
                                }
                            )
                        }
                    }
                }
            }
        }

        val library by viewModel.library.collectAsState()
        if (meta != null) {
            IconButton(
                onClick = { viewModel.toggleLibrary(listOf(addonBaseUrl, type, metaId, meta.name, meta.poster.orEmpty())) },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(
                    if (library.any { it[2] == metaId }) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "Save to library", tint = Color.White
                )
            }
        }

        // Floating back button over the artwork
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(8.dp)
                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
    }
}

@Composable
private fun Backdrop(meta: MetaDetail) {
    val background = MaterialTheme.colorScheme.background
    Box(modifier = Modifier.fillMaxWidth().height(460.dp)) {
        AsyncImage(
            model = meta.background?.takeIf { it.isNotBlank() } ?: meta.poster,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.35f),
                    0.35f to Color.Transparent,
                    0.75f to background.copy(alpha = 0.8f),
                    1f to background
                )
            )
        )
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = meta.name,
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            val facts = listOfNotNull(
                meta.displayYear.takeIf { it.isNotBlank() },
                meta.runtime?.takeIf { it.isNotBlank() },
                meta.imdbRating?.takeIf { it.isNotBlank() }?.let { "★ $it IMDb" }
            ).joinToString("  •  ")
            if (facts.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(facts, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            if (meta.genres.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    meta.genres.take(3).forEach { genre ->
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            modifier = Modifier
                                .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Synopsis(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clickable { expanded = !expanded }.padding(horizontal = 16.dp)) {
        SectionHeader("Storyline")
        Spacer(Modifier.height(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun Credit(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp)
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Episodes(videos: List<VideoItem>, selectedId: String?, onSelect: (String) -> Unit) {
    val seasons = videos.mapNotNull { it.season }.distinct().sorted()
    val selectedSeason = videos.firstOrNull { it.id == selectedId }?.season
    var season by rememberSaveable { mutableStateOf(selectedSeason ?: seasons.firstOrNull()) }
    val visible = if (seasons.isEmpty()) videos else videos.filter { it.season == season }

    Column {
        SectionHeader("Episodes", Modifier.padding(horizontal = 16.dp))
        if (seasons.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp)
            ) {
                items(seasons) { number ->
                    FilterChip(
                        selected = number == season,
                        onClick = { season = number },
                        label = { Text(if (number == 0) "Specials" else "Season $number") }
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visible) { video ->
                val selected = video.id == selectedId
                val shape = RoundedCornerShape(12.dp)
                Column(Modifier.width(180.dp).clip(shape).clickable { onSelect(video.id) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.08f),
                                shape
                            )
                    ) {
                        AsyncImage(
                            model = video.thumbnail,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                .padding(6.dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = (video.episode?.let { "$it. " } ?: "") + video.displayTitle,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun openExternalUri(context: Context, uriString: String): Boolean {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
private fun StreamSourceRow(
    source: StreamSource,
    onClick: () -> Unit,
    onDownload: (() -> Unit)?
) {
    val stream = source.stream
    val isPlayable = stream.isDirectHttpStream || stream.isExternalLinkStream || stream.isTorrentStream

    val icon = when {
        stream.isDirectHttpStream || stream.isTorrentStream -> Icons.Default.PlayArrow
        else -> Icons.AutoMirrored.Filled.OpenInNew
    }

    val badge = when {
        stream.isDirectHttpStream -> "HTTP"
        stream.isTorrentStream -> "TORRENT"
        stream.isExternalLinkStream -> "EXTERNAL"
        else -> ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isPlayable, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.06f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPlayable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${source.addonName} • ${stream.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                if (badge.isNotBlank()) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stream.displayDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDownload != null) {
                IconButton(onClick = onDownload) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download Video",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

internal fun resolveStream(source: StreamSource, serverUrl: String, name: String?): PlaybackRequest? {
    val stream = source.stream
    val title = name ?: stream.displayName
    if (stream.isDirectHttpStream) {
        return PlaybackRequest(streamUrl = stream.url!!, title = title, headers = stream.behaviorHints?.proxyHeaders?.request.orEmpty())
    }
    if (!stream.isTorrentStream) return null
    val server = serverUrl.trim().trimEnd('/')
    if (server.isNotBlank()) {
        return PlaybackRequest(streamUrl = "$server/${stream.infoHash}/${stream.fileIdx ?: 0}", title = title)
    }
    return stream.buildMagnetUri(title)?.let { PlaybackRequest(streamUrl = it, title = title, fileIdx = stream.fileIdx) }
}
