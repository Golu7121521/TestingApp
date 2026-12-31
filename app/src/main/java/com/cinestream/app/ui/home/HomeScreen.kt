package com.cinestream.app.ui.home

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.download.Downloads
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.components.BrandLogoMark
import com.cinestream.app.ui.components.ContinueWatchingCard
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.GlassIconButton
import com.cinestream.app.ui.components.MetadataBadge
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.components.SectionHeader
import com.cinestream.app.ui.components.TopTenPosterCard
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDetail: (type: String, id: String, addonUrl: String?) -> Unit,
    onOpenCatalogBrowse: (addonUrl: String, type: String, catalogId: String, title: String, genre: String?) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val downloads by Downloads.items.collectAsStateWithLifecycle()
    val downloadedMetaIds = remember(downloads) {
        downloads.filter { it.isCompleted }.map { it.meta.metaId }.toSet()
    }

    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedType = listOf(null, "movie", "series")[filterIndex]
    val filteredRows = remember(state.catalogRows, selectedType) {
        state.catalogRows.filter { selectedType == null || it.catalog.type == selectedType }
    }
    val heroItems: List<MetaSummary> = remember(state.heroItems, filteredRows, selectedType) {
        if (selectedType == null) state.heroItems
        else filteredRows.firstOrNull()?.items.orEmpty()
            .filter { !it.background.isNullOrBlank() || !it.poster.isNullOrBlank() }
            .take(6)
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
    ) {
        when {
            state.catalogRows.isEmpty() && state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = CineColors.AccentBright)
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Loading cinema catalogs...",
                            color = CineColors.TextSecondary,
                            fontSize = 14.sp
                        )
                    }
                }
            }

            state.catalogRows.isEmpty() -> {
                EmptyState(
                    icon = Icons.Rounded.Movie,
                    title = "Catalogs Unavailable",
                    hint = state.error ?: "Check your internet connection or Catalog Addons in Settings.",
                    actionLabel = "Retry",
                    onAction = viewModel::refresh
                )
            }

            else -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (heroItems.isNotEmpty()) {
                            item(key = "hero_spotlight_$selectedType") {
                                key(filterIndex) {
                                    CinemaHeroCarousel(
                                        items = heroItems,
                                        watchlistIds = state.watchlistIds,
                                        onOpenDetail = { item -> onOpenDetail(item.type, item.id, null) },
                                        onToggleWatchlist = viewModel::toggleWatchlist
                                    )
                                }
                            }
                        } else {
                            item(key = "spacer_top") {
                                Spacer(Modifier.statusBarsPadding().height(64.dp))
                            }
                        }

                        // Quick genre shortcuts backed by the primary catalog
                        val primaryRow = filteredRows.firstOrNull()
                        val quickGenres = primaryRow?.catalog?.genreOptions()?.take(10).orEmpty()
                        if (primaryRow != null && quickGenres.isNotEmpty()) {
                            item(key = "quick_genres") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(quickGenres) { genre ->
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(CineColors.SurfaceDark)
                                                .border(1.dp, CineColors.GlassBorder, CircleShape)
                                                .clickable {
                                                    onOpenCatalogBrowse(
                                                        primaryRow.addon.manifestUrl,
                                                        primaryRow.catalog.type,
                                                        primaryRow.catalog.id,
                                                        "${primaryRow.title} · $genre",
                                                        genre
                                                    )
                                                }
                                                .padding(horizontal = 14.dp, vertical = 7.dp)
                                        ) {
                                            Text(
                                                text = genre,
                                                color = CineColors.TextSecondary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Continue Watching Rail
                        if (state.continueWatching.isNotEmpty()) {
                            item(key = "continue_watching") {
                                Column {
                                    SectionHeader(
                                        title = "Continue Watching",
                                        subtitle = "Pick up right where you left off"
                                    )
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

                        // Catalog Rows (Top 10 showcase for the first row, rich poster cards for all)
                        itemsIndexed(filteredRows, key = { _, row -> row.key }) { index, row ->
                            val isTopTen = index == 0
                            Column {
                                SectionHeader(
                                    title = if (isTopTen) "Top 10 ${row.title}" else row.title,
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
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (isTopTen) {
                                        itemsIndexed(
                                            row.items.take(10),
                                            key = { _, m -> "${row.key}_top_${m.id}" }
                                        ) { rankIdx, media ->
                                            TopTenPosterCard(
                                                rank = rankIdx + 1,
                                                item = media,
                                                isDownloaded = media.id in downloadedMetaIds,
                                                onClick = { onOpenDetail(media.type, media.id, row.addon.manifestUrl) }
                                            )
                                        }
                                    } else {
                                        items(row.items, key = { "${row.key}_${it.id}" }) { media ->
                                            PosterCard(
                                                item = media,
                                                isDownloaded = media.id in downloadedMetaIds,
                                                onClick = { onOpenDetail(media.type, media.id, row.addon.manifestUrl) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating translucent header over the hero
                    FloatingHomeHeader(
                        filterIndex = filterIndex,
                        onFilterSelect = { filterIndex = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingHomeHeader(
    filterIndex: Int,
    onFilterSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        CineColors.ObsidianBg.copy(alpha = 0.88f),
                        CineColors.ObsidianBg.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BrandLogoMark()

        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(CineColors.GlassBg)
                .border(1.dp, CineColors.GlassBorder, CircleShape)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            listOf("All", "Movies", "Series").forEachIndexed { idx, label ->
                val active = idx == filterIndex
                val bg by animateColorAsState(
                    targetValue = if (active) CineColors.Accent else Color.Transparent,
                    label = "homeTabBg"
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onFilterSelect(idx) }
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else CineColors.TextSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun CinemaHeroCarousel(
    items: List<MetaSummary>,
    watchlistIds: Set<String>,
    onOpenDetail: (MetaSummary) -> Unit,
    onToggleWatchlist: (MetaSummary) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, items.size) {
        if (!pagerState.isScrollInProgress && items.size > 1) {
            delay(5500)
            pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
        }
    }

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(455.dp)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = items[page]
                val inList = "${item.type}:${item.id}" in watchlistIds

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

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(CineColors.HeroBackdropGradient)
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MetadataBadge(
                                text = "FEATURED",
                                color = Color.White,
                                containerColor = CineColors.Accent.copy(alpha = 0.9f)
                            )
                            MetadataBadge(
                                text = if (item.type == "movie") "MOVIE" else "SERIES",
                                color = CineColors.SkyAccent,
                                containerColor = CineColors.GlassBg
                            )
                            item.imdbRating?.takeIf { it.isNotBlank() && it != "0" }?.let { rating ->
                                MetadataBadge(
                                    text = rating,
                                    color = CineColors.GoldBadge,
                                    containerColor = CineColors.GlassBg,
                                    icon = Icons.Rounded.Star,
                                    iconTint = CineColors.GoldBadge
                                )
                            }
                            if (item.displayYear.isNotBlank()) {
                                Text(
                                    text = item.displayYear.take(4),
                                    color = CineColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        val genres = item.displayGenres.take(3).joinToString("  •  ")
                        if (genres.isNotBlank()) {
                            Text(
                                text = genres,
                                color = CineColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        item.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            Text(
                                text = desc,
                                color = CineColors.TextSecondary.copy(alpha = 0.9f),
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(Modifier.height(2.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineColors.PrimaryGradient)
                                    .clickable { onOpenDetail(item) },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Watch Now",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineColors.GlassBg)
                                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(12.dp))
                                    .clickable { onToggleWatchlist(item) }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (inList) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = "My List",
                                    tint = if (inList) CineColors.EmeraldBadge else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (inList) "Saved" else "My List",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            GlassIconButton(
                                onClick = { onOpenDetail(item) },
                                icon = Icons.Rounded.Info,
                                contentDescription = "Details",
                                size = 46.dp
                            )
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { i ->
                    val active = i == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(if (active) 20.dp else 6.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(if (active) CineColors.AccentBright else CineColors.SurfaceHighlight)
                    )
                }
            }
        }
    }
}
