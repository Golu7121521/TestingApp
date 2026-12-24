package com.stremio.client.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stremio.client.data.model.CatalogCardItem
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.ui.components.CinemaBrandLogo
import com.stremio.client.ui.components.CinemaFilterPill
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.PosterCardSkeleton
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.CardBackground
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.RatingGold
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
import com.stremio.client.ui.viewmodel.CatalogRowState
import com.stremio.client.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onCatalogClick: (addonBaseUrl: String, type: String, catalogId: String, title: String) -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit,
    onSearchClick: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()
    val library by viewModel.library.collectAsState()
    var selectedType by rememberSaveable { mutableStateOf("All") }

    // Preload the first few rows so the hero carousel has immediate featured content
    LaunchedEffect(state.catalogs) {
        state.catalogs.take(4).forEach { viewModel.loadRow(it) }
    }

    val availableTypes = remember(state.catalogs) {
        val types = state.catalogs.map { it.catalog.type.lowercase() }.distinct()
        buildList {
            add("All")
            if ("movie" in types) add("Movies")
            if ("series" in types) add("Series")
        }
    }

    val filteredCatalogs = remember(state.catalogs, selectedType) {
        when (selectedType) {
            "Movies" -> state.catalogs.filter { it.catalog.type.equals("movie", ignoreCase = true) }
            "Series" -> state.catalogs.filter { it.catalog.type.equals("series", ignoreCase = true) }
            else -> state.catalogs
        }
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp
    val posterWidth = if (screenWidth >= 600) 146.dp else 126.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
    ) {
        when {
            state.isLoadingAddons -> {
                HomeLoadingSkeleton(posterWidth = posterWidth)
            }

            state.catalogs.isEmpty() -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    HomeTopBar(onSearchClick = onSearchClick, overlay = false)
                    EmptyState(
                        title = state.errorMessage ?: "Your cinema is empty",
                        subtitle = "Install a Stremio addon or catalog provider in Settings to start streaming.",
                        actionLabel = "Open Settings",
                        onAction = onOpenSettings
                    )
                }
            }

            else -> {
                val featuredRow = filteredCatalogs.take(4).firstOrNull {
                    !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty()
                } ?: state.catalogs.take(4).firstOrNull {
                    !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty()
                }
                val featured = featuredRow?.let { rows[viewModel.rowKey(it)]?.items?.take(6) }.orEmpty()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    if (featuredRow != null && featured.isNotEmpty()) {
                        item(key = "hero_carousel") {
                            HeroCarousel(
                                items = featured,
                                addonBaseUrl = featuredRow.addonBaseUrl,
                                fallbackType = featuredRow.catalog.type,
                                savedIds = library.mapNotNull { it.getOrNull(2) }.toSet(),
                                onWatchClick = { meta ->
                                    onMetaClick(
                                        featuredRow.addonBaseUrl,
                                        meta.type.ifBlank { featuredRow.catalog.type },
                                        meta.id
                                    )
                                },
                                onToggleWatchlist = { meta ->
                                    val resolvedType = meta.type.ifBlank { featuredRow.catalog.type }
                                    viewModel.toggleLibrary(
                                        listOf(
                                            featuredRow.addonBaseUrl,
                                            resolvedType,
                                            meta.id,
                                            meta.name,
                                            meta.poster.orEmpty()
                                        )
                                    )
                                }
                            )
                        }
                    } else {
                        item(key = "hero_skeleton") {
                            HeroSkeleton()
                        }
                    }

                    if (availableTypes.size > 1) {
                        item(key = "category_filters") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(availableTypes) { typeLabel ->
                                    CinemaFilterPill(
                                        label = typeLabel,
                                        selected = selectedType == typeLabel,
                                        onClick = { selectedType = typeLabel }
                                    )
                                }
                            }
                        }
                    }

                    items(
                        items = filteredCatalogs,
                        key = { viewModel.rowKey(it) }
                    ) { item ->
                        CatalogRow(
                            item = item,
                            row = rows[viewModel.rowKey(item)],
                            posterWidth = posterWidth,
                            onLoad = { viewModel.loadRow(item) },
                            onRetry = { viewModel.loadRow(item, force = true) },
                            onSeeAll = { title ->
                                onCatalogClick(item.addonBaseUrl, item.catalog.type, item.catalog.id, title)
                            },
                            onMetaClick = { meta ->
                                onMetaClick(item.addonBaseUrl, meta.type.ifBlank { item.catalog.type }, meta.id)
                            }
                        )
                    }
                }

                // Floating cinematic header overlay
                HomeTopBar(
                    onSearchClick = onSearchClick,
                    overlay = true,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    onSearchClick: () -> Unit,
    overlay: Boolean,
    modifier: Modifier = Modifier
) {
    val bgModifier = if (overlay) {
        Modifier.background(
            Brush.verticalGradient(
                0f to MainBackground.copy(alpha = 0.88f),
                0.65f to MainBackground.copy(alpha = 0.45f),
                1f to Color.Transparent
            )
        )
    } else {
        Modifier.background(MainBackground)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(bgModifier)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        CinemaBrandLogo()

        IconButton(
            onClick = onSearchClick,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(SecondaryBackground.copy(alpha = 0.82f))
                .border(1.dp, BorderColor, CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = PrimaryText,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HeroCarousel(
    items: List<MetaPreview>,
    addonBaseUrl: String,
    fallbackType: String,
    savedIds: Set<String>,
    onWatchClick: (MetaPreview) -> Unit,
    onToggleWatchlist: (MetaPreview) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })
    val context = LocalContext.current
    val screenWidth = LocalConfiguration.current.screenWidthDp
    val heroHeight = if (screenWidth >= 600) 520.dp else 490.dp

    // Gentle auto-advance while user isn't dragging
    LaunchedEffect(pagerState, items.size) {
        if (items.size <= 1) return@LaunchedEffect
        while (true) {
            delay(6500)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next, animationSpec = tween(550))
            }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val meta = items[page]
            val isSaved = meta.id in savedIds
            val artworkUrl = meta.background?.takeIf { it.isNotBlank() } ?: meta.poster

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
                    .background(SecondaryBackground)
                    .clickable { onWatchClick(meta) }
            ) {
                if (!artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(artworkUrl)
                            .crossfade(350)
                            .build(),
                        contentDescription = meta.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Cinematic vignette into #09090F
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to MainBackground.copy(alpha = 0.55f),
                                0.25f to Color.Transparent,
                                0.52f to MainBackground.copy(alpha = 0.35f),
                                0.80f to MainBackground.copy(alpha = 0.88f),
                                1f to MainBackground
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    // Featured badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(PrimaryAccent.copy(alpha = 0.22f))
                            .border(1.dp, SecondaryAccent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "FEATURED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 1.2.sp,
                                fontSize = 10.sp
                            ),
                            color = SecondaryAccent
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.headlineLarge,
                        color = PrimaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(Modifier.height(8.dp))

                    // Metadata row: Rating, Year, Genres
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!meta.imdbRating.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CardBackground.copy(alpha = 0.85f))
                                    .border(1.dp, BorderColor, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = RatingGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = meta.imdbRating,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryText
                                )
                            }
                        }

                        val metaSummary = (listOf(meta.displayYear) + meta.genres.take(2))
                            .filter { it.isNotBlank() }
                            .joinToString("  •  ")
                        if (metaSummary.isNotBlank()) {
                            Text(
                                text = metaSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (!meta.description.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = meta.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = SecondaryText.copy(alpha = 0.92f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { onWatchClick(meta) },
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryAccent,
                                contentColor = PrimaryText
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Watch Now",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = { onToggleWatchlist(meta) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSaved) SecondaryAccent else BorderColor
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (isSaved) PrimaryAccent.copy(alpha = 0.18f) else CardBackground.copy(alpha = 0.85f),
                                contentColor = PrimaryText
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp)
                        ) {
                            Icon(
                                imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Add,
                                contentDescription = null,
                                tint = if (isSaved) SecondaryAccent else PrimaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isSaved) "In Watchlist" else "Watchlist",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { index ->
                    val active = index == pagerState.currentPage
                    val indicatorWidth by animateDpAsState(
                        targetValue = if (active) 22.dp else 6.dp,
                        animationSpec = tween(220),
                        label = "heroIndicatorW"
                    )
                    val indicatorColor by animateColorAsState(
                        targetValue = if (active) PrimaryAccent else BorderColor,
                        animationSpec = tween(220),
                        label = "heroIndicatorC"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = indicatorWidth, height = 6.dp)
                            .clip(CircleShape)
                            .background(indicatorColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSkeleton() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
            .background(SecondaryBackground)
    ) {
        ShimmerBox(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(0.dp)
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to MainBackground
                    )
                )
                .padding(18.dp)
        ) {
            ShimmerBox(Modifier.width(84.dp).height(20.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(10.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.7f).height(30.dp), RoundedCornerShape(8.dp))
            Spacer(Modifier.height(10.dp))
            ShimmerBox(Modifier.fillMaxWidth(0.45f).height(16.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(Modifier.weight(1.35f).height(48.dp), RoundedCornerShape(12.dp))
                ShimmerBox(Modifier.weight(1f).height(48.dp), RoundedCornerShape(12.dp))
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton(posterWidth: androidx.compose.ui.unit.Dp) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 110.dp)
    ) {
        item { HeroSkeleton() }
        items(3) {
            Column {
                ShimmerBox(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .width(160.dp)
                        .height(20.dp),
                    shape = RoundedCornerShape(6.dp)
                )
                Spacer(Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(4) {
                        PosterCardSkeleton(modifier = Modifier.width(posterWidth))
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogRow(
    item: CatalogCardItem,
    row: CatalogRowState?,
    posterWidth: androidx.compose.ui.unit.Dp,
    onLoad: () -> Unit,
    onRetry: () -> Unit,
    onSeeAll: (title: String) -> Unit,
    onMetaClick: (MetaPreview) -> Unit
) {
    // Keyed on "row == null" so a row reloads after cache/addon refresh
    LaunchedEffect(item, row == null) { onLoad() }

    val typeLabel = item.catalog.type.replaceFirstChar { it.uppercase() }
    val rawName = item.catalog.name.ifBlank { item.catalog.id }
    val displayTitle = if (rawName.contains(typeLabel, ignoreCase = true)) {
        rawName
    } else {
        "$rawName · $typeLabel"
    }

    Column {
        SectionHeader(
            title = displayTitle,
            subtitle = item.addonName,
            actionText = "See all",
            onActionClick = { onSeeAll(displayTitle) },
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(Modifier.height(12.dp))

        val metas = row?.items
        when {
            row?.failed == true -> {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CardBackground)
                        .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        tint = SecondaryAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Couldn't load catalog. Tap to retry",
                        style = MaterialTheme.typography.bodySmall,
                        color = SecondaryText
                    )
                }
            }

            metas == null -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(4) {
                        PosterCardSkeleton(modifier = Modifier.width(posterWidth))
                    }
                }
            }

            metas.isEmpty() -> {
                Text(
                    text = "No titles available right now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = metas.take(20),
                        key = { "${item.catalog.id}_${it.id}" }
                    ) { meta ->
                        PosterCard(
                            name = meta.name,
                            poster = meta.poster,
                            year = meta.displayYear,
                            rating = meta.imdbRating,
                            modifier = Modifier.width(posterWidth)
                        ) {
                            onMetaClick(meta)
                        }
                    }
                }
            }
        }
    }
}
