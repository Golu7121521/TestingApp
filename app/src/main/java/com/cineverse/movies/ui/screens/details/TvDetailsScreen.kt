package com.cineverse.movies.ui.screens.details

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cineverse.movies.data.model.EpisodeDto
import com.cineverse.movies.data.remote.TmdbConfig
import com.cineverse.movies.data.repository.ResultState
import com.cineverse.movies.ui.components.DetailsLoadingShimmer
import com.cineverse.movies.ui.components.ErrorStateView
import com.cineverse.movies.ui.components.MediaCarouselSection
import com.cineverse.movies.ui.components.shimmerBrush
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineBorder
import com.cineverse.movies.ui.theme.CineCard
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineGold
import com.cineverse.movies.ui.theme.CineSurface
import com.cineverse.movies.ui.theme.CineTextMuted
import com.cineverse.movies.ui.theme.CineTextPrimary
import com.cineverse.movies.ui.theme.CineTextSecondary

@Composable
fun TvDetailsScreen(
    viewModel: TvDetailsViewModel,
    onBackClick: () -> Unit,
    onTvClick: (Int) -> Unit,
    onWatchTrailerClick: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
    val selectedSeason by viewModel.selectedSeasonNumber.collectAsStateWithLifecycle()
    val seasonState by viewModel.seasonState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBlack)
    ) {
        when (val current = state) {
            is ResultState.Loading -> {
                DetailsLoadingShimmer(modifier = Modifier.fillMaxSize())
            }

            is ResultState.Error -> {
                ErrorStateView(
                    message = current.message,
                    onRetry = { viewModel.loadDetails() }
                )
            }

            is ResultState.Success -> {
                val full = current.data
                val show = full.details
                val validSeasons = show.seasons.filter { it.episodeCount > 0 }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    // Header Backdrop + Poster
                    item(key = "tv_header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                        ) {
                            val backdrop = TmdbConfig.backdropUrl(show.backdropPath ?: show.posterPath)
                            if (backdrop != null) {
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(backdrop)
                                        .crossfade(350)
                                        .build(),
                                    contentDescription = show.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                    loading = { Box(Modifier.fillMaxSize().background(shimmerBrush())) },
                                    error = { Box(Modifier.fillMaxSize().background(CineCard)) }
                                )
                            } else {
                                Box(Modifier.fillMaxSize().background(CineCard))
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to CineBlack.copy(alpha = 0.50f),
                                            0.45f to Color.Transparent,
                                            0.82f to CineBlack.copy(alpha = 0.88f),
                                            1.0f to CineBlack
                                        )
                                    )
                            )

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                val posterUrl = TmdbConfig.posterUrl(show.posterPath)
                                Box(
                                    modifier = Modifier
                                        .width(106.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CineCard)
                                        .border(1.dp, CineBorder, RoundedCornerShape(12.dp))
                                ) {
                                    if (posterUrl != null) {
                                        SubcomposeAsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(posterUrl)
                                                .crossfade(300)
                                                .build(),
                                            contentDescription = show.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = show.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = CineTextPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!show.tagline.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = show.tagline,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontStyle = FontStyle.Italic
                                            ),
                                            color = CineTextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = CineGold,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "${TmdbConfig.formatRating(show.voteAverage)}/10",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = CineTextPrimary
                                            )
                                        }
                                        Text(
                                            text = show.firstAirDate?.take(4).orEmpty().ifBlank { "TBA" },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CineTextSecondary
                                        )
                                        Text(
                                            text = "${show.numberOfSeasons} Season${if (show.numberOfSeasons == 1) "" else "s"}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CineTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Actions
                    item(key = "tv_actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onWatchTrailerClick(show.name) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CineCrimson),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Watch Trailer", style = MaterialTheme.typography.labelLarge)
                            }

                            OutlinedButton(
                                onClick = { viewModel.toggleFavorite() },
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    SolidColor(if (isFavorite) CineCrimson else CineBorder)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (isFavorite) CineCrimson.copy(alpha = 0.16f) else CineCard,
                                    contentColor = if (isFavorite) CineCrimson else CineTextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites",
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    val shareText = buildString {
                                        appendLine("Check out \"${show.name}\" on CineVerse!")
                                        appendLine("TMDB Rating: ${TmdbConfig.formatRating(show.voteAverage)}/10")
                                        append("https://www.themoviedb.org/tv/${show.id}")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, show.name)
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share TV Series"))
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, SolidColor(CineBorder)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = CineCard,
                                    contentColor = CineTextPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = "Share TV series",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Genres
                    if (show.genres.isNotEmpty()) {
                        item(key = "tv_genres") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(show.genres, key = { it.id }) { genre ->
                                    Text(
                                        text = genre.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CineTextPrimary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(20.dp))
                                            .background(CineCard)
                                            .border(0.75.dp, CineBorder, RoundedCornerShape(20.dp))
                                            .padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    // Overview
                    item(key = "tv_overview") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = "Overview",
                                style = MaterialTheme.typography.titleLarge,
                                color = CineTextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = show.overview?.takeIf { it.isNotBlank() }
                                    ?: "No overview is currently available for this TV series.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = CineTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // Series Metadata
                    item(key = "tv_metadata") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CineSurface)
                                .border(0.75.dp, CineBorder, RoundedCornerShape(14.dp))
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetadataRow("First Air Date", show.firstAirDate?.ifBlank { "TBA" } ?: "TBA")
                            MetadataRow("Seasons", show.numberOfSeasons.toString())
                            MetadataRow("Episodes", show.numberOfEpisodes.toString())
                            if (show.createdBy.isNotEmpty()) {
                                MetadataRow("Creators", show.createdBy.joinToString(", ") { it.name })
                            }
                            if (!show.status.isNullOrBlank()) {
                                MetadataRow("Status", show.status)
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // Seasons & Episodes Section
                    if (validSeasons.isNotEmpty()) {
                        item(key = "seasons_header") {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Seasons & Episodes",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = CineTextPrimary,
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(validSeasons, key = { it.id }) { season ->
                                        val isSelected = selectedSeason == season.seasonNumber
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { viewModel.selectSeason(season.seasonNumber) },
                                            label = {
                                                Text(
                                                    season.name.ifBlank { "Season ${season.seasonNumber}" }
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = CineCard,
                                                labelColor = CineTextSecondary,
                                                selectedContainerColor = CineCrimson,
                                                selectedLabelColor = CineTextPrimary
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = isSelected,
                                                borderColor = CineBorder,
                                                selectedBorderColor = CineCrimson
                                            )
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }

                        when (val sState = seasonState) {
                            is ResultState.Loading -> {
                                item(key = "season_loading") {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(
                                            color = CineCrimson,
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            is ResultState.Error -> {
                                item(key = "season_error") {
                                    Text(
                                        text = sState.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CineTextSecondary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    )
                                }
                            }

                            is ResultState.Success -> {
                                val episodes = sState.data.episodes
                                items(episodes, key = { "ep_${it.id}" }) { episode ->
                                    EpisodeCard(
                                        episode = episode,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                                    )
                                }
                                item(key = "seasons_spacer") {
                                    Spacer(modifier = Modifier.height(20.dp))
                                }
                            }
                        }
                    }

                    // Cast
                    if (full.credits.cast.isNotEmpty()) {
                        item(key = "tv_cast") {
                            CastSection(cast = full.credits.cast.take(18))
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    // Similar TV Shows
                    if (full.similar.isNotEmpty()) {
                        item(key = "similar_tv") {
                            MediaCarouselSection(
                                title = "Similar TV Shows",
                                items = full.similar.map { it.toMediaCardItem() },
                                onItemClick = { onTvClick(it.id) }
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    // Recommended TV Shows
                    if (full.recommended.isNotEmpty()) {
                        item(key = "recommended_tv") {
                            MediaCarouselSection(
                                title = "Recommended TV Shows",
                                items = full.recommended.map { it.toMediaCardItem() },
                                onItemClick = { onTvClick(it.id) }
                            )
                        }
                    }
                }
            }
        }

        IconButton(
            onClick = onBackClick,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(14.dp)
                .size(42.dp)
                .clip(CircleShape)
                .background(Color(0xAA070709))
                .border(0.75.dp, CineBorder, CircleShape)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = CineTextPrimary
            )
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: EpisodeDto,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CineSurface)
            .border(0.75.dp, CineBorder, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(118.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(8.dp))
                .background(CineCard),
            contentAlignment = Alignment.Center
        ) {
            val stillUrl = TmdbConfig.stillUrl(episode.stillPath)
            if (stillUrl != null) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(stillUrl)
                        .crossfade(250)
                        .build(),
                    contentDescription = episode.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = CineTextMuted
                        )
                    }
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = CineTextMuted
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "E${episode.episodeNumber} · ${episode.name.ifBlank { "Episode ${episode.episodeNumber}" }}",
                style = MaterialTheme.typography.titleSmall,
                color = CineTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!episode.airDate.isNullOrBlank()) {
                    Text(
                        text = episode.airDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = CineTextMuted
                    )
                }
                if (episode.runtime != null && episode.runtime > 0) {
                    Text(
                        text = "${episode.runtime}m",
                        style = MaterialTheme.typography.labelSmall,
                        color = CineTextMuted
                    )
                }
                if (episode.voteAverage > 0.0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = CineGold,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = TmdbConfig.formatRating(episode.voteAverage),
                            style = MaterialTheme.typography.labelSmall,
                            color = CineTextSecondary
                        )
                    }
                }
            }
            if (!episode.overview.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CineTextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
