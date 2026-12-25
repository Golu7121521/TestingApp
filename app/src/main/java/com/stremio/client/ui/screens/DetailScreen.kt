package com.stremio.client.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stremio.client.data.download.VideoDownloader
import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.model.StreamSource
import com.stremio.client.data.model.VideoItem
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.MediaBadge
import com.stremio.client.ui.components.PlayLoading
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.theme.OttColors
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
    val isSaved = library.any { it[2] == metaId }
    var pendingPlay by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var lang by remember { mutableStateOf("All") }
    var quality by remember { mutableStateOf("All") }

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
            val wanted = context.getSharedPreferences("prefs", 0).getString("lang", "Hindi")!!
            val best = state.streams
                .filter { resolveStream(it, streamingServerUrl, meta?.name) != null }
                .minByOrNull {
                    val langs = languagesOf(it)
                    val l = if (wanted in langs) 0 else if ("Multi" in langs) 1 else 2
                    l * 10 + listOf("1080p", "720p", "480p", "Other", "2K", "4K").indexOf(qualityOf(it))
                }
            if (best != null) play(best)
            else android.widget.Toast.makeText(context, "No playable link found", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    if (sheet) {
        ModalBottomSheet(
            onDismissRequest = { sheet = false },
            containerColor = OttColors.BackgroundSecondary,
            contentColor = OttColors.TextPrimary
        ) {
            val links = state.streams.filter {
                val url = it.stream.url.orEmpty()
                it.stream.isTorrentStream || (it.stream.isDirectHttpStream && ".m3u8" !in url && ".mpd" !in url)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                SectionHeader(
                    title = "Download Streams",
                    subtitle = if (state.isLoadingStreams) "Searching available sources..." else "${links.size} downloadable links found",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(12.dp))

                val langOptions = links.flatMap { languagesOf(it) }.distinct()
                val qualityOptions = links.map { qualityOf(it) }.distinct()

                if (langOptions.isNotEmpty()) {
                    FilterPillRow(
                        options = listOf("All") + langOptions,
                        selected = lang,
                        onSelect = { lang = it }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                if (qualityOptions.isNotEmpty()) {
                    FilterPillRow(
                        options = listOf("All") + qualityOptions,
                        selected = quality,
                        onSelect = { quality = it }
                    )
                    Spacer(Modifier.height(10.dp))
                }

                HorizontalDivider(color = OttColors.Divider, thickness = 0.75.dp)

                if (state.isLoadingStreams) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Loader()
                    }
                } else if (links.isEmpty()) {
                    Text(
                        text = "No downloadable links found for this title.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttColors.TextSecondary,
                        modifier = Modifier.padding(20.dp)
                    )
                } else {
                    val filtered = links.filter {
                        (lang == "All" || lang in languagesOf(it)) &&
                            (quality == "All" || quality == qualityOf(it))
                    }
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 420.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered) { source ->
                            val r = resolveStream(source, "", meta?.name)
                            val start = {
                                if (r != null) {
                                    if (".m3u8" !in r.streamUrl && ".mpd" !in r.streamUrl) saveHistory("downloaded")
                                    if (source.stream.isTorrentStream) VideoDownloader.downloadTorrentVideo(context, r.streamUrl, r.fileIdx)
                                    else VideoDownloader.downloadDirectVideo(context, r.streamUrl, r.title, r.headers)
                                }
                            }
                            val size = Regex("""\d+(\.\d+)?\s?[GM]B""", RegexOption.IGNORE_CASE)
                                .find(source.stream.displayDescription)?.value
                            StreamSourceRow(
                                source = source,
                                qualityLabel = qualityOf(source),
                                sizeLabel = size,
                                onClick = start,
                                onDownload = start
                            )
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OttColors.BackgroundPrimary)
    ) {
        if (state.isLoadingMeta) {
            Loader(Modifier.align(Alignment.Center))
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(bottom = 48.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (meta != null) {
                    item(key = "backdrop") {
                        DetailBackdrop(meta = meta, fallbackType = type)
                    }

                    item(key = "actions") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    pendingPlay = true
                                    viewModel.ensureStreams(type)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OttColors.AccentPrimary,
                                    contentColor = Color.White
                                )
                            ) {
                                if (pendingPlay) {
                                    PlayLoading()
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Watch Now",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        sheet = true
                                        viewModel.ensureStreams(type)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, OttColors.Divider),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = OttColors.CardSurface,
                                        contentColor = OttColors.TextPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = "Download",
                                        tint = OttColors.AccentSecondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Download", fontWeight = FontWeight.SemiBold)
                                }

                                OutlinedButton(
                                    onClick = {
                                        viewModel.toggleLibrary(
                                            listOf(addonBaseUrl, type, metaId, meta.name, meta.poster.orEmpty())
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSaved) OttColors.AccentPrimary else OttColors.Divider
                                    ),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = if (isSaved) OttColors.AccentContainer else OttColors.CardSurface,
                                        contentColor = if (isSaved) OttColors.AccentSecondary else OttColors.TextPrimary
                                    )
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = "Save to library",
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (isSaved) "In Watchlist" else "Watchlist",
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (meta.videos.isNotEmpty()) {
                        item(key = "episodes") {
                            EpisodesSection(
                                videos = meta.videos,
                                selectedId = state.selectedEpisodeId,
                                onSelect = { viewModel.selectEpisode(type, it) }
                            )
                        }
                    }

                    if (!meta.description.isNullOrBlank()) {
                        item(key = "synopsis") {
                            SynopsisCard(meta.description)
                        }
                    }

                    if (meta.cast.isNotEmpty() || meta.director.isNotEmpty()) {
                        item(key = "credits") {
                            CreditsSection(
                                directors = meta.director,
                                cast = meta.cast
                            )
                        }
                    }
                }
            }
        }

        // Floating top bar over artwork
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color(0xA6090A0F))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            if (meta != null) {
                IconButton(
                    onClick = {
                        viewModel.toggleLibrary(
                            listOf(addonBaseUrl, type, metaId, meta.name, meta.poster.orEmpty())
                        )
                    },
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xA6090A0F))
                        .border(
                            1.dp,
                            if (isSaved) OttColors.AccentPrimary else Color.White.copy(alpha = 0.16f),
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Save to library",
                        tint = if (isSaved) OttColors.AccentSecondary else Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailBackdrop(meta: MetaDetail, fallbackType: String) {
    val context = LocalContext.current
    val mediaType = meta.type.ifBlank { fallbackType }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
            .background(OttColors.BackgroundSecondary)
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(meta.background?.takeIf { it.isNotBlank() } ?: meta.poster)
                .crossfade(300)
                .build(),
            contentDescription = meta.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to OttColors.BackgroundPrimary.copy(alpha = 0.55f),
                        0.32f to Color.Transparent,
                        0.68f to OttColors.BackgroundPrimary.copy(alpha = 0.85f),
                        1.0f to OttColors.BackgroundPrimary
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MediaBadge(
                    text = if (mediaType.equals("series", ignoreCase = true)) "SERIES" else "MOVIE",
                    containerColor = OttColors.AccentPrimary.copy(alpha = 0.28f),
                    contentColor = OttColors.AccentSecondary
                )
                if (!meta.imdbRating.isNullOrBlank()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xCC090A0F))
                            .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = OttColors.RatingGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${meta.imdbRating} IMDb",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                if (meta.displayYear.isNotBlank()) {
                    Text(
                        text = meta.displayYear,
                        style = MaterialTheme.typography.labelMedium,
                        color = OttColors.TextSecondary
                    )
                }
                if (!meta.runtime.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = OttColors.TextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = meta.runtime,
                            style = MaterialTheme.typography.labelMedium,
                            color = OttColors.TextSecondary
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = meta.name,
                style = MaterialTheme.typography.displaySmall,
                color = OttColors.TextPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (meta.genres.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(meta.genres.take(5)) { genre ->
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.labelSmall,
                            color = OttColors.TextSecondary,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(OttColors.CardSurface.copy(alpha = 0.85f))
                                .border(1.dp, OttColors.Divider, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SynopsisCard(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(OttColors.CardSurface)
            .border(1.dp, OttColors.Divider, shape)
            .clickable { expanded = !expanded }
            .padding(16.dp)
    ) {
        SectionHeader("Storyline")
        Spacer(Modifier.height(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = OttColors.TextSecondary,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (expanded) "Show less" else "Read more",
            style = MaterialTheme.typography.labelMedium,
            color = OttColors.AccentSecondary
        )
    }
}

@Composable
private fun CreditsSection(
    directors: List<String>,
    cast: List<String>
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(OttColors.CardSurface)
            .border(1.dp, OttColors.Divider, shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader("Cast & Crew")
        if (directors.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Director",
                    style = MaterialTheme.typography.labelSmall,
                    color = OttColors.TextMuted
                )
                Text(
                    text = directors.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OttColors.TextPrimary,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        if (cast.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Starring",
                    style = MaterialTheme.typography.labelSmall,
                    color = OttColors.TextMuted
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(cast.take(10)) { actor ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(OttColors.BackgroundSecondary)
                                .border(1.dp, OttColors.Divider, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = OttColors.AccentSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = actor,
                                style = MaterialTheme.typography.bodySmall,
                                color = OttColors.TextPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodesSection(
    videos: List<VideoItem>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    val seasons = videos.mapNotNull { it.season }.distinct().sorted()
    val selectedSeason = videos.firstOrNull { it.id == selectedId }?.season
    var season by rememberSaveable { mutableStateOf(selectedSeason ?: seasons.firstOrNull()) }
    val visible = if (seasons.isEmpty()) videos else videos.filter { it.season == season }
    val context = LocalContext.current

    Column {
        SectionHeader(
            title = "Episodes",
            subtitle = "${visible.size} available",
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        if (seasons.size > 1) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(seasons) { number ->
                    val active = number == season
                    val bg by animateColorAsState(
                        targetValue = if (active) OttColors.AccentPrimary else OttColors.CardSurface,
                        animationSpec = tween(180),
                        label = "seasonBg"
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(bg)
                            .border(1.dp, if (active) OttColors.AccentPrimary else OttColors.Divider, CircleShape)
                            .clickable { season = number }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (number == 0) "Specials" else "Season $number",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color.White else OttColors.TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visible, key = { it.id }) { video ->
                val selected = video.id == selectedId
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .width(204.dp)
                        .clip(shape)
                        .background(if (selected) OttColors.AccentContainer.copy(alpha = 0.55f) else OttColors.CardSurface)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) OttColors.AccentPrimary else OttColors.Divider,
                            shape = shape
                        )
                        .clickable { onSelect(video.id) }
                        .padding(bottom = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(OttColors.BackgroundSecondary)
                    ) {
                        if (!video.thumbnail.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(video.thumbnail)
                                    .crossfade(200)
                                    .build(),
                                contentDescription = video.displayTitle,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Movie,
                                contentDescription = null,
                                tint = OttColors.TextMuted,
                                modifier = Modifier.align(Alignment.Center).size(28.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x33090A0F))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (selected) OttColors.AccentPrimary else Color(0xB3090A0F)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (video.episode != null) {
                            MediaBadge(
                                text = "EP ${video.episode}",
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                                containerColor = Color(0xCC090A0F),
                                contentColor = Color.White
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = video.displayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) OttColors.AccentSecondary else OttColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    if (!video.overview.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = video.overview,
                            style = MaterialTheme.typography.bodySmall,
                            color = OttColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPillRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(options) { option ->
            val active = option == selected
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) OttColors.AccentPrimary else OttColors.CardSurface)
                    .border(1.dp, if (active) OttColors.AccentPrimary else OttColors.Divider, CircleShape)
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = option,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) Color.White else OttColors.TextSecondary
                )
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
    qualityLabel: String,
    sizeLabel: String?,
    onClick: () -> Unit,
    onDownload: (() -> Unit)?
) {
    val stream = source.stream
    val isPlayable = stream.isDirectHttpStream || stream.isExternalLinkStream || stream.isTorrentStream

    val icon = when {
        stream.isDirectHttpStream || stream.isTorrentStream -> Icons.Rounded.PlayArrow
        else -> Icons.AutoMirrored.Rounded.OpenInNew
    }

    val badge = when {
        stream.isDirectHttpStream -> "HTTP"
        stream.isTorrentStream -> "TORRENT"
        stream.isExternalLinkStream -> "EXTERNAL"
        else -> ""
    }
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(OttColors.CardSurface)
            .border(1.dp, OttColors.Divider, shape)
            .clickable(enabled = isPlayable, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(OttColors.AccentContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPlayable) OttColors.AccentSecondary else OttColors.TextMuted,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MediaBadge(text = qualityLabel)
                if (badge.isNotBlank()) {
                    MediaBadge(
                        text = badge,
                        containerColor = OttColors.BackgroundSecondary,
                        contentColor = OttColors.TextSecondary
                    )
                }
                if (!sizeLabel.isNullOrBlank()) {
                    Text(
                        text = sizeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = OttColors.TextSecondary
                    )
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = "${source.addonName} • ${stream.displayName}",
                style = MaterialTheme.typography.titleSmall,
                color = OttColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stream.displayDescription,
                style = MaterialTheme.typography.bodySmall,
                color = OttColors.TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onDownload != null) {
            IconButton(onClick = onDownload) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Download Video",
                    tint = OttColors.AccentSecondary
                )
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
    return stream.buildMagnetUri(title)?.let { PlaybackRequest(streamUrl = it, title = title, fileIdx = stream.fileIdx) }
}

private fun textOf(s: StreamSource) = "${s.stream.displayName} ${s.stream.displayDescription}".lowercase()

internal fun languagesOf(s: StreamSource): List<String> {
    val t = textOf(s)
    return listOf(
        "Hindi" to "hindi|\\bhin\\b",
        "English" to "english|\\beng\\b",
        "Tamil" to "tamil|\\btam\\b",
        "Telugu" to "telugu|\\btel\\b",
        "Multi" to "multi|dual"
    ).filter { Regex(it.second).containsMatchIn(t) }.map { it.first }
}

internal fun qualityOf(s: StreamSource): String {
    val t = textOf(s)
    return when {
        "2160" in t || Regex("\\b4k\\b").containsMatchIn(t) -> "4K"
        "1440" in t || Regex("\\b2k\\b").containsMatchIn(t) -> "2K"
        "1080" in t -> "1080p"
        "720" in t -> "720p"
        "480" in t -> "480p"
        else -> "Other"
    }
}
