package com.premiumott.app.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import com.premiumott.app.R
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.domain.model.WatchProgressItem
import com.premiumott.app.presentation.components.ContinueWatchingCard
import com.premiumott.app.presentation.components.PosterCard
import com.premiumott.app.presentation.components.SectionHeader
import com.premiumott.app.presentation.components.ShimmerHomeSkeleton
import com.premiumott.app.presentation.components.StatePlaceholder
import com.premiumott.app.presentation.components.shimmerBrush
import com.premiumott.app.presentation.theme.OttBackground
import com.premiumott.app.presentation.theme.OttDivider
import com.premiumott.app.presentation.theme.OttGold
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSecondaryAccent
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onContinueClick: (WatchProgressItem) -> Unit,
    onGenreClick: (String) -> Unit,
    onOpenAddons: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.isLoading && uiState.sections.isEmpty()) {
        ShimmerHomeSkeleton()
        return
    }

    if (uiState.sections.isEmpty() && uiState.continueWatching.isEmpty() && uiState.watchlist.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            StatePlaceholder(
                icon = Icons.Rounded.Extension,
                title = stringResource(R.string.home_empty_title),
                subtitle = uiState.errorMessage ?: stringResource(R.string.home_empty_subtitle),
                actionLabel = stringResource(R.string.action_open_addons),
                onAction = onOpenAddons
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        // 1. Featured Content Hero Banner
        uiState.featured?.let { hero ->
            item(key = "hero") {
                HeroBanner(
                    item = hero,
                    onPlayClick = { onMediaClick(hero) },
                    onDetailsClick = { onMediaClick(hero) },
                    onRefreshClick = { viewModel.refresh() }
                )
            }
        }

        // 7. Continue Watching
        if (uiState.continueWatching.isNotEmpty()) {
            item(key = "continue_watching") {
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = stringResource(R.string.section_continue_watching))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.continueWatching, key = { it.id }) { progress ->
                        ContinueWatchingCard(
                            item = progress,
                            onClick = { onContinueClick(progress) }
                        )
                    }
                }
            }
        }

        // 8. Your Watchlist
        if (uiState.watchlist.isNotEmpty()) {
            item(key = "watchlist") {
                Spacer(Modifier.height(14.dp))
                SectionHeader(title = stringResource(R.string.section_watchlist))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.watchlist, key = { "wl_${it.id}" }) { item ->
                        PosterCard(item = item, onClick = { onMediaClick(item) })
                    }
                }
            }
        }

        // 2-6. Dynamic Addon Catalog Sections (Trending Movies, Popular Movies, Trending TV, Recently Added, Recommended)
        items(uiState.sections, key = { it.id }) { section ->
            Spacer(Modifier.height(16.dp))
            SectionHeader(title = section.title)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(section.items, key = { "${section.id}_${it.id}" }) { media ->
                    PosterCard(item = media, onClick = { onMediaClick(media) })
                }
            }
        }

        // 9. Popular Genres
        item(key = "popular_genres") {
            Spacer(Modifier.height(18.dp))
            SectionHeader(title = stringResource(R.string.section_popular_genres))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.genres, key = { it }) { genre ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(OttSurfaceSecondary, Color(0xFF23273A))
                                )
                            )
                            .border(1.dp, OttDivider, RoundedCornerShape(14.dp))
                            .clickable { onGenreClick(genre) }
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = genre,
                            style = MaterialTheme.typography.titleSmall,
                            color = OttTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBanner(
    item: MediaItem,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onRefreshClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp)
    ) {
        SubcomposeAsyncImage(
            model = item.backdropUrl ?: item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { Box(Modifier.fillMaxSize().background(shimmerBrush())) }
        )

        // Cinematic dark gradient overlays
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x9908090D),
                        0.45f to Color(0x2208090D),
                        0.82f to Color(0xE608090D),
                        1f to OttBackground
                    )
                )
        )

        // Top Bar overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Brush.linearGradient(listOf(OttPrimaryAccent, OttSecondaryAccent)))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    color = OttTextPrimary,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            IconButton(onClick = onRefreshClick) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.action_retry),
                    tint = OttTextPrimary
                )
            }
        }

        // Bottom Hero Info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Surface(
                color = OttPrimaryAccent.copy(alpha = 0.22f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_featured).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = OttSecondaryAccent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.displaySmall,
                color = OttTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!item.releaseYear.isNullOrBlank()) {
                    Text(item.releaseYear, style = MaterialTheme.typography.bodyMedium, color = OttTextSecondary)
                }
                if (!item.imdbRating.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = OttGold, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(item.imdbRating, style = MaterialTheme.typography.bodyMedium, color = OttTextPrimary)
                    }
                }
                if (item.genres.isNotEmpty()) {
                    Text(
                        text = item.genres.take(3).joinToString(" • "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (!item.description.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OttTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onPlayClick,
                    colors = ButtonDefaults.buttonColors(containerColor = OttPrimaryAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_play), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onDetailsClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = OttTextPrimary)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_details), color = OttTextPrimary)
                }
            }
        }
    }
}
