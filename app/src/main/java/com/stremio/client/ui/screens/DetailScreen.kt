package com.stremio.client.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.stremio.client.data.repository.TmdbSource
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.PlayLoading
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.viewmodel.MainViewModel
import com.stremio.client.ui.viewmodel.PlaybackRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    addonBaseUrl: String,
    type: String,
    metaId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit,
    onPlayStream: (streamUrl: String, title: String, fileIdx: Int?, headers: Map<String, String>) -> Unit
) {
    val state by viewModel.detailState.collectAsState()
    val streamingServerUrl by viewModel.streamingServerUrl.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(addonBaseUrl, type, metaId) {
        viewModel.loadDetail(addonBaseUrl, type, metaId)
    }

    val meta = state.meta
    val library by viewModel.library.collectAsState()
    var pendingPlay by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var lang by remember { mutableStateOf("All") }
    var quality by remember { mutableStateOf("All") }

    // Record in Recently Viewed as soon as metadata loads
    LaunchedEffect(meta?.id, meta?.name) {
        val loaded = meta ?: return@LaunchedEffect
        if (loaded.name.isNotBlank()) {
            History.add(
                context,
                "viewed",
                listOf(addonBaseUrl, type, metaId, loaded.name, loaded.poster.orEmpty())
            )
        }
    }

    fun saveHistory(key: String) = History.add(
        context,
        key,
        listOf(addonBaseUrl, type, metaId, meta?.name.orEmpty(), meta?.poster.orEmpty())
    )

    fun play(source: StreamSource) {
        saveHistory("recent")
        val external = source.stream.externalUrl
        val r = resolveStream(source, streamingServerUrl, meta?.name)
        if (r != null) onPlayStream(r.streamUrl, r.title, r.fileIdx, r.headers)
        else if (source.stream.isExternalLinkStream && external != null) openExternalUri(context, external)
    }

    LaunchedEffect(pendingPlay, state.isLoadingStreams) {
        if (pendingPlay && !state.isLoadingStreams) {
            pendingPlay = false
            val prefs = context.getSharedPreferences("prefs", 0)
            val wantedLang = prefs.getString("lang", "Hindi") ?: "Hindi"
            val wantedQuality = prefs.getString("quality", "Auto (Best)") ?: "Auto (Best)"
            val defaultOrder = listOf("1080p", "720p", "480p", "2K", "4K", "Other")

            val best = state.streams
                .filter { resolveStream(it, streamingServerUrl, meta?.name) != null }
                .minByOrNull { source ->
                    val langs = languagesOf(source)
                    val lScore = when {
                        wantedLang == "Original" -> 0
                        wantedLang in langs -> 0
                        "Multi" in langs -> 1
                        else -> 2
                    }
                    val q = qualityOf(source)
                    val qScore = if (wantedQuality != "Auto (Best)" && q.equals(wantedQuality, ignoreCase = true)) {
                        0
                    } else {
                        defaultOrder.indexOf(q).let { if (it == -1) 6 else it + 1 }
                    }
                    lScore * 10 + qScore
                }
            if (best != null) play(best)
            else android.widget.Toast.makeText(
                context,
                listOfNotNull("No playable link found", viewModel.streamError).joinToString("\n"),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    if (sheet) {
        ModalBottomSheet(onDismissRequest = { sheet = false }) {
            val links = state.streams.filter {
                val url = it.stream.url.orEmpty()
                it.stream.isTorrentStream || (it.stream.isDirectHttpStream && ".m3u8" !in url && ".mpd" !in url)
            }
            listOf(
                Triple(links.flatMap { languagesOf(it) }.distinct(), lang) { v: String -> lang = v },
                Triple(links.map { qualityOf(it) }.distinct(), quality) { v: String -> quality = v }
            ).forEach { (options, chosen, pick) ->
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listOf("All") + options) {
                        FilterChip(selected = it == chosen, onClick = { pick(it) }, label = { Text(it) })
                    }
                }
            }
            if (state.isLoadingStreams) Loader(Modifier.align(Alignment.CenterHorizontally).padding(24.dp))
            else if (links.isEmpty()) Text("No downloadable links found.", Modifier.padding(16.dp))
            LazyColumn(
                Modifier.heightIn(max = 420.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(links.filter { (lang == "All" || lang in languagesOf(it)) && (quality == "All" || quality == qualityOf(it)) }) { source ->
                    val r = resolveStream(source, "", meta?.name)
                    val start = {
                        if (r != null) {
                            if (".m3u8" !in r.streamUrl && ".mpd" !in r.streamUrl) saveHistory("downloaded")
                            if (source.stream.isTorrentStream) {
                                VideoDownloader.downloadTorrentVideo(
                                    context = context,
                                    magnetUri = r.streamUrl,
                                    fileIdx = r.fileIdx,
                                    title = r.title,
                                    poster = meta?.poster
                                )
                            } else {
                                VideoDownloader.downloadDirectVideo(
                                    context = context,
                                    url = r.streamUrl,
                                    title = r.title,
                                    headers = r.headers,
                                    poster = meta?.poster
                                )
                            }
                            sheet = false
                        }
                    }
                    val size = Regex("""\d+(\.\d+)?\s?[GM]B""", RegexOption.IGNORE_CASE)
                        .find(source.stream.displayDescription)?.value
                    Text("${qualityOf(source)}, ${size ?: "size unknown"}", color = MaterialTheme.colorScheme.primary)
                    StreamSourceRow(source = source, onClick = start, onDownload = start)
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (state.isLoadingMeta) {
            Loader(Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                if (meta != null) {
                    item { Backdrop(meta) }

                    item {
                        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(
                                onClick = { pendingPlay = true; viewModel.ensureStreams(type) },
                                modifier = Modifier.weight(1f).height(52.dp)
                            ) {
                                if (pendingPlay) PlayLoading() else {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                    Text("Play", fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceEvenly) {
                                IconButton(onClick = { sheet = true; viewModel.ensureStreams(type) }) {
                                    Icon(Icons.Default.Download, contentDescription = "Download")
                                }
                                IconButton(onClick = {
                                    viewModel.toggleLibrary(listOf(addonBaseUrl, type, metaId, meta.name, meta.poster.orEmpty()))
                                }) {
                                    Icon(
                                        if (library.any { it[2] == metaId }) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                        contentDescription = "Save to library"
                                    )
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

                    if (state.isLoadingRelated || state.related.isNotEmpty()) {
                        item(key = "related_section") {
                            Column {
                                SectionHeader(
                                    title = if (type == "series") "Related Web Series" else "Related Movies",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (state.isLoadingRelated && state.related.isEmpty()) {
                                        items(List(4) { it }) {
                                            ShimmerBox(Modifier.size(width = 122.dp, height = 183.dp))
                                        }
                                    } else {
                                        items(state.related) { relatedItem ->
                                            PosterCard(
                                                name = relatedItem.name,
                                                poster = relatedItem.poster,
                                                year = relatedItem.displayYear,
                                                rating = relatedItem.imdbRating,
                                                modifier = Modifier.width(122.dp)
                                            ) {
                                                onMetaClick(
                                                    TmdbSource.BASE,
                                                    relatedItem.type.ifBlank { type },
                                                    relatedItem.id
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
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
        return PlaybackRequest(
            streamUrl = stream.url!!,
            title = title,
            headers = stream.behaviorHints?.proxyHeaders?.request.orEmpty()
        )
    }
    if (!stream.isTorrentStream) return null
    val server = serverUrl.trim().trimEnd('/')
    if (server.isNotBlank()) {
        return PlaybackRequest(streamUrl = "$server/${stream.infoHash}/${stream.fileIdx ?: 0}", title = title)
    }
    return stream.buildMagnetUri(title)?.let {
        PlaybackRequest(streamUrl = it, title = title, fileIdx = stream.fileIdx)
    }
}

private fun textOf(s: StreamSource) = "${s.stream.displayName} ${s.stream.displayDescription}".lowercase()

internal fun languagesOf(s: StreamSource): List<String> {
    val t = textOf(s)
    return listOf(
        "Hindi" to "hindi|\bhin\b",
        "English" to "english|\beng\b",
        "Tamil" to "tamil|\btam\b",
        "Telugu" to "telugu|\btel\b",
        "Malayalam" to "malayalam|\bmal\b",
        "Kannada" to "kannada|\bkan\b",
        "Multi" to "multi|dual"
    ).filter { Regex(it.second).containsMatchIn(t) }.map { it.first }
}

internal fun qualityOf(s: StreamSource): String {
    val t = textOf(s)
    return when {
        "2160" in t || Regex("\b4k\b").containsMatchIn(t) -> "4K"
        "1440" in t || Regex("\b2k\b").containsMatchIn(t) -> "2K"
        "1080" in t -> "1080p"
        "720" in t -> "720p"
        "480" in t -> "480p"
        else -> "Other"
    }
}
