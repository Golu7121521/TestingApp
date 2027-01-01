package com.cinestream.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.model.CastMember
import com.cinestream.app.model.DownloadRecord
import com.cinestream.app.model.DownloadStatus
import com.cinestream.app.model.MetaDetail
import com.cinestream.app.model.MetaVideo
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.StreamQuality
import com.cinestream.app.model.StreamSearchState
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.model.WatchlistItem
import com.cinestream.app.player.PlayerActivity
import com.cinestream.app.player.PlayerLaunchPayload
import com.cinestream.app.player.TrailerActivity
import com.cinestream.app.ui.components.BadgePill
import com.cinestream.app.ui.components.FormatBadge
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.PosterFallback
import com.cinestream.app.ui.components.QualityBadge
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.HeroBackdropGradient
import com.cinestream.app.ui.theme.PrimaryGradient
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    repository: CineStreamRepository,
    type: String,
    metaId: String,
    autoOpenSources: Boolean = false,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val watchlist by repository.watchlist.collectAsState()
    val history by repository.watchHistory.collectAsState()
    val downloads by repository.downloads.collectAsState()

    var meta by remember { mutableStateOf<MetaDetail?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var selectedSeason by remember { mutableIntStateOf(1) }
    var selectedTab by remember { mutableStateOf("Episodes") }
    var synopsisExpanded by remember { mutableStateOf(false) }

    // Stream Picker Sheet state
    var showStreamSheet by remember { mutableStateOf(false) }
    var sheetDownloadMode by remember { mutableStateOf(false) }
    var sheetSeason by remember { mutableStateOf<Int?>(null) }
    var sheetEpisode by remember { mutableStateOf<Int?>(null) }
    var sheetEpisodeTitle by remember { mutableStateOf<String?>(null) }
    var streamState by remember { mutableStateOf(StreamSearchState()) }

    LaunchedEffect(type, metaId) {
        isLoading = true
        val fetched = repository.fetchMetaDetail(type, metaId)
        meta = fetched
        val seasons = fetched?.videos?.map { it.season }?.distinct()?.sorted().orEmpty()
        if (seasons.isNotEmpty()) {
            selectedSeason = seasons.firstOrNull { it > 0 } ?: seasons.first()
        }
        isLoading = false
        if (autoOpenSources && fetched != null) {
            val firstEp = if (fetched.isSeries) fetched.videos.firstOrNull { it.season == selectedSeason } else null
            sheetSeason = firstEp?.season
            sheetEpisode = firstEp?.episodeNumber
            sheetEpisodeTitle = firstEp?.displayTitle
            sheetDownloadMode = false
            showStreamSheet = true
        }
    }

    // Trigger stream search when sheet opens
    LaunchedEffect(showStreamSheet, sheetSeason, sheetEpisode, meta) {
        if (showStreamSheet && meta != null) {
            repository.searchStreams(
                metaId = metaId,
                type = type,
                season = sheetSeason,
                episode = sheetEpisode,
                meta = meta
            ).collect { state ->
                streamState = state
            }
        }
    }

    if (isLoading) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(CineColors.ObsidianBg),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = CineColors.AccentBright)
        }
        return
    }

    val detail = meta ?: MetaDetail(id = metaId, type = type, name = "Unknown Title")
    val isInList = watchlist.any { it.id == detail.id }
    val allEpisodes = remember(detail.videos) {
        detail.videos.sortedWith(compareBy<MetaVideo> { it.season }.thenBy { it.episodeNumber })
    }
    val seasons = remember(allEpisodes) { allEpisodes.map { it.season }.distinct().sorted() }
    val seasonEpisodes = remember(allEpisodes, selectedSeason) {
        allEpisodes.filter { it.season == selectedSeason }
    }

    // Determine primary target episode (resume last watched or S1E1)
    val recentHistory = history.firstOrNull { it.metaId == detail.id && !it.completed }
    val targetSeason = if (detail.isSeries) {
        recentHistory?.season ?: seasonEpisodes.firstOrNull()?.season ?: 1
    } else null
    val targetEpisode = if (detail.isSeries) {
        recentHistory?.episode ?: seasonEpisodes.firstOrNull()?.episodeNumber ?: 1
    } else null
    val targetEpObj = allEpisodes.firstOrNull { it.season == targetSeason && it.episodeNumber == targetEpisode }

    val primaryDownloadId = repository.downloadVault.makeDownloadId(detail.id, targetSeason, targetEpisode)
    val primaryDownload = downloads.firstOrNull { it.downloadId == primaryDownloadId }
    val isOfflineReady = primaryDownload?.status == DownloadStatus.COMPLETED

    fun openStreamPicker(downloadOnly: Boolean, s: Int? = targetSeason, e: Int? = targetEpisode, epTitle: String? = targetEpObj?.displayTitle) {
        sheetSeason = s
        sheetEpisode = e
        sheetEpisodeTitle = epTitle
        sheetDownloadMode = downloadOnly
        showStreamSheet = true
    }

    fun playOffline(rec: DownloadRecord) {
        val hist = history.firstOrNull { it.metaId == detail.id && it.season == rec.season && it.episode == rec.episode }
        PlayerActivity.launch(
            context,
            PlayerLaunchPayload(
                metaId = detail.id,
                type = detail.type,
                title = detail.name,
                poster = detail.poster,
                backdrop = detail.background,
                season = rec.season,
                episode = rec.episode,
                episodeTitle = rec.episodeTitle,
                startPositionMs = hist?.takeIf { !it.completed }?.positionMs ?: 0L,
                isOffline = true,
                episodes = allEpisodes,
                offlineRecord = rec
            )
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        // 410dp Edge-to-Edge Hero
        item(key = "detail_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(410.dp)
            ) {
                SubcomposeAsyncImage(
                    model = detail.background ?: detail.poster,
                    contentDescription = detail.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = { PosterFallback(detail.name) }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HeroBackdropGradient)
                )

                // Top floating Back & Bookmark buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack
                    )
                    GlassIconButton(
                        icon = if (isInList) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = "Bookmark",
                        tint = if (isInList) CineColors.AccentBright else Color.White,
                        onClick = {
                            repository.toggleWatchlist(
                                WatchlistItem(
                                    id = detail.id,
                                    type = detail.type,
                                    name = detail.name,
                                    poster = detail.poster,
                                    background = detail.background,
                                    imdbRating = detail.imdbRating,
                                    year = detail.displayYear
                                )
                            )
                        }
                    )
                }

                // Centered Trailer pill
                detail.trailerYoutubeId?.let { ytId ->
                    Row(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(24.dp))
                            .background(CineColors.GlassBg)
                            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(24.dp))
                            .clickable { TrailerActivity.launch(context, ytId, detail.name) }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Trailer", style = MaterialTheme.typography.titleMedium)
                    }
                }

                // Bottom title & metadata badges
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BadgePill(
                            text = if (detail.isSeries) "SERIES" else "MOVIE",
                            bgColor = CineColors.SkyAccent.copy(alpha = 0.22f),
                            textColor = CineColors.SkyAccent
                        )
                        if (!detail.imdbRating.isNullOrBlank() && detail.imdbRating != "N/A") {
                            BadgePill("IMDb ${detail.imdbRating}", CineColors.GoldBadge.copy(alpha = 0.22f), CineColors.GoldBadge)
                        }
                        if (detail.displayYear.isNotBlank()) {
                            BadgePill(detail.displayYear, CineColors.SurfaceElevated, CineColors.TextSecondary)
                        }
                        if (!detail.runtime.isNullOrBlank()) {
                            BadgePill(detail.runtime, CineColors.SurfaceElevated, CineColors.TextSecondary)
                        }
                        if (isOfflineReady) {
                            BadgePill("OFFLINE READY", CineColors.EmeraldBadge.copy(alpha = 0.22f), CineColors.EmeraldBadge)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = detail.name,
                        style = MaterialTheme.typography.displaySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (detail.genres.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = detail.genres.joinToString(" • "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Primary CTA + Inline Download Card + Secondary Action Bar
        item(key = "detail_actions") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                val ctaLabel = when {
                    isOfflineReady -> "Play Offline"
                    recentHistory != null && detail.isSeries && recentHistory.season != null && recentHistory.episode != null ->
                        "Resume S${recentHistory.season} · E${recentHistory.episode}"
                    recentHistory != null -> "Resume Watching"
                    else -> "Watch Now"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isOfflineReady) Color(0xFF059669) else CineColors.Accent)
                            .then(if (!isOfflineReady) Modifier.background(PrimaryGradient) else Modifier)
                            .clickable {
                                if (isOfflineReady && primaryDownload != null) {
                                    playOffline(primaryDownload)
                                } else {
                                    openStreamPicker(downloadOnly = false)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(ctaLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (isOfflineReady) {
                        Box(
                            modifier = Modifier
                                .height(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CineColors.SurfaceElevated)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                                .clickable { openStreamPicker(downloadOnly = false) }
                                .padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Stream", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Inline DetailDownloadCard
                DetailDownloadCard(
                    record = primaryDownload,
                    defaultLabel = if (detail.isSeries && targetSeason != null && targetEpisode != null) {
                        "Download S%02dE%02d In-App".format(targetSeason, targetEpisode)
                    } else {
                        "Download Inside App"
                    },
                    onStartDownload = { openStreamPicker(downloadOnly = true) },
                    onPause = { primaryDownload?.let { repository.downloadVault.pause(it.downloadId) } },
                    onResume = { primaryDownload?.let { repository.downloadVault.resume(it.downloadId) } },
                    onRetry = { primaryDownload?.let { repository.downloadVault.retry(it.downloadId) } },
                    onDelete = { primaryDownload?.let { repository.downloadVault.delete(it.downloadId) } }
                )

                Spacer(Modifier.height(12.dp))

                // Secondary Action Bar (4 equal tiles)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SecondaryActionTile(
                        icon = if (isInList) Icons.Rounded.Check else Icons.Rounded.Add,
                        label = if (isInList) "In My List" else "My List",
                        tint = if (isInList) CineColors.EmeraldBadge else Color.White,
                        onClick = {
                            repository.toggleWatchlist(
                                WatchlistItem(
                                    id = detail.id,
                                    type = detail.type,
                                    name = detail.name,
                                    poster = detail.poster,
                                    background = detail.background,
                                    imdbRating = detail.imdbRating,
                                    year = detail.displayYear
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    if (detail.trailerYoutubeId != null) {
                        SecondaryActionTile(
                            icon = Icons.Rounded.Videocam,
                            label = "Trailer",
                            onClick = { TrailerActivity.launch(context, detail.trailerYoutubeId!!, detail.name) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    SecondaryActionTile(
                        icon = Icons.Rounded.Tune,
                        label = "Sources",
                        onClick = { openStreamPicker(downloadOnly = false) },
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryActionTile(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                setType("text/plain")
                                putExtra(Intent.EXTRA_TEXT, "Watch ${detail.name} (${detail.displayYear}) on CineStream!")
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Share ${detail.name}"))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Series Segmented Tabs
        if (detail.isSeries && allEpisodes.isNotEmpty()) {
            item(key = "series_tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineColors.SurfaceDark)
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                ) {
                    listOf("Episodes", "Overview & Cast").forEach { tab ->
                        val active = tab == selectedTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) CineColors.Accent else Color.Transparent)
                                .clickable { selectedTab = tab }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (active) Color.White else CineColors.TextSecondary
                            )
                        }
                    }
                }
            }
        } else {
            item { Spacer(Modifier.height(16.dp)) }
        }

        if (detail.isSeries && allEpisodes.isNotEmpty() && selectedTab == "Episodes") {
            item(key = "season_selector") {
                var expanded by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(CineColors.SurfaceElevated)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                .clickable { expanded = true }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (selectedSeason == 0) "Specials" else "Season $selectedSeason",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                            modifier = Modifier.background(CineColors.SurfaceDark)
                        ) {
                            seasons.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(if (s == 0) "Specials" else "Season $s", color = Color.White) },
                                    onClick = {
                                        selectedSeason = s
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = "${seasonEpisodes.size} episodes",
                        style = MaterialTheme.typography.labelMedium,
                        color = CineColors.TextMuted
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            items(seasonEpisodes, key = { "${it.season}_${it.episodeNumber}_${it.id}" }) { ep ->
                val epDlId = repository.downloadVault.makeDownloadId(detail.id, ep.season, ep.episodeNumber)
                val epDl = downloads.firstOrNull { it.downloadId == epDlId }
                val epHist = history.firstOrNull {
                    it.metaId == detail.id && it.season == ep.season && it.episode == ep.episodeNumber
                }
                EpisodeDetailCard(
                    episode = ep,
                    fallbackBackdrop = detail.background ?: detail.poster,
                    history = epHist,
                    download = epDl,
                    onPlay = {
                        if (epDl?.status == DownloadStatus.COMPLETED) {
                            playOffline(epDl)
                        } else {
                            openStreamPicker(false, ep.season, ep.episodeNumber, ep.displayTitle)
                        }
                    },
                    onDownload = { openStreamPicker(true, ep.season, ep.episodeNumber, ep.displayTitle) },
                    onPause = { epDl?.let { repository.downloadVault.pause(it.downloadId) } },
                    onResume = { epDl?.let { repository.downloadVault.resume(it.downloadId) } },
                    onRetry = { epDl?.let { repository.downloadVault.retry(it.downloadId) } }
                )
            }
        } else {
            // Overview & Cast
            item(key = "overview_and_cast") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    if (!detail.description.isNullOrBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CineColors.SurfaceDark)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                                .padding(14.dp)
                        ) {
                            Text("Synopsis", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = detail.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CineColors.TextSecondary,
                                maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (detail.description.length > 160) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (synopsisExpanded) "Show less" else "Read more",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CineColors.SkyAccent,
                                    modifier = Modifier.clickable { synopsisExpanded = !synopsisExpanded }
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    val castList = detail.resolvedCast()
                    if (castList.isNotEmpty()) {
                        Text("Top Cast", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(castList.take(15)) { member ->
                                CastPill(member)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    val infoRows = buildList {
                        if (detail.director.isNotEmpty()) add("Director" to detail.director.joinToString(", "))
                        if (detail.writer.isNotEmpty()) add("Writers" to detail.writer.joinToString(", "))
                        if (!detail.country.isNullOrBlank()) add("Country" to detail.country)
                        if (!detail.awards.isNullOrBlank()) add("Awards" to detail.awards)
                    }
                    if (infoRows.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(CineColors.SurfaceDark)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            infoRows.forEach { (k, v) ->
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = k,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CineColors.TextMuted,
                                        modifier = Modifier.width(84.dp)
                                    )
                                    Text(
                                        text = v,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CineColors.TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Stream & Download Bottom Sheet
    if (showStreamSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showStreamSheet = false },
            sheetState = sheetState,
            containerColor = CineColors.SurfaceDark,
            contentColor = Color.White
        ) {
            StreamAndDownloadSheet(
                state = streamState,
                downloadMode = sheetDownloadMode,
                onPlayStream = { stream ->
                    showStreamSheet = false
                    val hist = history.firstOrNull {
                        it.metaId == detail.id && it.season == sheetSeason && it.episode == sheetEpisode
                    }
                    PlayerActivity.launch(
                        context,
                        PlayerLaunchPayload(
                            metaId = detail.id,
                            type = detail.type,
                            title = detail.name,
                            poster = detail.poster,
                            backdrop = detail.background,
                            season = sheetSeason,
                            episode = sheetEpisode,
                            episodeTitle = sheetEpisodeTitle,
                            startPositionMs = hist?.takeIf { !it.completed }?.positionMs ?: 0L,
                            isOffline = false,
                            selectedStream = stream,
                            allStreams = streamState.streams,
                            episodes = allEpisodes
                        )
                    )
                },
                onExternalPlay = { stream ->
                    val targetUri = stream.url ?: stream.magnetUri ?: return@StreamAndDownloadSheet
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUri)).apply {
                        if (!stream.isTorrent) setDataAndType(Uri.parse(targetUri), "video/*")
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Open in External Player")) }
                },
                onDownloadStream = { stream ->
                    repository.downloadVault.enqueueDownload(
                        metaId = detail.id,
                        type = detail.type,
                        title = detail.name,
                        episodeTitle = sheetEpisodeTitle,
                        season = sheetSeason,
                        episode = sheetEpisode,
                        poster = detail.poster,
                        thumbnail = detail.background ?: detail.poster,
                        stream = stream
                    )
                    showStreamSheet = false
                }
            )
        }
    }
}

@Composable
private fun DetailDownloadCard(
    record: DownloadRecord?,
    defaultLabel: String,
    onStartDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    if (record == null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceElevated)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onStartDownload)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, tint = CineColors.SkyAccent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(defaultLabel, style = MaterialTheme.typography.titleMedium, color = CineColors.TextPrimary)
        }
    } else {
        val statusText = when (record.status) {
            DownloadStatus.QUEUED -> "Queued"
            DownloadStatus.DOWNLOADING -> {
                val pct = record.progressPercent.toInt()
                val dl = StremioClient.formatBytes(record.bytesDownloaded)
                val tot = if (record.totalBytes > 0L) StremioClient.formatBytes(record.totalBytes) else "—"
                val spd = if (record.speedBytesPerSec > 0L) "${String.format(Locale.US, "%.1f", record.speedBytesPerSec / (1024.0 * 1024.0))} MB/s" else ""
                listOf("Downloading", "$pct%", "$dl / $tot", spd).filter { it.isNotBlank() }.joinToString(" • ")
            }
            DownloadStatus.PAUSED -> "Paused • ${record.progressPercent.toInt()}%"
            DownloadStatus.FAILED -> "Failed • Retry"
            DownloadStatus.COMPLETED -> "Downloaded in app • ${StremioClient.formatBytes(record.bytesDownloaded.coerceAtLeast(record.totalBytes))}"
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceDark)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = when (record.status) {
                        DownloadStatus.COMPLETED -> CineColors.EmeraldBadge
                        DownloadStatus.FAILED -> CineColors.CoralAccent
                        else -> CineColors.SkyAccent
                    },
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    when (record.status) {
                        DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White)
                            }
                        }
                        DownloadStatus.PAUSED -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = CineColors.SkyAccent)
                            }
                        }
                        DownloadStatus.FAILED -> {
                            IconButton(onClick = onRetry, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = CineColors.GoldBadge)
                            }
                        }
                        DownloadStatus.COMPLETED -> Unit
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = CineColors.CoralAccent)
                    }
                }
            }
            if (record.status == DownloadStatus.DOWNLOADING || record.status == DownloadStatus.PAUSED) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (record.progressPercent / 100f).coerceIn(0f, 1f) },
                    color = CineColors.SkyAccent,
                    trackColor = CineColors.SurfaceHighlight,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
private fun SecondaryActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = CineColors.TextSecondary, maxLines = 1)
    }
}

