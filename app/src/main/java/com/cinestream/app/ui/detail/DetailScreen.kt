package com.cinestream.app.ui.detail

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.download.DownloadEntry
import com.cinestream.app.data.download.DownloadMeta
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.VideoEpisode
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.MetadataBadge
import com.cinestream.app.ui.components.Pills
import com.cinestream.app.ui.theme.CineColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBack: () -> Unit,
    onLaunchPlayer: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var tab by remember { mutableIntStateOf(0) }
    var seasonMenu by remember { mutableStateOf(false) }
    var expandSynopsis by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<DownloadEntry?>(null) }

    val detail = state.detail
    val downloadsByKey = remember(downloads) { downloads.associateBy { it.request.id } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
    ) {
        when {
            detail == null && state.isLoading -> {
                CircularProgressIndicator(
                    color = CineColors.AccentBright,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            detail == null -> {
                EmptyState(
                    icon = Icons.Rounded.Movie,
                    title = "Title Unavailable",
                    hint = state.error ?: "Could not load details for this title.",
                    actionLabel = "Retry",
                    onAction = viewModel::loadMeta
                )
            }

            else -> {
                val isSeries = state.availableSeasons.isNotEmpty()
                val hist = state.latestSeriesHistory
                val (targetSeason, targetEp, _) = remember(detail, state.selectedSeason, hist) {
                    viewModel.resolvePrimaryTarget()
                }
                val primaryKey = if (targetSeason != null && targetEp != null) {
                    "${detail.id}:$targetSeason:$targetEp"
                } else {
                    detail.id
                }
                val primaryDownload = downloadsByKey[primaryKey]
                val isOfflineReady = primaryDownload?.isCompleted == true

                val playLabel = when {
                    isOfflineReady && targetSeason != null -> "Play Offline • S$targetSeason E$targetEp"
                    isOfflineReady -> "Play Offline"
                    hist?.season != null -> "Resume S${hist.season} · E${hist.episode}"
                    hist != null && !hist.isCompleted -> "Resume Watching"
                    else -> "Watch Now"
                }

                val trailerId = detail.trailerStreams.firstOrNull()?.ytId
                    ?: detail.trailers.firstOrNull()?.source?.takeIf { it.isNotBlank() }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 40.dp)
                ) {
                    // 1. Edge-to-Edge Cinema Hero Header
                    item(key = "detail_hero") {
                        DetailHeroSection(
                            detail = detail,
                            isOfflineReady = isOfflineReady,
                            trailerId = trailerId,
                            onWatchTrailer = {
                                trailerId?.let { TrailerActivity.open(context, it) }
                            }
                        )
                    }

                    // 2. Action Buttons + In-App Download Status Card
                    item(key = "detail_actions") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Primary Play CTA
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(CineColors.PrimaryGradient)
                                        .clickable {
                                            if (primaryDownload != null && primaryDownload.isCompleted) {
                                                viewModel.prepareOfflinePlayerPayload(primaryDownload)?.let(onLaunchPlayer)
                                            } else {
                                                viewModel.findStreamsForMovieOrResume(forDownload = false)
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (isOfflineReady) Icons.Rounded.OfflinePin else Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = playLabel,
                                            color = Color.White,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (isOfflineReady) {
                                    Row(
                                        modifier = Modifier
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(CineColors.SurfaceElevated)
                                            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                                            .clickable { viewModel.findStreamsForMovieOrResume(forDownload = false) }
                                            .padding(horizontal = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.CloudQueue, "Stream Online", tint = CineColors.SkyAccent, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Stream", color = CineColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }

                            // Inline In-App Download Status / Button
                            DetailDownloadCard(
                                entry = primaryDownload,
                                isSeries = isSeries,
                                targetSeason = targetSeason,
                                targetEp = targetEp,
                                onStartDownload = { viewModel.findStreamsForMovieOrResume(forDownload = true) },
                                onDelete = { primaryDownload?.let { deleteCandidate = it } }
                            )

                            // Secondary Action Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CineColors.SurfaceDark)
                                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                QuickActionTile(
                                    icon = if (state.isInLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                    label = if (state.isInLibrary) "In My List" else "My List",
                                    tint = if (state.isInLibrary) CineColors.EmeraldBadge else CineColors.TextPrimary,
                                    onClick = viewModel::toggleWatchlist,
                                    modifier = Modifier.weight(1f)
                                )
                                if (trailerId != null) {
                                    QuickActionTile(
                                        icon = Icons.Rounded.Movie,
                                        label = "Trailer",
                                        tint = CineColors.TextPrimary,
                                        onClick = { TrailerActivity.open(context, trailerId) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                QuickActionTile(
                                    icon = Icons.Rounded.Layers,
                                    label = "Sources",
                                    tint = CineColors.SkyAccent,
                                    onClick = { viewModel.findStreamsForMovieOrResume(forDownload = false) },
                                    modifier = Modifier.weight(1f)
                                )
                                QuickActionTile(
                                    icon = Icons.Rounded.Share,
                                    label = "Share",
                                    tint = CineColors.TextPrimary,
                                    onClick = {
                                        context.startActivity(
                                            Intent.createChooser(
                                                Intent(Intent.ACTION_SEND)
                                                    .setType("text/plain")
                                                    .putExtra(Intent.EXTRA_TEXT, "${detail.name} (${detail.displayYear})"),
                                                null
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 3. Series Segmented Tabs (Episodes / Overview)
                    if (isSeries) {
                        item(key = "detail_tabs") {
                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(CineColors.SurfaceDark)
                                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                                    .padding(4.dp)
                            ) {
                                listOf("Episodes", "Overview & Cast").forEachIndexed { idx, label ->
                                    val selected = tab == idx
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) CineColors.Accent else Color.Transparent,
                                        label = "detailTabBg"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(bg)
                                            .clickable { tab = idx }
                                            .padding(vertical = 9.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            color = if (selected) Color.White else CineColors.TextSecondary,
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isSeries && tab == 0) {
                        item(key = "season_picker") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(CineColors.SurfaceElevated)
                                            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                            .clickable { seasonMenu = true }
                                            .padding(horizontal = 14.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (state.selectedSeason == 0) "Specials" else "Season ${state.selectedSeason}",
                                            color = CineColors.TextPrimary,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Icon(Icons.Rounded.ExpandMore, null, tint = CineColors.TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    DropdownMenu(
                                        expanded = seasonMenu,
                                        onDismissRequest = { seasonMenu = false },
                                        containerColor = CineColors.SurfaceElevated
                                    ) {
                                        state.availableSeasons.forEach { s ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (s == 0) "Specials" else "Season $s",
                                                        color = if (s == state.selectedSeason) CineColors.AccentBright else CineColors.TextPrimary,
                                                        fontWeight = if (s == state.selectedSeason) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                },
                                                onClick = {
                                                    viewModel.selectSeason(s)
                                                    seasonMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${state.episodesInSelectedSeason.size} Episodes",
                                    color = CineColors.TextMuted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        items(state.episodesInSelectedSeason, key = { it.id }) { ep ->
                            val epKey = "${detail.id}:${ep.season}:${ep.episodeNumber}"
                            val historyItem = state.historyByKey[epKey]
                            val dlEntry = downloadsByKey[epKey]
                            EpisodeDetailCard(
                                episode = ep,
                                history = historyItem,
                                download = dlEntry,
                                onPlay = {
                                    if (dlEntry?.isCompleted == true) {
                                        viewModel.prepareOfflinePlayerPayload(dlEntry)?.let(onLaunchPlayer)
                                    } else {
                                        viewModel.findStreamsForEpisode(ep, forDownload = false)
                                    }
                                },
                                onDownloadClick = {
                                    when {
                                        dlEntry == null -> viewModel.findStreamsForEpisode(ep, forDownload = true)
                                        dlEntry.isCompleted -> deleteCandidate = dlEntry
                                        dlEntry.isFailed -> Downloads.retry(dlEntry.request)
                                        dlEntry.isPaused -> Downloads.resume(dlEntry.request.id)
                                        else -> Downloads.pause(dlEntry.request.id)
                                    }
                                }
                            )
                        }
                    } else {
                        item(key = "overview_cast") {
                            OverviewAndCastSection(
                                detail = detail,
                                expanded = expandSynopsis,
                                onToggleExpand = { expandSynopsis = !expandSynopsis }
                            )
                        }
                    }
                }
            }
        }

        // Top Floating Navigation Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back"
            )
            if (detail != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        onClick = viewModel::toggleWatchlist,
                        icon = if (state.isInLibrary) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (state.isInLibrary) CineColors.AccentBright else Color.White
                    )
                }
            }
        }
    }

    // Stream / Download Source Picker Bottom Sheet
    if (state.showStreamSheet && detail != null) {
        StreamAndDownloadSheet(
            title = state.streamTargetTitle,
            forDownload = state.streamSheetForDownload,
            streams = state.discoveredStreams,
            totalProviders = state.searchProgress.totalProviders,
            completedProviders = state.searchProgress.completedProviders,
            isFinished = state.searchProgress.isFinished,
            onDismiss = viewModel::dismissStreamSheet,
            onPlayStream = { idx ->
                viewModel.preparePlayerPayload(idx)?.let {
                    viewModel.dismissStreamSheet()
                    onLaunchPlayer(it)
                }
            },
            onDownloadStream = { stream ->
                Downloads.enqueue(
                    DownloadMeta(
                        metaId = detail.id,
                        type = detail.type,
                        name = detail.name,
                        poster = detail.poster,
                        background = detail.background,
                        year = detail.displayYear,
                        season = state.targetSeason,
                        episode = state.targetEpisode,
                        episodeTitle = state.targetEpisodeTitle,
                        quality = stream.normalizedQuality,
                        provider = stream.providerName,
                        stream = stream
                    )
                )
                viewModel.dismissStreamSheet()
            },
            onOpenExternal = { stream ->
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(stream.url), "video/*")
                    )
                }
            }
        )
    }

    deleteCandidate?.let { entry ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            containerColor = CineColors.SurfaceDark,
            title = { Text("Remove Offline Download?", color = CineColors.TextPrimary) },
            text = {
                Text(
                    "Delete \"${entry.meta.name}\" from CineStream's offline vault?",
                    color = CineColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        Downloads.delete(entry.request.id)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CineColors.Accent)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Keep", color = CineColors.TextSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailHeroSection(
    detail: MetaDetail,
    isOfflineReady: Boolean,
    trailerId: String?,
    onWatchTrailer: () -> Unit
) {
    Column {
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
                    .background(CineColors.HeroBackdropGradient)
            )

            if (trailerId != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onWatchTrailer)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Trailer", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MetadataBadge(
                        text = if (detail.type == "movie") "MOVIE" else "SERIES",
                        color = Color.White,
                        containerColor = CineColors.Accent.copy(alpha = 0.9f)
                    )
                    detail.imdbRating?.takeIf { it.isNotBlank() && it != "0" }?.let { rating ->
                        MetadataBadge(
                            text = "IMDb $rating",
                            color = CineColors.GoldBadge,
                            containerColor = CineColors.GlassBg,
                            icon = Icons.Rounded.Star,
                            iconTint = CineColors.GoldBadge
                        )
                    }
                    if (detail.displayYear.isNotBlank()) {
                        MetadataBadge(
                            text = detail.displayYear,
                            color = CineColors.TextPrimary,
                            containerColor = CineColors.GlassBg
                        )
                    }
                    detail.runtime?.takeIf { it.isNotBlank() }?.let { rt ->
                        MetadataBadge(
                            text = rt,
                            color = CineColors.TextSecondary,
                            containerColor = CineColors.GlassBg
                        )
                    }
                    if (isOfflineReady) {
                        MetadataBadge(
                            text = "OFFLINE READY",
                            color = CineColors.EmeraldBadge,
                            containerColor = CineColors.EmeraldBadge.copy(alpha = 0.16f),
                            icon = Icons.Rounded.DownloadDone,
                            iconTint = CineColors.EmeraldBadge
                        )
                    }
                }

                Text(
                    text = detail.name,
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White
                )

                if (detail.displayGenres.isNotEmpty()) {
                    Text(
                        text = detail.displayGenres.take(4).joinToString("  •  "),
                        color = CineColors.SkyAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailDownloadCard(
    entry: DownloadEntry?,
    isSeries: Boolean,
    targetSeason: Int?,
    targetEp: Int?,
    onStartDownload: () -> Unit,
    onDelete: () -> Unit
) {
    if (entry == null) {
        val label = if (isSeries && targetSeason != null && targetEp != null) {
            "Download S${targetSeason.toString().padStart(2, '0')}E${targetEp.toString().padStart(2, '0')} In-App"
        } else {
            "Download Inside App"
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceElevated)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onStartDownload)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.DownloadForOffline, null, tint = CineColors.SkyAccent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, color = CineColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        return
    }

    val mb = "%.0f MB".format(entry.bytes / 1_048_576.0)
    val totalMb = if (entry.contentLength > 0L) " / %.0f MB".format(entry.contentLength / 1_048_576.0) else ""
    val speed = if (entry.isDownloading && entry.speedBytesPerSec > 0L) {
        " • %.1f MB/s".format(entry.speedBytesPerSec / 1_048_576.0)
    } else ""
    val pct = if (entry.percent >= 0f) "${entry.percent.toInt()}% • " else ""

    val statusColor = when {
        entry.isCompleted -> CineColors.EmeraldBadge
        entry.isFailed -> CineColors.CoralAccent
        entry.isPaused -> CineColors.GoldBadge
        else -> CineColors.SkyAccent
    }
    val statusLine = when {
        entry.isCompleted -> "Downloaded in app • $mb • ${entry.meta.quality}"
        entry.isFailed -> "Download failed • Tap retry"
        entry.isPaused -> "Paused • $pct$mb saved"
        entry.isDownloading -> "Downloading • $pct$mb$totalMb$speed"
        else -> "Queued for download..."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (entry.isCompleted) Icons.Rounded.DownloadDone else Icons.Rounded.Downloading,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusLine,
                    color = statusColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            when {
                entry.isCompleted -> Unit
                entry.isFailed -> {
                    IconButton(onClick = { Downloads.retry(entry.request) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, "Retry", tint = CineColors.SkyAccent)
                    }
                }
                entry.isPaused -> {
                    IconButton(onClick = { Downloads.resume(entry.request.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.PlayArrow, "Resume", tint = CineColors.SkyAccent)
                    }
                }
                else -> {
                    IconButton(onClick = { Downloads.pause(entry.request.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Pause, "Pause", tint = CineColors.GoldBadge)
                    }
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = CineColors.TextMuted, modifier = Modifier.size(19.dp))
            }
        }
        if (!entry.isCompleted) {
            Spacer(Modifier.height(6.dp))
            if (entry.percent >= 0f || entry.contentLength > 0L || entry.isPaused || entry.isFailed) {
                LinearProgressIndicator(
                    progress = { entry.progressFraction },
                    color = statusColor,
                    trackColor = CineColors.SurfaceHighlight,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                )
            } else {
                LinearProgressIndicator(
                    color = statusColor,
                    trackColor = CineColors.SurfaceHighlight,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, color = CineColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

@Composable
private fun EpisodeDetailCard(
    episode: VideoEpisode,
    history: WatchHistoryItem?,
    download: DownloadEntry?,
    onPlay: () -> Unit,
    onDownloadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(134.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(CineColors.SurfaceElevated)
            ) {
                AsyncImage(
                    model = episode.thumbnail,
                    contentDescription = episode.displayTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                ) {
                    Text(
                        text = "E${episode.episodeNumber.toString().padStart(2, '0')}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.PlayCircleFilled,
                    contentDescription = "Play",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.Center).size(30.dp)
                )
                if (history != null) {
                    LinearProgressIndicator(
                        progress = { if (history.isCompleted) 1f else history.progressFraction },
                        color = if (history.isCompleted) CineColors.EmeraldBadge else CineColors.AccentBright,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = "${episode.episodeNumber}. ${episode.displayTitle}",
                    color = CineColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (download != null) {
                    Spacer(Modifier.height(4.dp))
                    val dlText = when {
                        download.isCompleted -> "Offline Ready"
                        download.isFailed -> "Failed • Retry"
                        download.isPaused -> "Paused ${if (download.percent >= 0) "${download.percent.toInt()}%" else ""}"
                        else -> "Downloading ${if (download.percent >= 0) "${download.percent.toInt()}%" else ""}"
                    }
                    val dlColor = when {
                        download.isCompleted -> CineColors.EmeraldBadge
                        download.isFailed -> CineColors.CoralAccent
                        download.isPaused -> CineColors.GoldBadge
                        else -> CineColors.SkyAccent
                    }
                    Text(dlText, color = dlColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CineColors.SurfaceElevated)
                    .clickable(onClick = onDownloadClick),
                contentAlignment = Alignment.Center
            ) {
                when {
                    download == null -> Icon(Icons.Rounded.Download, "Download", tint = CineColors.TextPrimary, modifier = Modifier.size(20.dp))
                    download.isCompleted -> Icon(Icons.Rounded.DownloadDone, "Offline", tint = CineColors.EmeraldBadge, modifier = Modifier.size(20.dp))
                    download.isFailed -> Icon(Icons.Rounded.Refresh, "Retry", tint = CineColors.CoralAccent, modifier = Modifier.size(20.dp))
                    download.isPaused -> Icon(Icons.Rounded.PlayArrow, "Resume", tint = CineColors.GoldBadge, modifier = Modifier.size(20.dp))
                    else -> {
                        if (download.percent >= 0f) {
                            CircularProgressIndicator(
                                progress = { download.progressFraction },
                                color = CineColors.SkyAccent,
                                trackColor = CineColors.SurfaceHighlight,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        } else {
                            CircularProgressIndicator(
                                color = CineColors.SkyAccent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Icon(Icons.Rounded.Pause, "Pause", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        if (episode.displayOverview.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = episode.displayOverview,
                color = CineColors.TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OverviewAndCastSection(
    detail: MetaDetail,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        detail.description?.takeIf { it.isNotBlank() }?.let { desc ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CineColors.SurfaceDark)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp)
            ) {
                Text("Synopsis", color = CineColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = desc,
                    color = CineColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                    maxLines = if (expanded) 30 else 4,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (expanded) "Show less" else "Read more",
                    color = CineColors.SkyAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        val castList = detail.displayCast
        if (castList.isNotEmpty()) {
            Column {
                Text("Top Cast", color = CineColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(castList.take(15)) { member ->
                        val initials = member.name.split(" ")
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString("") { it.first().uppercaseChar().toString() }
                            .ifBlank { "?" }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(CineColors.SurfaceDark)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(50))
                                .padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(CineColors.SurfaceHighlight),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(initials, color = CineColors.SkyAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                if (!member.photo.isNullOrBlank()) {
                                    AsyncImage(
                                        model = member.photo,
                                        contentDescription = member.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(member.name, color = CineColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                if (member.character.isNotBlank()) {
                                    Text(
                                        text = member.character,
                                        color = CineColors.TextMuted,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        val credits = listOfNotNull(
            detail.director.takeIf { it.isNotEmpty() }?.let { "Director" to it.joinToString(", ") },
            detail.writer.takeIf { it.isNotEmpty() }?.let { "Writers" to it.joinToString(", ") },
            detail.country?.takeIf { it.isNotBlank() }?.let { "Country" to it },
            detail.awards?.takeIf { it.isNotBlank() }?.let { "Awards" to it }
        )
        if (credits.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(CineColors.SurfaceDark)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                credits.forEach { (label, value) ->
                    Column {
                        Text(label, color = CineColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text(value, color = CineColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StreamAndDownloadSheet(
    title: String,
    forDownload: Boolean,
    streams: List<StreamSource>,
    totalProviders: Int,
    completedProviders: Int,
    isFinished: Boolean,
    onDismiss: () -> Unit,
    onPlayStream: (Int) -> Unit,
    onDownloadStream: (StreamSource) -> Unit,
    onOpenExternal: (StreamSource) -> Unit
) {
    var qualityIdx by remember { mutableIntStateOf(0) }
    val qualityOptions = listOf("All", "4K", "1080p", "720p", "480p")
    val filtered = streams.withIndex().filter { (_, s) ->
        val matchesQuality = qualityIdx == 0 || qualityOptions[qualityIdx] in s.normalizedQuality
        val allowedMode = !forDownload || !s.isTorrent
        matchesQuality && allowedMode
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = CineColors.SurfaceDark
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (forDownload) CineColors.SkyAccent.copy(alpha = 0.16f) else CineColors.Accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (forDownload) Icons.Rounded.DownloadForOffline else Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        tint = if (forDownload) CineColors.SkyAccent else CineColors.AccentBright,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (forDownload) "Save Offline Inside App" else "Select Stream Source",
                        color = CineColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = title,
                        color = CineColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = if (isFinished) "${filtered.size} source(s) available"
                else "Searching $completedProviders of $totalProviders sources...",
                color = CineColors.TextMuted,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            if (!isFinished) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    color = if (forDownload) CineColors.SkyAccent else CineColors.AccentBright,
                    trackColor = CineColors.SurfaceHighlight,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp).clip(CircleShape)
                )
            }

            Spacer(Modifier.height(10.dp))
            Pills(qualityOptions, qualityIdx) { qualityIdx = it }
            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty() && isFinished) {
                Text(
                    text = if (forDownload) {
                        "No direct HTTP/HLS sources available for offline download right now. Torrent P2P streams can still be watched live."
                    } else {
                        "No sources matched this filter. Check your Providers in Settings."
                    },
                    color = CineColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { "${it.index}_${it.value.url}_${it.value.infoHash}" }) { (index, stream) ->
                        val qColor = when (stream.normalizedQuality) {
                            "4K 2160p" -> CineColors.Purple4K
                            "1080p" -> CineColors.SkyAccent
                            "720p" -> CineColors.EmeraldBadge
                            else -> CineColors.GoldBadge
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(CineColors.SurfaceElevated)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (forDownload) onDownloadStream(stream) else onPlayStream(index)
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stream.name.ifBlank { stream.providerName },
                                    color = CineColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val desc = stream.description.takeIf { it.isNotBlank() && it != stream.name }
                                if (desc != null) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = desc,
                                        color = CineColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(5.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MetadataBadge(
                                        text = stream.normalizedQuality,
                                        color = qColor,
                                        containerColor = qColor.copy(alpha = 0.14f)
                                    )
                                    MetadataBadge(
                                        text = stream.displayFormat,
                                        color = if (stream.isTorrent) CineColors.GoldBadge else CineColors.TextSecondary,
                                        containerColor = if (stream.isTorrent) CineColors.GoldBadge.copy(alpha = 0.14f) else CineColors.SurfaceHighlight
                                    )
                                    stream.formattedSize?.let { sz ->
                                        Text(
                                            text = sz,
                                            color = CineColors.EmeraldBadge,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (stream.language.isNotBlank()) {
                                        Text(
                                            text = stream.language.uppercase(),
                                            color = CineColors.TextMuted,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (stream.subtitles.isNotEmpty()) {
                                        Text(
                                            text = "${stream.subtitles.size} CC",
                                            color = CineColors.GoldBadge,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            if (!forDownload) {
                                if (!stream.isTorrent) {
                                    IconButton(onClick = { onOpenExternal(stream) }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = "Open in external player",
                                            tint = CineColors.TextSecondary
                                        )
                                    }
                                    IconButton(onClick = { onDownloadStream(stream) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Download",
                                            tint = CineColors.SkyAccent
                                        )
                                    }
                                } else {
                                    IconButton(onClick = { onPlayStream(index) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Stream P2P",
                                            tint = CineColors.AccentBright
                                        )
                                    }
                                }
                            } else {
                                FilledIconButton(
                                    onClick = { onDownloadStream(stream) },
                                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = CineColors.SkyAccent),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, "Download", tint = Color.Black, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
