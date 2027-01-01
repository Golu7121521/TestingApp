package com.cinestream.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import coil3.compose.SubcomposeAsyncImage
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.CatalogRowData
import com.cinestream.app.model.DownloadStatus
import com.cinestream.app.model.StremioCatalog
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.model.WatchlistItem
import com.cinestream.app.ui.components.BadgePill
import com.cinestream.app.ui.components.BrandLogoMark
import com.cinestream.app.ui.components.ContinueWatchingCard
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.components.PosterFallback
import com.cinestream.app.ui.components.SectionHeader
import com.cinestream.app.ui.components.TopTenPosterCard
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.HeroBackdropGradient
import com.cinestream.app.ui.theme.PrimaryGradient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: CineStreamRepository,
    onOpenDetail: (type: String, id: String, autoWatch: Boolean) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit,
    onOpenCatalogBrowse: (addonId: String, addonName: String, catalog: StremioCatalog, initialGenre: String?) -> Unit
) {
    val homeRows by repository.homeRows.collectAsState()
    val isLoading by repository.isLoadingHome.collectAsState()
    val watchlist by repository.watchlist.collectAsState()
    val history by repository.watchHistory.collectAsState()
    val downloads by repository.downloads.collectAsState()
    val scope = rememberCoroutineScope()

    var filterMode by remember { mutableStateOf("All") }

    val downloadedMetaIds = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED }.map { it.metaId }.toSet()
    }
    val watchlistIds = remember(watchlist) { watchlist.map { it.id }.toSet() }

    val filteredRows = remember(homeRows, filterMode) {
        when (filterMode) {
            "Movies" -> homeRows.filter { it.catalog.type.equals("movie", ignoreCase = true) }
            "Series" -> homeRows.filter { it.catalog.type.equals("series", ignoreCase = true) }
            else -> homeRows
        }
    }

    val heroItems = remember(filteredRows) {
        filteredRows.flatMap { it.items }
            .distinctBy { it.id }
            .take(6)
    }

    val continueWatching = remember(history, filterMode) {
        history.filter { !it.completed && it.progressFraction in 0.02f..0.92f }
            .filter {
                when (filterMode) {
                    "Movies" -> it.type.equals("movie", ignoreCase = true)
                    "Series" -> it.type.equals("series", ignoreCase = true)
                    else -> true
                }
            }
            .take(12)
    }

    val primaryCatalogPair = remember(homeRows) { repository.primaryCatalogAndAddon() }
    val quickGenres = remember(primaryCatalogPair) {
        val fromAddon = primaryCatalogPair?.second?.allGenres().orEmpty()
        fromAddon.ifEmpty {
            listOf("Action", "Adventure", "Animation", "Comedy", "Crime", "Drama", "Horror", "Sci-Fi", "Thriller")
        }.take(12)
    }

    PullToRefreshBox(
        isRefreshing = isLoading,
        onRefresh = { scope.launch { repository.refreshHomeCatalogs() } },
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
    ) {
        if (filteredRows.isEmpty() && isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CineColors.AccentBright)
            }
        } else if (filteredRows.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Rounded.Movie,
                    title = "No Catalogs Loaded",
                    subtitle = "Pull down to refresh or manage your Stremio catalog addons in Settings."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                // Hero Spotlight Carousel
                if (heroItems.isNotEmpty()) {
                    item(key = "hero_carousel") {
                        CinemaHeroCarousel(
                            items = heroItems,
                            watchlistIds = watchlistIds,
                            onWatchNow = { onOpenDetail(it.type, it.id, true) },
                            onInfo = { onOpenDetail(it.type, it.id, false) },
                            onToggleWatchlist = { item ->
                                repository.toggleWatchlist(
                                    WatchlistItem(
                                        id = item.id,
                                        type = item.type,
                                        name = item.name,
                                        poster = item.poster,
                                        background = item.background,
                                        imdbRating = item.imdbRating,
                                        year = item.displayYear
                                    )
                                )
                            }
                        )
                    }
                }

                // Quick Genre Shortcuts Rail
                if (quickGenres.isNotEmpty()) {
                    item(key = "quick_genres") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(quickGenres) { genre ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(CineColors.SurfaceElevated)
                                        .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(20.dp))
                                        .clickable {
                                            val pair = primaryCatalogPair ?: return@clickable
                                            onOpenCatalogBrowse(pair.first.id, pair.first.name, pair.second, genre)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = CineColors.TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Continue Watching Rail
                if (continueWatching.isNotEmpty()) {
                    item(key = "continue_watching") {
                        SectionHeader(title = "Continue Watching", subtitle = "Pick up where you left off")
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(continueWatching, key = { it.contentKey }) { hist ->
                                ContinueWatchingCard(
                                    item = hist,
                                    onClick = { onResumeHistory(hist) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }

                // Top 10 Showcase Rail (first catalog row)
                val firstRow = filteredRows.firstOrNull()
                if (firstRow != null) {
                    item(key = "top_ten_${firstRow.addonId}_${firstRow.catalog.id}") {
                        SectionHeader(
                            title = "Top 10 ${firstRow.catalog.name.ifBlank { "Trending" }}",
                            subtitle = firstRow.addonName,
                            onSeeAll = {
                                onOpenCatalogBrowse(firstRow.addonId, firstRow.addonName, firstRow.catalog, null)
                            }
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            itemsIndexed(firstRow.items.take(10), key = { idx, it -> "${it.id}_$idx" }) { idx, item ->
                                TopTenPosterCard(
                                    rank = idx + 1,
                                    item = item,
                                    isDownloaded = item.id in downloadedMetaIds,
                                    onClick = { onOpenDetail(item.type, item.id, false) }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }

                // Remaining Catalog Poster Rails
                items(
                    items = filteredRows.drop(1),
                    key = { "${it.addonId}_${it.catalog.type}_${it.catalog.id}" }
                ) { row: CatalogRowData ->
                    SectionHeader(
                        title = row.catalog.name.ifBlank { row.catalog.id.replaceFirstChar { it.uppercase() } },
                        subtitle = row.addonName,
                        onSeeAll = {
                            onOpenCatalogBrowse(row.addonId, row.addonName, row.catalog, null)
                        }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(row.items, key = { "${row.catalog.id}_${it.id}" }) { item ->
                            PosterCard(
                                item = item,
                                isDownloaded = item.id in downloadedMetaIds,
                                onClick = { onOpenDetail(item.type, item.id, false) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        // Floating Translucent Header
        FloatingHomeHeader(
            selectedFilter = filterMode,
            onSelectFilter = { filterMode = it },
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun FloatingHomeHeader(
    selectedFilter: String,
    onSelectFilter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xDD07090F), Color(0x6607090F), Color.Transparent)
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        BrandLogoMark()

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(CineColors.GlassBg)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(22.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf("All", "Movies", "Series").forEach { tab ->
                val active = tab == selectedFilter
                val bg by animateColorAsState(
                    if (active) CineColors.Accent else Color.Transparent,
                    label = "filterBg"
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(bg)
                        .clickable { onSelectFilter(tab) }
                        .padding(horizontal = 11.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = tab,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) Color.White else CineColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun CinemaHeroCarousel(
    items: List<CatalogItem>,
    watchlistIds: Set<String>,
    onWatchNow: (CatalogItem) -> Unit,
    onInfo: (CatalogItem) -> Unit,
    onToggleWatchlist: (CatalogItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    // Auto-scroll every 5.5s when idle
    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, items.size) {
        if (items.size > 1 && !pagerState.isScrollInProgress) {
            delay(5_500L)
            val next = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(next)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(455.dp)
        ) { page ->
            val item = items[page]
            val isSaved = item.id in watchlistIds
            Box(modifier = Modifier.fillMaxSize()) {
                SubcomposeAsyncImage(
                    model = item.background ?: item.poster,
                    contentDescription = item.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = { PosterFallback(item.name) }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(HeroBackdropGradient)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    // Metadata badge row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BadgePill("FEATURED", CineColors.Accent, Color.White)
                        BadgePill(
                            text = if (item.isSeries) "SERIES" else "MOVIE",
                            bgColor = CineColors.SkyAccent.copy(alpha = 0.22f),
                            textColor = CineColors.SkyAccent
                        )
                        if (!item.imdbRating.isNullOrBlank() && item.imdbRating != "N/A") {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CineColors.GoldBadge.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = CineColors.GoldBadge,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = item.imdbRating,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CineColors.GoldBadge
                                )
                            }
                        }
                        if (item.displayYear.isNotBlank()) {
                            Text(
                                text = item.displayYear,
                                style = MaterialTheme.typography.labelMedium,
                                color = CineColors.TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.displaySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (item.genres.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.genres.take(3).joinToString(" • "),
                            style = MaterialTheme.typography.labelMedium,
                            color = CineColors.TextSecondary
                        )
                    }

                    if (!item.description.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CineColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // CTA Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1.25f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(PrimaryGradient)
                                .clickable { onWatchNow(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Watch Now",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CineColors.GlassBg)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                .clickable { onToggleWatchlist(item) },
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = if (isSaved) CineColors.EmeraldBadge else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (isSaved) "Saved" else "+ My List",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isSaved) CineColors.EmeraldBadge else Color.White
                                )
                            }
                        }

                        GlassIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Details",
                            onClick = { onInfo(item) },
                            size = 46.dp
                        )
                    }
                }
            }
        }

        // Animated capsule dot pager indicator
        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { idx ->
                    val active = idx == pagerState.currentPage
                    val dotWidth by animateDpAsState(if (active) 20.dp else 6.dp, label = "dotW")
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(if (active) CineColors.AccentBright else CineColors.SurfaceHighlight)
                    )
                }
            }
        }
    }
}
