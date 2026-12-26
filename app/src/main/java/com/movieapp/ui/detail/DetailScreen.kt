package com.movieapp.ui.detail

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movieapp.data.remote.TmdbConstants
import com.movieapp.domain.model.CastMember
import com.movieapp.domain.model.EpisodeItem
import com.movieapp.domain.model.MediaDetail
import com.movieapp.domain.model.MediaType
import com.movieapp.domain.model.VideoItem
import com.movieapp.ui.common.DetailShimmerLoading
import com.movieapp.ui.common.ErrorStateView
import com.movieapp.ui.common.MediaTypeBadge
import com.movieapp.ui.common.NetworkImage
import com.movieapp.ui.common.PosterCard
import com.movieapp.ui.common.SectionHeader
import com.movieapp.ui.player.TrailerPlayerActivity
import com.movieapp.ui.theme.CinemaRed
import com.movieapp.ui.theme.DeepDark
import com.movieapp.ui.theme.RatingGold
import com.movieapp.ui.theme.SurfaceCharcoal
import com.movieapp.ui.theme.SurfaceElevated
import com.movieapp.ui.theme.TextGray
import com.movieapp.ui.theme.TextWhite

@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onBackClick: () -> Unit,
    onMediaClick: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isInWatchlist by viewModel.isInWatchlist.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepDark)
    ) {
        when {
            state.isLoading -> {
                DetailShimmerLoading()
            }

            state.errorMessage != null || state.detail == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorStateView(
                        message = state.errorMessage ?: "Unable to load details.",
                        onRetry = { viewModel.loadDetail() }
                    )
                }
            }

            else -> {
                val detail = state.detail!!
                DetailContent(
                    detail = detail,
                    isInWatchlist = isInWatchlist,
                    selectedSeasonNumber = state.selectedSeasonNumber,
                    episodes = state.episodes,
                    isLoadingEpisodes = state.isLoadingEpisodes,
                    episodesError = state.episodesError,
                    onWatchTrailer = { video ->
                        TrailerPlayerActivity.launch(
                            context = context,
                            videoKey = video.key,
                            videoTitle = "${detail.title} - ${video.name}"
                        )
                    },
                    onToggleWatchlist = { viewModel.toggleWatchlist() },
                    onShareClick = { shareMedia(context, detail) },
                    onSelectSeason = { viewModel.selectSeason(it) },
                    onMediaClick = onMediaClick
                )
            }
        }

        // Top Floating Back Button
        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .statusBarsPadding()
                .padding(12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(DeepDark.copy(alpha = 0.7f))
                .align(Alignment.TopStart)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = TextWhite
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailContent(
    detail: MediaDetail,
    isInWatchlist: Boolean,
    selectedSeasonNumber: Int?,
    episodes: List<EpisodeItem>,
    isLoadingEpisodes: Boolean,
    episodesError: String?,
    onWatchTrailer: (VideoItem) -> Unit,
    onToggleWatchlist: () -> Unit,
    onShareClick: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onMediaClick: (Int, MediaType) -> Unit
) {
    var isOverviewExpanded by remember { mutableStateOf(false) }
    val primaryTrailer = detail.primaryTrailer

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Backdrop + Floating Poster + Title Header
        item(key = "header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                NetworkImage(
                    url = TmdbConstants.heroBackdropUrl(detail.backdropPath ?: detail.posterPath),
                    contentDescription = detail.title,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to DeepDark.copy(alpha = 0.35f),
                                    0.45f to Color.Transparent,
                                    0.78f to DeepDark.copy(alpha = 0.9f),
                                    1.0f to DeepDark
                                )
                            )
                        )
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceCharcoal),
                        modifier = Modifier
                            .width(108.dp)
                            .aspectRatio(2f / 3f)
                    ) {
                        NetworkImage(
                            url = TmdbConstants.posterUrl(detail.posterPath),
                            contentDescription = detail.title,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp)
                    ) {
                        MediaTypeBadge(mediaType = detail.mediaType)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextWhite,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (detail.tagline.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = detail.tagline,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = TextGray,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Metadata Row & Genre Tags
        item(key = "metadata") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = RatingGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (detail.voteAverage > 0.0) "${detail.formattedRating}/10" else "N/A",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextWhite
                        )
                    }

                    Text(text = "•", color = TextGray)
                    Text(
                        text = detail.releaseYear,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextGray
                    )

                    if (detail.formattedDurationOrSeasons.isNotBlank()) {
                        Text(text = "•", color = TextGray)
                        Text(
                            text = detail.formattedDurationOrSeasons,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (detail.genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        detail.genres.forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = SurfaceCharcoal,
                                border = BorderStroke(1.dp, Color(0xFF282D3C))
                            ) {
                                Text(
                                    text = genre.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextWhite,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Buttons Row: Watch Trailer, Watchlist, Share
        item(key = "actions") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { primaryTrailer?.let(onWatchTrailer) },
                    enabled = primaryTrailer != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaRed,
                        disabledContainerColor = SurfaceElevated,
                        disabledContentColor = TextGray
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (primaryTrailer != null) "Watch Trailer" else "No Trailer",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (primaryTrailer != null) TextWhite else TextGray
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleWatchlist,
                        border = BorderStroke(
                            1.dp,
                            if (isInWatchlist) CinemaRed else Color(0xFF32384B)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isInWatchlist) CinemaRed.copy(alpha = 0.15f) else SurfaceCharcoal,
                            contentColor = TextWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                    ) {
                        Icon(
                            imageVector = if (isInWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = if (isInWatchlist) CinemaRed else TextWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isInWatchlist) "In Watchlist" else "Add to Watchlist",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onShareClick,
                        border = BorderStroke(1.dp, Color(0xFF32384B)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SurfaceCharcoal,
                            contentColor = TextWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = TextWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Share",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextWhite
                        )
                    }
                }
            }
        }

        // Storyline / Overview
        if (detail.overview.isNotBlank()) {
            item(key = "storyline") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Storyline",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextWhite
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = detail.overview,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextGray,
                        maxLines = if (isOverviewExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (detail.overview.length > 180) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isOverviewExpanded) "Show less" else "Read more",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinemaRed,
                            modifier = Modifier
                                .clickable { isOverviewExpanded = !isOverviewExpanded }
                                .padding(vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Seasons & Episodes (Web Series ONLY)
        if (detail.mediaType == MediaType.WEB_SERIES && detail.seasons.isNotEmpty()) {
            item(key = "seasons_header") {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    SectionHeader(title = "Seasons & Episodes")
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(detail.seasons, key = { it.id }) { season ->
                            val selected = selectedSeasonNumber == season.seasonNumber
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectSeason(season.seasonNumber) },
                                label = {
                                    Text(
                                        text = "Season ${season.seasonNumber}",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = SurfaceCharcoal,
                                    labelColor = TextGray,
                                    selectedContainerColor = CinemaRed,
                                    selectedLabelColor = TextWhite
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) CinemaRed else Color(0xFF282D3C)
                                ),
                                shape = RoundedCornerShape(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            when {
                isLoadingEpisodes -> {
                    item(key = "episodes_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = CinemaRed,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                episodesError != null -> {
                    item(key = "episodes_error") {
                        Text(
                            text = episodesError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextGray,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                else -> {
                    items(episodes, key = { "ep_${it.id}_${it.episodeNumber}" }) { ep ->
                        EpisodeCard(
                            episode = ep,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Trailers & Clips Section
        if (detail.videos.isNotEmpty()) {
            item(key = "videos") {
                Column(modifier = Modifier.padding(top = 20.dp)) {
                    SectionHeader(title = "Trailers & Clips")
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(detail.videos, key = { it.id }) { video ->
                            VideoThumbnailCard(
                                video = video,
                                onClick = { onWatchTrailer(video) }
                            )
                        }
                    }
                }
            }
        }

        // Cast & Crew Section
        if (detail.cast.isNotEmpty()) {
            item(key = "cast") {
                Column(modifier = Modifier.padding(top = 22.dp)) {
                    SectionHeader(title = "Cast & Crew")
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(detail.cast, key = { "${it.id}_${it.character}" }) { member ->
                            CastCard(member = member)
                        }
                    }
                }
            }
        }

        // More Like This Section
        if (detail.similar.isNotEmpty()) {
            item(key = "similar") {
                Column(modifier = Modifier.padding(top = 22.dp)) {
                    SectionHeader(title = "More Like This")
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(detail.similar, key = { "${it.mediaType.routeValue}_${it.id}" }) { sim ->
                            PosterCard(
                                item = sim,
                                onClick = { onMediaClick(sim.id, sim.mediaType) },
                                modifier = Modifier.width(126.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: EpisodeItem,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCharcoal),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NetworkImage(
                    url = TmdbConstants.stillUrl(episode.stillPath),
                    contentDescription = episode.name,
                    modifier = Modifier
                        .width(124.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "E${episode.episodeNumber} • ${episode.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val meta = listOf(episode.airDate, episode.formattedRuntime)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextGray
                        )
                    }
                }
            }
            if (episode.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextGray,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VideoThumbnailCard(
    video: VideoItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCharcoal)
        ) {
            NetworkImage(
                url = TmdbConstants.youtubeThumbnailUrl(video.key),
                contentDescription = video.name,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DeepDark.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayCircleFilled,
                    contentDescription = "Play trailer",
                    tint = TextWhite.copy(alpha = 0.92f),
                    modifier = Modifier.size(46.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = DeepDark.copy(alpha = 0.82f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
            ) {
                Text(
                    text = video.type.ifBlank { "Video" },
                    style = MaterialTheme.typography.labelSmall,
                    color = TextWhite,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = video.name,
            style = MaterialTheme.typography.labelLarge,
            color = TextWhite,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CastCard(member: CastMember) {
    Column(
        modifier = Modifier.width(88.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NetworkImage(
            url = TmdbConstants.profileUrl(member.profilePath),
            contentDescription = member.name,
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelLarge,
            color = TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = FontWeight.Medium
        )
        if (member.character.isNotBlank()) {
            Text(
                text = member.character,
                style = MaterialTheme.typography.labelMedium,
                color = TextGray,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun shareMedia(context: Context, detail: MediaDetail) {
    val shareText = buildString {
        append(detail.title)
        if (detail.voteAverage > 0.0) {
            append(" (Rating: ${detail.formattedRating}/10)")
        }
        append("\n")
        append(detail.shareUrl)
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, detail.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "Share via"))
}
