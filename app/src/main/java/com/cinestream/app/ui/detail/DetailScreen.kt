package com.cinestream.app.ui.detail

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.StreamSearchProgress
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.VideoEpisode
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.theme.CineColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onLaunchPlayer: (payloadId: Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
    ) {
        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = CineColors.CrimsonPrimary)
                }
            }

            state.error != null || state.detail == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = state.error ?: "Title not found.",
                            color = CineColors.TextPrimary,
                            fontSize = 15.sp
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = viewModel::loadMeta,
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.CrimsonPrimary)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            else -> {
                val detail = state.detail!!
                var expandDescription by remember { mutableStateOf(false) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 36.dp)
                ) {
                    item {
                        DetailHeroHeader(
                            detail = detail,
                            isInLibrary = state.isInLibrary,
                            latestHistory = state.latestSeriesHistory,
                            onBack = onBack,
                            onPlayClick = viewModel::findStreamsForMovieOrResume,
                            onToggleLibrary = viewModel::toggleWatchlist,
                            onTrailerClick = { ytId ->
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$ytId"))
                                    )
                                }
                            }
                        )
                    }

                    // Synopsis + Metadata
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            if (detail.displayGenres.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    detail.displayGenres.forEach { genre ->
                                        Surface(
                                            color = CineColors.SurfaceElevated,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = genre,
                                                color = CineColors.TextSecondary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                            }

                            if (!detail.description.isNullOrBlank()) {
                                Text(
                                    text = detail.description,
                                    color = CineColors.TextSecondary,
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                    maxLines = if (expandDescription) 20 else 4,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { expandDescription = !expandDescription }
                                )
                                Spacer(Modifier.height(12.dp))
                            }

                            if (detail.director.isNotEmpty()) {
                                Text(
                                    text = "Director: ${detail.director.joinToString(", ")}",
                                    color = CineColors.TextMuted,
                                    fontSize = 12.sp
                                )
                            }
                            if (detail.cast.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "Cast",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CineColors.TextPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(detail.cast.take(15)) { person ->
                                        Surface(
                                            color = CineColors.SurfaceDark,
                                            shape = RoundedCornerShape(20.dp),
                                            modifier = Modifier.border(
                                                1.dp,
                                                CineColors.DividerSubtle,
                                                RoundedCornerShape(20.dp)
                                            )
                                        ) {
                                            Text(
                                                text = person,
                                                color = CineColors.TextPrimary,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Season Selector & Episodes for Series
                    if (state.availableSeasons.isNotEmpty()) {
                        item {
                            Column(modifier = Modifier.padding(top = 12.dp)) {
                                Text(
                                    text = "Episodes",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CineColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(state.availableSeasons) { season ->
                                        val selected = season == state.selectedSeason
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.selectSeason(season) },
                                            label = {
                                                Text(if (season == 0) "Specials" else "Season $season")
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = CineColors.CrimsonPrimary,
                                                selectedLabelColor = Color.White,
                                                containerColor = CineColors.SurfaceDark,
                                                labelColor = CineColors.TextSecondary
                                            )
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        items(state.episodesInSelectedSeason, key = { it.id }) { ep ->
                            val histKey = "${detail.id}:${ep.season}:${ep.episodeNumber}"
                            EpisodeRowCard(
                                episode = ep,
                                history = state.historyByKey[histKey],
                                onClick = { viewModel.findStreamsForEpisode(ep) }
                            )
                        }
                    }
                }
            }
        }

        if (state.showStreamSheet) {
            StreamPickerBottomSheet(
                title = state.streamTargetTitle,
                streams = state.discoveredStreams,
                progress = state.searchProgress,
                onDismiss = viewModel::dismissStreamSheet,
                onSelectStream = { idx ->
                    val payloadId = viewModel.preparePlayerPayload(idx)
                    if (payloadId != null) {
                        viewModel.dismissStreamSheet()
                        onLaunchPlayer(payloadId)
                    }
                },
                onOpenExternal = { stream ->
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(Uri.parse(stream.url), "video/*")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }.onFailure {
                        Toast.makeText(context, "No external video player found", Toast.LENGTH_SHORT).show()
                    }
                },
                onCopyUrl = { stream ->
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Stream URL", stream.url))
                    Toast.makeText(context, "Stream URL copied", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
}

@Composable
private fun DetailHeroHeader(
    detail: MetaDetail,
    isInLibrary: Boolean,
    latestHistory: WatchHistoryItem?,
    onBack: () -> Unit,
    onPlayClick: () -> Unit,
    onToggleLibrary: () -> Unit,
    onTrailerClick: (String) -> Unit
) {
    val trailerYt = detail.trailerStreams.firstOrNull()?.ytId
        ?: detail.trailers.firstOrNull()?.source?.takeIf { it.isNotBlank() }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(410.dp)
    ) {
        AsyncImage(
            model = detail.background ?: detail.poster,
            contentDescription = detail.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to CineColors.ObsidianBg.copy(alpha = 0.6f),
                            0.35f to CineColors.ObsidianBg.copy(alpha = 0.25f),
                            0.72f to CineColors.ObsidianBg.copy(alpha = 0.85f),
                            1.0f to CineColors.ObsidianBg
                        )
                    )
                )
        )

        IconButton(
            onClick = onBack,
            modifier = Modifier
                .statusBarsPadding()
                .padding(12.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                if (!detail.poster.isNullOrBlank()) {
                    AsyncImage(
                        model = detail.poster,
                        contentDescription = detail.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .width(96.dp)
                            .height(142.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(14.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (!detail.logo.isNullOrBlank()) {
                        AsyncImage(
                            model = detail.logo,
                            contentDescription = detail.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(54.dp)
                                .fillMaxWidth(0.85f)
                        )
                        Spacer(Modifier.height(6.dp))
                    } else {
                        Text(
                            text = detail.name,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val rating = detail.imdbRating?.takeIf { it.isNotBlank() && it != "0" }
                        if (rating != null) {
                            Surface(
                                color = CineColors.GoldBadge.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = CineColors.GoldBadge,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = rating,
                                        color = CineColors.GoldBadge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (detail.displayYear.isNotBlank()) {
                            Text(detail.displayYear, color = CineColors.TextSecondary, fontSize = 12.sp)
                        }
                        if (!detail.runtime.isNullOrBlank()) {
                            Text("• ${detail.runtime}", color = CineColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            val playLabel = when {
                detail.type == "movie" && latestHistory != null && !latestHistory.isCompleted -> "Resume Movie"
                detail.type == "movie" -> "Play Movie"
                latestHistory != null && latestHistory.season != null && latestHistory.episode != null ->
                    "Resume S${latestHistory.season.toString().padStart(2, '0')}E${latestHistory.episode.toString().padStart(2, '0')}"
                else -> "Play S01E01"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onPlayClick,
                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.CrimsonPrimary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 12.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(playLabel, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleLibrary,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = if (isInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = "Library",
                        tint = if (isInLibrary) CineColors.EmeraldBadge else Color.White
                    )
                }

                if (!trailerYt.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onTrailerClick(trailerYt) },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircleOutline,
                            contentDescription = "Trailer",
                            tint = CineColors.SkyAccent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRowCard(
    episode: VideoEpisode,
    history: WatchHistoryItem?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.DividerSubtle, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .height(74.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CineColors.SurfaceElevated)
        ) {
            AsyncImage(
                model = episode.thumbnail,
                contentDescription = episode.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = Color.Black.copy(alpha = 0.62f),
                shape = CircleShape,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Play Episode",
                    tint = Color.White,
                    modifier = Modifier
                        .padding(6.dp)
                        .size(20.dp)
                )
            }
            if (history != null) {
                LinearProgressIndicator(
                    progress = { if (history.isCompleted) 1f else history.progressFraction },
                    color = if (history.isCompleted) CineColors.EmeraldBadge else CineColors.CrimsonPrimary,
                    trackColor = Color.Black.copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "E${episode.episodeNumber.toString().padStart(2, '0')} • ${episode.displayTitle}",
                    color = CineColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (history?.isCompleted == true) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Watched",
                        tint = CineColors.EmeraldBadge,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            if (episode.displayOverview.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = episode.displayOverview,
                    color = CineColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreamPickerBottomSheet(
    title: String,
    streams: List<StreamSource>,
    progress: StreamSearchProgress,
    onDismiss: () -> Unit,
    onSelectStream: (Int) -> Unit,
    onOpenExternal: (StreamSource) -> Unit,
    onCopyUrl: (StreamSource) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var qualityFilter by remember { mutableStateOf("All") }

    val filteredWithIndices = remember(streams, qualityFilter) {
        streams.mapIndexedNotNull { index, s ->
            if (qualityFilter == "All" || s.normalizedQuality.contains(qualityFilter, ignoreCase = true)) {
                index to s
            } else null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CineColors.SurfaceDark,
        contentColor = CineColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Available Streams",
                style = MaterialTheme.typography.titleLarge,
                color = CineColors.TextPrimary
            )
            Text(
                text = title,
                color = CineColors.TextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.height(10.dp))

            if (!progress.isFinished) {
                val frac = if (progress.totalProviders > 0) {
                    progress.completedProviders.toFloat() / progress.totalProviders.toFloat()
                } else 0f
                LinearProgressIndicator(
                    progress = { frac },
                    color = CineColors.CrimsonPrimary,
                    trackColor = CineColors.SurfaceHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Scanning ${progress.completedProviders}/${progress.totalProviders} providers • ${streams.size} stream(s) found",
                    color = CineColors.SkyAccent,
                    fontSize = 12.sp
                )
            } else {
                Text(
                    text = "${streams.size} stream(s) found across ${progress.totalProviders} providers",
                    color = CineColors.EmeraldBadge,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "4K", "1080p", "720p", "480p")) { q ->
                    FilterChip(
                        selected = qualityFilter == q,
                        onClick = { qualityFilter = q },
                        label = { Text(q) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CineColors.CrimsonPrimary,
                            selectedLabelColor = Color.White,
                            containerColor = CineColors.SurfaceElevated,
                            labelColor = CineColors.TextSecondary
                        )
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filteredWithIndices.isEmpty() && progress.isFinished) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No playable streams found for this filter. Try toggling providers in Settings.",
                        color = CineColors.TextSecondary,
                        fontSize = 13.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(filteredWithIndices, key = { idx, pair -> "${idx}_${pair.second.url}" }) { _, (origIdx, stream) ->
                        StreamSourceRow(
                            stream = stream,
                            onClick = { onSelectStream(origIdx) },
                            onOpenExternal = { onOpenExternal(stream) },
                            onCopyUrl = { onCopyUrl(stream) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamSourceRow(
    stream: StreamSource,
    onClick: () -> Unit,
    onOpenExternal: () -> Unit,
    onCopyUrl: () -> Unit
) {
    val qualityColor = when (stream.normalizedQuality) {
        "4K 2160p" -> CineColors.Purple4K
        "1080p" -> CineColors.SkyAccent
        "720p" -> CineColors.EmeraldBadge
        else -> CineColors.GoldBadge
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CineColors.SurfaceElevated)
            .border(1.dp, CineColors.DividerSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = qualityColor.copy(alpha = 0.16f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .width(70.dp)
                .border(1.dp, qualityColor.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
        ) {
            Text(
                text = if (stream.normalizedQuality == "4K 2160p") "4K UHD" else stream.normalizedQuality,
                color = qualityColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                maxLines = 1
            )
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stream.name.ifBlank { stream.providerName },
                color = CineColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SmallTagChip(stream.displayFormat, CineColors.TextSecondary)
                if (stream.language.isNotBlank()) {
                    SmallTagChip(stream.language.uppercase(), CineColors.GoldBadge)
                }
                if (stream.subtitles.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ClosedCaption,
                            contentDescription = null,
                            tint = CineColors.EmeraldBadge,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "${stream.subtitles.size}",
                            color = CineColors.EmeraldBadge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        IconButton(onClick = onCopyUrl, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = "Copy URL",
                tint = CineColors.TextMuted,
                modifier = Modifier.size(17.dp)
            )
        }
        IconButton(onClick = onOpenExternal, modifier = Modifier.size(34.dp)) {
            Icon(
                Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "External Player",
                tint = CineColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SmallTagChip(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(4.dp)
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}