@Composable
private fun EpisodeDetailCard(
    episode: MetaVideo,
    fallbackBackdrop: String?,
    history: WatchHistoryItem?,
    download: DownloadRecord?,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(124.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(CineColors.SurfaceElevated)
        ) {
            SubcomposeAsyncImage(
                model = episode.thumbnail ?: fallbackBackdrop,
                contentDescription = episode.displayTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = { PosterFallback(episode.displayTitle) }
            )
            BadgePill(
                text = "E%02d".format(episode.episodeNumber),
                bgColor = Color(0xCC07090F),
                textColor = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
            )
            if (history != null && history.progressFraction > 0.02f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomStart)
                        .background(CineColors.SurfaceHighlight)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(history.progressFraction)
                            .height(3.dp)
                            .background(PrimaryGradient)
                    )
                }
            }
        }

        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.displayTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.displayOverview.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = episode.displayOverview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CineColors.TextMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (download != null) {
                Spacer(Modifier.height(4.dp))
                val dlLabel = when (download.status) {
                    DownloadStatus.COMPLETED -> "Offline Ready"
                    DownloadStatus.DOWNLOADING -> "Downloading ${download.progressPercent.toInt()}%"
                    DownloadStatus.QUEUED -> "Queued"
                    DownloadStatus.PAUSED -> "Paused ${download.progressPercent.toInt()}%"
                    DownloadStatus.FAILED -> "Failed • Tap to retry"
                }
                Text(
                    text = dlLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (download.status == DownloadStatus.COMPLETED) CineColors.EmeraldBadge else CineColors.SkyAccent
                )
            }
        }

        Spacer(Modifier.width(6.dp))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(38.dp)) {
            when (download?.status) {
                null -> IconButton(onClick = onDownload) {
                    Icon(Icons.Rounded.Download, contentDescription = "Download Episode", tint = CineColors.TextSecondary)
                }
                DownloadStatus.COMPLETED -> Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Downloaded",
                    tint = CineColors.EmeraldBadge,
                    modifier = Modifier.size(22.dp)
                )
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    CircularProgressIndicator(
                        progress = { (download.progressPercent / 100f).coerceIn(0.05f, 1f) },
                        color = CineColors.SkyAccent,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    IconButton(onClick = onPause) {
                        Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                DownloadStatus.PAUSED -> IconButton(onClick = onResume) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = CineColors.SkyAccent)
                }
                DownloadStatus.FAILED -> IconButton(onClick = onRetry) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry", tint = CineColors.GoldBadge)
                }
            }
        }
    }
}

