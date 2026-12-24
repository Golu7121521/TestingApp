package com.stremio.client.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stremio.client.data.download.VideoDownloader
import com.stremio.client.data.model.MetaDetail
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.data.model.StreamSource
import com.stremio.client.data.model.VideoItem
import com.stremio.client.ui.components.CinemaFilterPill
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.CardBackground
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.RatingGold
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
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
    onPlayStream: (streamUrl: String, title: String, fileIdx: Int?, headers: Map<String, String>) -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit = { _, _, _ -> }
) {
    val state by viewModel.detailState.collectAsState()
    val homeState by viewModel.homeState.collectAsState()
    val catalogRows by viewModel.catalogRows.collectAsState()
    val streamingServerUrl by viewModel.streamingServerUrl.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(addonBaseUrl, type, metaId) {
        viewModel.loadDetail(addonBaseUrl, type, metaId)
    }

    val meta = state.meta
    val library by viewModel.library.collectAsState()
    val isSaved = library.any { it.getOrNull(2) == metaId }
    var pendingPlay by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf(false) }
    var lang by remember { mutableStateOf("All") }
    var quality by remember { mutableStateOf("All") }

    // Derive real similar titles from already-loaded catalogs matching genre/type
    val similarItems: List<Pair<String, MetaPreview>> = remember(meta, homeState.catalogs, catalogRows) {
        if (meta == null) return@remember emptyList()
        val metaGenres = meta.genres.map { it.lowercase() }.toSet()
        val allLoaded = homeState.catalogs.flatMap { cat ->
            val items = catalogRows[viewModel.rowKey(cat)]?.items.orEmpty()
            items.map { cat.addonBaseUrl to it }
        }.filter { it.second.id != meta.id }
            .distinctBy { it.second.id }

        val ranked = if (metaGenres.isNotEmpty()) {
            allLoaded.sortedByDescending { (_, preview) ->
                val genreOverlap = preview.genres.count { it.lowercase() in metaGenres }
                val sameType = if (preview.type.equals(meta.type, ignoreCase = true)) 1 else 0
                genreOverlap * 3 + sameType
            }
        } else {
            allLoaded.filter { it.second.type.equals(meta.type, ignoreCase = true) }
        }
        ranked.take(12)
    }

    fun play(source: StreamSource) {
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { sheet = false },
            sheetState = sheetState,
            containerColor = SecondaryBackground,
            contentColor = PrimaryText,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            val links = state.streams.filter { it.stream.isDirectHttpStream || it.stream.isTorrentStream }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                SectionHeader(
                    title = "Available Streams & Downloads",
                    subtitle = if (state.isLoadingStreams) "Searching providers..." else "${links.size} links found",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(14.dp))

                val langOptions = links.flatMap { languagesOf(it) }.distinct()
                val qualityOptions = links.map { qualityOf(it) }.distinct()

                if (langOptions.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("All") + langOptions) { opt ->
                            CinemaFilterPill(
                                label = opt,
                                selected = opt == lang,
                                onClick = { lang = opt }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (qualityOptions.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(listOf("All") + qualityOptions) { opt ->
                            CinemaFilterPill(
                                label = opt,
                                selected = opt == quality,
                                onClick = { quality = opt }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                HorizontalDivider(color = BorderColor, thickness = 1.dp)

                when {
                    state.isLoadingStreams -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Loader()
                        }
                    }

                    links.isEmpty() -> {
                        Text(
                            text = "No downloadable links found for this title.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SecondaryText,
                            modifier = Modifier.padding(24.dp)
                        )
                    }

                    else -> {
                        val filteredLinks = links.filter {
                            (lang == "All" || lang in languagesOf(it)) &&
                                (quality == "All" || quality == qualityOf(it))
                        }
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 420.dp),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredLinks) { source ->
                                val r = resolveStream(source, "", meta?.name)
                                val start = {
                                    if (r != null) {
                                        if (source.stream.isTorrentStream) {
                                            VideoDownloader.downloadTorrentVideo(context, r.streamUrl, r.fileIdx)
                                        } else {
                                            VideoDownloader.downloadDirectVideo(context, r.streamUrl, r.title, r.headers)
                                        }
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
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
    ) {
        if (state.isLoadingMeta) {
            DetailLoadingSkeleton()
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 52.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {
                if (meta != null) {
                    item(key = "detail_hero") {
                        DetailBackdropHeader(meta = meta)
                    }

                    item(key = "detail_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    pendingPlay = true
                                    viewModel.ensureStreams(type)
                                },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PrimaryAccent,
                                    contentColor = PrimaryText
                                )
                            ) {
                                if (pendingPlay) {
                                    Loader(Modifier.size(22.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Watch Now",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    viewModel.toggleLibrary(
                                        listOf(addonBaseUrl, type, metaId, meta.name, meta.poster.orEmpty())
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSaved) SecondaryAccent else BorderColor
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isSaved) PrimaryAccent.copy(alpha = 0.18f) else CardBackground,
                                    contentColor = PrimaryText
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Add,
                                    contentDescription = null,
                                    tint = if (isSaved) SecondaryAccent else PrimaryText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isSaved) "Saved" else "Watchlist",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    sheet = true
                                    viewModel.ensureStreams(type)
                                },
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CardBackground)
                                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Download",
                                    tint = PrimaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    if (!meta.description.isNullOrBlank()) {
                        item(key = "detail_synopsis") {
                            Synopsis(meta.description)
                        }
                    }

                    if (meta.cast.isNotEmpty() || meta.director.isNotEmpty()) {
                        item(key = "detail_credits") {
                            CastAndCrewSection(
                                directors = meta.director,
                                cast = meta.cast
                            )
                        }
                    }

                    if (meta.videos.isNotEmpty()) {
                        item(key = "detail_episodes") {
                            Episodes(
                                videos = meta.videos,
                                selectedId = state.selectedEpisodeId,
                                onSelect = { viewModel.selectEpisode(type, it) }
                            )
                        }
                    }

                    if (similarItems.isNotEmpty()) {
                        item(key = "detail_similar") {
                            Column {
                                SectionHeader(
                                    title = "Similar Titles",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(
                                        items = similarItems,
                                        key = { "sim_${it.second.id}" }
                                    ) { (base, preview) ->
                                        PosterCard(
                                            name = preview.name,
                                            poster = preview.poster,
                                            year = preview.displayYear,
                                            rating = preview.imdbRating,
                                            modifier = Modifier.width(124.dp)
                                        ) {
                                            onMetaClick(base, preview.type.ifBlank { type }, preview.id)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top floating overlay actions (Back + Watchlist)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MainBackground.copy(alpha = 0.72f))
                    .border(1.dp, BorderColor, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = PrimaryText,
                    modifier = Modifier.size(20.dp)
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
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MainBackground.copy(alpha = 0.72f))
                        .border(
                            1.dp,
                            if (isSaved) SecondaryAccent else BorderColor,
                            CircleShape
                        )
                ) {
                    Icon(
                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                        contentDescription = "Toggle Watchlist",
                        tint = if (isSaved) SecondaryAccent else PrimaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailBackdropHeader(meta: MetaDetail) {
    val context = LocalContext.current
    val backdropUrl = meta.background?.takeIf { it.isNotBlank() } ?: meta.poster

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(SecondaryBackground)
        ) {
            if (!backdropUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(backdropUrl)
                        .crossfade(350)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to MainBackground.copy(alpha = 0.45f),
                            0.35f to Color.Transparent,
                            0.72f to MainBackground.copy(alpha = 0.85f),
                            1f to MainBackground
                        )
                    )
            )

            // Overlapping poster + title block anchored to bottom of backdrop
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Portrait Movie Poster
                Box(
                    modifier = Modifier
                        .width(104.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CardBackground)
                        .border(1.dp, BorderColor, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalMovies,
                        contentDescription = null,
                        tint = SecondaryText.copy(alpha = 0.4f),
                        modifier = Modifier.size(28.dp)
                    )
                    if (!meta.poster.isNullOrBlank()) {
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(meta.poster)
                                .crossfade(300)
                                .build(),
                            contentDescription = meta.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 4.dp)
                ) {
                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = PrimaryText,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(8.dp))

                    // Rating + Year + Runtime
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!meta.imdbRating.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(CardBackground)
                                    .border(1.dp, BorderColor, RoundedCornerShape(7.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = RatingGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = meta.imdbRating,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryText
                                )
                            }
                        }

                        val facts = listOfNotNull(
                            meta.displayYear.takeIf { it.isNotBlank() },
                            meta.runtime?.takeIf { it.isNotBlank() }
                        ).joinToString("  •  ")
                        if (facts.isNotBlank()) {
                            Text(
                                text = facts,
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (meta.genres.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            meta.genres.take(4).forEach { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SecondaryBackground)
                                        .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecondaryText,
                                        maxLines = 1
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

@Composable
private fun Synopsis(text: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(SecondaryBackground)
            .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
            .clickable { expanded = !expanded }
            .padding(16.dp)
            .animateContentSize()
    ) {
        SectionHeader("Overview")
        Spacer(Modifier.height(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = SecondaryText,
            maxLines = if (expanded) Int.MAX_VALUE else 4,
            overflow = TextOverflow.Ellipsis
        )
        if (text.length > 160) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (expanded) "Show less" else "Read more",
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryAccent
            )
        }
    }
}

@Composable
private fun CastAndCrewSection(
    directors: List<String>,
    cast: List<String>
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = "Cast & Crew",
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(12.dp))

        if (directors.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardBackground)
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Director",
                    style = MaterialTheme.typography.labelMedium,
                    color = SecondaryAccent
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = directors.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PrimaryText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (cast.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(cast.take(10)) { actor ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(CardBackground)
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(PrimaryAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = SecondaryAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = actor,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = PrimaryText,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Episodes(
    videos: List<VideoItem>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    val seasons = videos.mapNotNull { it.season }.distinct().sorted()
    val selectedSeason = videos.firstOrNull { it.id == selectedId }?.season
    var season by rememberSaveable { mutableStateOf(selectedSeason ?: seasons.firstOrNull()) }
    val visible = if (seasons.isEmpty()) videos else videos.filter { it.season == season }

    Column {
        SectionHeader(
            title = "Episodes",
            subtitle = "${visible.size} episodes",
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        if (seasons.size > 1) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(seasons) { number ->
                    CinemaFilterPill(
                        label = if (number == 0) "Specials" else "Season $number",
                        selected = number == season,
                        onClick = { season = number }
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = visible,
                key = { it.id }
            ) { video ->
                val selected = video.id == selectedId
                val shape = RoundedCornerShape(14.dp)
                Column(
                    modifier = Modifier
                        .width(196.dp)
                        .clip(shape)
                        .background(CardBackground)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) PrimaryAccent else BorderColor,
                            shape = shape
                        )
                        .clickable { onSelect(video.id) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(SecondaryBackground)
                    ) {
                        if (!video.thumbnail.isNullOrBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(video.thumbnail)
                                    .crossfade(250)
                                    .build(),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) PrimaryAccent else MainBackground.copy(alpha = 0.72f)
                                )
                                .border(1.dp, BorderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = PrimaryText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        video.episode?.let { epNum ->
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(7.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MainBackground.copy(alpha = 0.8f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "EP $epNum",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = if (selected) SecondaryAccent else PrimaryText
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = video.displayTitle,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) SecondaryAccent else PrimaryText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
    ) {
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
            shape = RoundedCornerShape(0.dp)
        )
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(Modifier.weight(1.4f).height(50.dp), RoundedCornerShape(14.dp))
                ShimmerBox(Modifier.weight(1f).height(50.dp), RoundedCornerShape(14.dp))
                ShimmerBox(Modifier.size(50.dp), RoundedCornerShape(14.dp))
            }
            ShimmerBox(Modifier.fillMaxWidth().height(120.dp), RoundedCornerShape(16.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.55f).height(20.dp), RoundedCornerShape(6.dp))
            ShimmerBox(Modifier.fillMaxWidth().height(64.dp), RoundedCornerShape(14.dp))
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
        colors = CardDefaults.cardColors(containerColor = CardBackground),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PrimaryAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isPlayable) SecondaryAccent else SecondaryText,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = qualityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(PrimaryAccent)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    if (badge.isNotBlank()) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(SecondaryBackground)
                                .border(1.dp, BorderColor, RoundedCornerShape(5.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (!sizeLabel.isNullOrBlank()) {
                        Text(
                            text = sizeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = SecondaryText
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${source.addonName} • ${stream.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = PrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stream.displayDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDownload != null) {
                IconButton(onClick = onDownload) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download Video",
                        tint = SecondaryAccent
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
