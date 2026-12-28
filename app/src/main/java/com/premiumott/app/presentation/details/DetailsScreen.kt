package com.premiumott.app.presentation.details

import android.content.Intent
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
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.premiumott.app.R
import com.premiumott.app.domain.model.MediaDetail
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.StreamSource
import com.premiumott.app.presentation.components.PosterCard
import com.premiumott.app.presentation.components.PosterFallback
import com.premiumott.app.presentation.components.SectionHeader
import com.premiumott.app.presentation.components.shimmerBrush
import com.premiumott.app.presentation.theme.OttBackground
import com.premiumott.app.presentation.theme.OttDivider
import com.premiumott.app.presentation.theme.OttGold
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSecondaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@Composable
fun DetailsScreen(
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onPlayStream: (MediaDetail, StreamSource, String?, String?) -> Unit,
    onSimilarClick: (MediaItem) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showMoreDetailsDialog by remember { mutableStateOf(false) }

    if (uiState.isLoading && uiState.detail == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = OttPrimaryAccent)
        }
        return
    }

    val detail = uiState.detail ?: return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 48.dp)
    ) {
        // Backdrop + Poster Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
            ) {
                SubcomposeAsyncImage(
                    model = detail.backdropUrl ?: detail.posterUrl,
                    contentDescription = detail.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { Box(Modifier.fillMaxSize().background(shimmerBrush())) }
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x8808090D),
                                0.55f to Color(0x4408090D),
                                1f to OttBackground
                            )
                        )
                )

                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                        .clip(CircleShape)
                        .background(Color(0x8808090D))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.player_back),
                        tint = Color.White
                    )
                }

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(OttSurfaceSecondary)
                    ) {
                        SubcomposeAsyncImage(
                            model = detail.posterUrl ?: detail.backdropUrl,
                            contentDescription = detail.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = { PosterFallback(detail.title) }
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = OttTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            detail.releaseYear?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = OttTextSecondary)
                            }
                            Text(
                                text = detail.type.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = OttSecondaryAccent
                            )
                            detail.runtime?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = OttTextSecondary)
                            }
                            detail.imdbRating?.let { rating ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = OttGold, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text(rating, style = MaterialTheme.typography.bodyMedium, color = OttTextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Actions Row
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                val firstStream = uiState.streams.firstOrNull()
                Button(
                    onClick = {
                        if (firstStream != null) {
                            onPlayStream(
                                detail,
                                firstStream,
                                uiState.selectedEpisode?.id,
                                uiState.selectedEpisode?.let { "S${it.season}E${it.episode} • ${it.title}" }
                            )
                        }
                    },
                    enabled = firstStream != null,
                    colors = ButtonDefaults.buttonColors(containerColor = OttPrimaryAccent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.details_play), fontWeight = FontWeight.Bold)
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ActionPill(
                        icon = if (uiState.inWatchlist) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        label = stringResource(if (uiState.inWatchlist) R.string.details_in_watchlist else R.string.details_add_watchlist),
                        active = uiState.inWatchlist,
                        onClick = viewModel::toggleWatchlist
                    )
                    ActionPill(
                        icon = if (uiState.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = stringResource(R.string.details_favorite),
                        active = uiState.isFavorite,
                        onClick = viewModel::toggleFavorite
                    )
                    ActionPill(
                        icon = Icons.Rounded.Share,
                        label = stringResource(R.string.details_share),
                        active = false,
                        onClick = {
                            val shareText = context.getString(R.string.details_share_text, detail.title)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                        }
                    )
                    ActionPill(
                        icon = Icons.Rounded.Info,
                        label = stringResource(R.string.details_more_info),
                        active = false,
                        onClick = { showMoreDetailsDialog = true }
                    )
                }
            }
        }

        // Genres & Synopsis
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                if (detail.genres.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(detail.genres) { genre ->
                            Surface(
                                color = OttSurfaceSecondary,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = genre,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OttTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                Text(
                    text = detail.description ?: stringResource(R.string.details_no_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = OttTextSecondary
                )
                if (detail.director.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "${stringResource(R.string.details_director)}: ${detail.director.joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttTextPrimary
                    )
                }
                if (detail.cast.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${stringResource(R.string.details_cast)}: ${detail.cast.take(8).joinToString(", ")}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttTextSecondary
                    )
                }
            }
        }

        // Seasons & Episodes (for TV series)
        val seasons = detail.episodes.map { it.season }.distinct().sorted()
        if (seasons.isNotEmpty()) {
            item {
                Spacer(Modifier.height(10.dp))
                SectionHeader(title = stringResource(R.string.details_episodes))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(seasons) { season ->
                        FilterChip(
                            selected = uiState.selectedSeason == season,
                            onClick = { viewModel.selectSeason(season) },
                            label = { Text(stringResource(R.string.details_season_label, season)) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = OttPrimaryAccent,
                                selectedLabelColor = OttTextPrimary,
                                containerColor = OttSurfaceSecondary,
                                labelColor = OttTextSecondary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                val seasonEpisodes = detail.episodes.filter { it.season == uiState.selectedSeason }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(seasonEpisodes, key = { it.id }) { ep ->
                        val selected = uiState.selectedEpisode?.id == ep.id
                        Surface(
                            color = if (selected) OttPrimaryAccent.copy(alpha = 0.25f) else OttSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .width(200.dp)
                                .border(
                                    1.dp,
                                    if (selected) OttPrimaryAccent else OttDivider,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { viewModel.selectEpisode(ep) }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "E${ep.episode} • ${ep.title}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = OttTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!ep.overview.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = ep.overview,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OttTextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Available Streaming Sources
        item {
            Spacer(Modifier.height(14.dp))
            SectionHeader(title = stringResource(R.string.details_streams))
            when {
                uiState.isLoadingStreams -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = OttPrimaryAccent,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.details_streams_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = OttTextSecondary
                        )
                    }
                }
                uiState.streams.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.details_streams_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttTextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
                else -> {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        uiState.streams.forEach { stream ->
                            Surface(
                                color = OttSurface,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, OttDivider, RoundedCornerShape(14.dp))
                                    .clickable {
                                        onPlayStream(
                                            detail,
                                            stream,
                                            uiState.selectedEpisode?.id,
                                            uiState.selectedEpisode?.let { "S${it.season}E${it.episode} • ${it.title}" }
                                        )
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(OttPrimaryAccent.copy(alpha = 0.2f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = null,
                                            tint = OttPrimaryAccent
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stream.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = OttTextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (stream.description.isNotBlank()) {
                                            Text(
                                                text = stream.description,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = OttTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = stream.addonName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = OttSecondaryAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Similar Content
        if (uiState.similarItems.isNotEmpty()) {
            item {
                Spacer(Modifier.height(18.dp))
                SectionHeader(title = stringResource(R.string.details_similar))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.similarItems, key = { "sim_${it.id}" }) { sim ->
                        PosterCard(item = sim, onClick = { onSimilarClick(sim) })
                    }
                }
            }
        }
    }

    if (showMoreDetailsDialog) {
        AlertDialog(
            onDismissRequest = { showMoreDetailsDialog = false },
            containerColor = OttSurface,
            title = { Text(detail.title, color = OttTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ID: ${detail.id}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    Text("Type: ${detail.type}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    detail.releaseYear?.let { Text("Year: $it", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium) }
                    detail.runtime?.let { Text("Runtime: $it", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium) }
                    detail.imdbRating?.let { Text("IMDb Rating: $it", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium) }
                    if (detail.genres.isNotEmpty()) {
                        Text("Genres: ${detail.genres.joinToString(", ")}", color = OttTextSecondary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoreDetailsDialog = false }) {
                    Text(stringResource(R.string.details_close), color = OttPrimaryAccent)
                }
            }
        )
    }
}

@Composable
private fun ActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) OttPrimaryAccent else OttTextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) OttPrimaryAccent else OttTextSecondary
        )
    }
}