@Composable
private fun CastPill(member: CastMember) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(CineColors.SurfaceDark)
            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(28.dp))
            .padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val initials = member.name.split(" ").mapNotNull { it.firstOrNull()?.uppercase() }.take(2).joinToString("")
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(CineColors.SurfaceHighlight),
            contentAlignment = Alignment.Center
        ) {
            if (!member.photo.isNullOrBlank()) {
                SubcomposeAsyncImage(
                    model = member.photo,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = { Text(initials, style = MaterialTheme.typography.labelMedium) }
                )
            } else {
                Text(initials, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(member.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            if (!member.character.isNullOrBlank()) {
                Text(member.character, style = MaterialTheme.typography.labelMedium, color = CineColors.TextMuted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun StreamAndDownloadSheet(
    state: StreamSearchState,
    downloadMode: Boolean,
    onPlayStream: (ResolvedStream) -> Unit,
    onExternalPlay: (ResolvedStream) -> Unit,
    onDownloadStream: (ResolvedStream) -> Unit
) {
    var qualityFilter by remember { mutableStateOf("All") }

    val visibleStreams = remember(state.streams, qualityFilter, downloadMode) {
        state.streams
            .filter { !downloadMode || it.isOfflineDownloadable }
            .filter { stream ->
                when (qualityFilter) {
                    "4K" -> stream.quality == StreamQuality.UHD_4K
                    "1080p" -> stream.quality == StreamQuality.FHD_1080P
                    "720p" -> stream.quality == StreamQuality.HD_720P
                    "480p" -> stream.quality == StreamQuality.SD_480P
                    else -> true
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = if (downloadMode) "Select Stream for In-App Download" else "Select Stream Source",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (state.isSearching) {
                "Searching ${state.completedSources} of ${state.totalSources} sources..."
            } else {
                "${visibleStreams.size} streams ready"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = CineColors.TextSecondary
        )

        if (state.isSearching) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                color = CineColors.AccentBright,
                trackColor = CineColors.SurfaceHighlight,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }

        if (downloadMode) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "P2P torrent-only streams are hidden in offline download mode. Only direct HTTP/HLS streams can be saved inside the app vault.",
                style = MaterialTheme.typography.labelMedium,
                color = CineColors.SkyAccent
            )
        }

        Spacer(Modifier.height(12.dp))

        // Quality filter pills
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf("All", "4K", "1080p", "720p", "480p")) { q ->
                val active = q == qualityFilter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) CineColors.Accent else CineColors.SurfaceElevated)
                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(18.dp))
                        .clickable { qualityFilter = q }
                        .padding(horizontal = 13.dp, vertical = 6.dp)
                ) {
                    Text(q, style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else CineColors.TextSecondary)
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (visibleStreams.isEmpty() && !state.isSearching) {
            Text(
                text = "No matching streams found. Try switching the quality filter or refreshing addons in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = CineColors.TextMuted,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.height(380.dp)
            ) {
                items(visibleStreams, key = { it.id }) { stream ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CineColors.SurfaceElevated)
                            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
                            .clickable {
                                if (downloadMode) onDownloadStream(stream) else onPlayStream(stream)
                            }
                            .padding(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${stream.providerName} • ${stream.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (stream.description.isNotBlank()) {
                                    Text(
                                        text = stream.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CineColors.TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row {
                                IconButton(onClick = { onExternalPlay(stream) }, modifier = Modifier.size(34.dp)) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = "External Player",
                                        tint = CineColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                if (stream.isOfflineDownloadable) {
                                    IconButton(onClick = { onDownloadStream(stream) }, modifier = Modifier.size(34.dp)) {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = "Download In-App",
                                            tint = CineColors.SkyAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QualityBadge(stream.quality)
                            FormatBadge(stream.format)
                            stream.sizeLabel?.let { BadgePill(it, CineColors.SurfaceHighlight, CineColors.TextPrimary) }
                            stream.languageTag?.let { BadgePill(it, CineColors.Accent.copy(alpha = 0.2f), CineColors.AccentBright) }
                            if (stream.subtitles.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(CineColors.SurfaceHighlight)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = Color.White, modifier = Modifier.size(11.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("${stream.subtitles.size} CC", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
