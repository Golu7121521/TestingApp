package com.cinestream.app.ui.home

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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.components.ContinueWatchingCard
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.components.SectionHeader
import com.cinestream.app.ui.theme.CineColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDetail: (type: String, id: String, addonUrl: String?) -> Unit,
    onOpenCatalogBrowse: (addonUrl: String, type: String, catalogId: String, title: String, genre: String?) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
    ) {
        when {
            state.isLoading && state.catalogRows.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = CineColors.CrimsonPrimary)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Loading official catalogs...",
                            color = CineColors.TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            state.error != null && state.catalogRows.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Catalog Unavailable",
                            style = MaterialTheme.typography.titleLarge,
                            color = CineColors.TextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = state.error.orEmpty(),
                            color = CineColors.TextSecondary,
                            fontSize = 14.sp
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = viewModel::refresh,
                            colors = ButtonDefaults.buttonColors(containerColor = CineColors.CrimsonPrimary)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Retry")
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    if (state.heroItems.isNotEmpty()) {
                        item(key = "hero_banner") {
                            HeroCarousel(
                                items = state.heroItems,
                                watchlistIds = state.watchlistIds,
                                onOpenDetail = { item -> onOpenDetail(item.type, item.id, null) },
                                onToggleWatchlist = viewModel::toggleWatchlist
                            )
                        }
                    } else {
                        item(key = "top_brand") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "CineStream",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = CineColors.TextPrimary
                                )
                                IconButton(onClick = viewModel::refresh) {
                                    Icon(
                                        Icons.Rounded.Refresh,
                                        contentDescription = "Refresh",
                                        tint = CineColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    if (state.continueWatching.isNotEmpty()) {
                        item(key = "continue_watching") {
                            Column {
                                SectionHeader(
                                    title = "Continue Watching",
                                    subtitle = "Pick up right where you left off"
                                )
                                Spacer(Modifier.height(6.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(state.continueWatching, key = { it.key }) { historyItem ->
                                        ContinueWatchingCard(
                                            item = historyItem,
                                            onClick = { onResumeHistory(historyItem) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(state.catalogRows, key = { it.key }) { row ->
                        Column {
                            SectionHeader(
                                title = row.title,
                                subtitle = row.addonName,
                                actionText = "See All",
                                onActionClick = {
                                    onOpenCatalogBrowse(
                                        row.addon.manifestUrl,
                                        row.catalog.type,
                                        row.catalog.id,
                                        row.title,
                                        row.defaultGenre
                                    )
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(row.items, key = { "${row.key}_${it.id}" }) { media ->
                                    PosterCard(
                                        item = media,
                                        onClick = { onOpenDetail(media.type, media.id, row.addon.manifestUrl) }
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
private fun HeroCarousel(
    items: List<MetaSummary>,
    watchlistIds: Set<String>,
    onOpenDetail: (MetaSummary) -> Unit,
    onToggleWatchlist: (MetaSummary) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(430.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            val inLibrary = "${item.type}:${item.id}" in watchlistIds

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenDetail(item) }
            ) {
                AsyncImage(
                    model = item.background ?: item.poster,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Top status-bar scrim + bottom deep cinematic scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to CineColors.ObsidianBg.copy(alpha = 0.65f),
                                    0.35f to Color.Transparent,
                                    0.68f to CineColors.ObsidianBg.copy(alpha = 0.80f),
                                    1.0f to CineColors.ObsidianBg
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    if (!item.logo.isNullOrBlank()) {
                        AsyncImage(
                            model = item.logo,
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(64.dp)
                                .fillMaxWidth(0.68f)
                        )
                        Spacer(Modifier.height(10.dp))
                    } else {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.headlineLarge,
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
                        val rating = item.imdbRating?.takeIf { it.isNotBlank() && it != "0" }
                        if (rating != null) {
                            Surface(
                                color = CineColors.GoldBadge.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.border(
                                    1.dp,
                                    CineColors.GoldBadge.copy(alpha = 0.5f),
                                    RoundedCornerShape(6.dp)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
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

                        if (item.displayYear.isNotBlank()) {
                            Text(
                                text = item.displayYear.take(4),
                                color = CineColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        val genres = item.displayGenres.take(3).joinToString(" • ")
                        if (genres.isNotBlank()) {
                            Text(
                                text = genres,
                                color = CineColors.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!item.description.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = item.description,
                            color = CineColors.TextSecondary,
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onOpenDetail(item) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CineColors.CrimsonPrimary,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Watch Now", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onToggleWatchlist(item) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Black.copy(alpha = 0.45f),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = if (inLibrary) Icons.Rounded.Check else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = if (inLibrary) CineColors.EmeraldBadge else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (inLibrary) "In Library" else "My Library")
                        }
                    }
                }
            }
        }

        // Top app branding pill & pager dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(CineColors.CrimsonPrimary)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "CineStream",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(items.size) { index ->
                    val selected = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (selected) 18.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) CineColors.CrimsonPrimary
                                else Color.White.copy(alpha = 0.4f)
                            )
                    )
                }
            }
        }
    }
}
