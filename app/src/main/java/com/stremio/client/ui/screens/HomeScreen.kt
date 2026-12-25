package com.stremio.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stremio.client.R
import com.stremio.client.data.model.CatalogCardItem
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.ui.components.ContinueWatchingCard
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.MediaBadge
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.components.ShimmerBox
import com.stremio.client.ui.theme.OttColors
import com.stremio.client.ui.viewmodel.CatalogRowState
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onCatalogClick: (addonBaseUrl: String, type: String, catalogId: String, title: String) -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit,
    searchMode: Boolean = false,
    onSearchClick: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null
) {
    val state by viewModel.homeState.collectAsState()
    val rows by viewModel.catalogRows.collectAsState()

    BackHandler(enabled = searchMode && state.searchQuery.isNotEmpty()) {
        viewModel.updateSearchQuery("")
    }

    // Preload the first few rows so the hero banner has something to feature
    LaunchedEffect(state.catalogs) {
        state.catalogs.take(3).forEach { viewModel.loadRow(it) }
    }

    if (searchMode) {
        SearchModeContent(
            query = state.searchQuery,
            searchedQuery = state.searchedQuery,
            isSearching = state.isSearching,
            results = state.searchResults,
            onQueryChange = viewModel::updateSearchQuery,
            onSearch = viewModel::performSearch,
            onMetaClick = onMetaClick
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OttColors.BackgroundPrimary)
    ) {
        when {
            state.isLoadingAddons -> {
                HomeLoadingSkeleton()
            }

            state.catalogs.isEmpty() -> {
                Column(Modifier.fillMaxSize()) {
                    HomeTopBar(
                        onSearchClick = onSearchClick,
                        onSettingsClick = onSettingsClick
                    )
                    EmptyState(
                        title = state.errorMessage ?: "No catalogs available",
                        subtitle = "Install or enable a catalog addon in Settings to start discovering movies and series.",
                        icon = Icons.Rounded.LocalMovies,
                        actionLabel = if (onSettingsClick != null) "Open Settings" else null,
                        onAction = onSettingsClick
                    )
                }
            }

            else -> {
                val featuredRow = state.catalogs.take(3).firstOrNull { !rows[viewModel.rowKey(it)]?.items.isNullOrEmpty() }
                val recent = History.read(LocalContext.current, "recent")

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    if (featuredRow != null) {
                        val heroItems = rows[viewModel.rowKey(featuredRow)]?.items?.take(5).orEmpty()
                        item(key = "hero") {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                HeroBannerPager(
                                    items = heroItems,
                                    fallbackType = featuredRow.catalog.type,
                                    onWatchClick = { meta ->
                                        onMetaClick(
                                            featuredRow.addonBaseUrl,
                                            meta.type.ifBlank { featuredRow.catalog.type },
                                            meta.id
                                        )
                                    }
                                )
                                HomeTopBar(
                                    onSearchClick = onSearchClick,
                                    onSettingsClick = onSettingsClick,
                                    overHero = true
                                )
                            }
                        }
                    } else {
                        item(key = "topbar") {
                            HomeTopBar(
                                onSearchClick = onSearchClick,
                                onSettingsClick = onSettingsClick
                            )
                        }
                    }

                    if (recent.isNotEmpty()) {
                        item(key = "continue_watching") {
                            Column {
                                SectionHeader(
                                    title = "Continue Watching",
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                                Spacer(Modifier.height(12.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recent, key = { "${it[0]}|${it[2]}" }) { entry ->
                                        ContinueWatchingCard(
                                            title = entry[3],
                                            poster = entry[4],
                                            mediaType = entry[1],
                                            modifier = Modifier.width(114.dp),
                                            onClick = { onMetaClick(entry[0], entry[1], entry[2]) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = state.catalogs,
                        key = { viewModel.rowKey(it) }
                    ) { item ->
                        CatalogRow(
                            item = item,
                            row = rows[viewModel.rowKey(item)],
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
            }
        }
    }
}

@Composable
private fun HomeTopBar(
    onSearchClick: (() -> Unit)?,
    onSettingsClick: (() -> Unit)?,
    overHero: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (overHero) {
                    Brush.verticalGradient(
                        listOf(
                            OttColors.BackgroundPrimary.copy(alpha = 0.86f),
                            OttColors.BackgroundPrimary.copy(alpha = 0.4f),
                            Color.Transparent
                        )
                    )
                } else {
                    Brush.verticalGradient(listOf(OttColors.BackgroundPrimary, OttColors.BackgroundPrimary))
                }
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Brand emblem + wordmark
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(OttColors.AccentPrimary, OttColors.AccentSecondary)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = OttColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onSearchClick != null) {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x9912141C))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = OttColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (onSettingsClick != null) {
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x9912141C))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = OttColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun HeroBannerPager(
    items: List<MetaPreview>,
    fallbackType: String,
    onWatchClick: (MetaPreview) -> Unit
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })
    val context = LocalContext.current

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val meta = items[page]
            val mediaType = meta.type.ifBlank { fallbackType }
            val typeLabel = if (mediaType.equals("series", ignoreCase = true)) "FEATURED SERIES" else "FEATURED MOVIE"

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp)
                    .background(OttColors.BackgroundSecondary)
                    .clickable { onWatchClick(meta) }
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(meta.background?.takeIf { it.isNotBlank() } ?: meta.poster)
                        .crossfade(300)
                        .build(),
                    contentDescription = meta.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Cinematic multi-stop dark scrim into primary background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to OttColors.BackgroundPrimary.copy(alpha = 0.55f),
                                0.25f to Color.Transparent,
                                0.48f to OttColors.BackgroundPrimary.copy(alpha = 0.35f),
                                0.78f to OttColors.BackgroundPrimary.copy(alpha = 0.88f),
                                1.0f to OttColors.BackgroundPrimary
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MediaBadge(
                            text = typeLabel,
                            containerColor = OttColors.AccentPrimary.copy(alpha = 0.25f),
                            contentColor = OttColors.AccentSecondary
                        )
                        if (!meta.imdbRating.isNullOrBlank()) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xB3090A0F))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = OttColors.RatingGold,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = meta.imdbRating,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                        if (meta.displayYear.isNotBlank()) {
                            Text(
                                text = meta.displayYear,
                                style = MaterialTheme.typography.labelMedium,
                                color = OttColors.TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = meta.name,
                        style = MaterialTheme.typography.displaySmall,
                        color = OttColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (meta.genres.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = meta.genres.take(3).joinToString("  •  "),
                            style = MaterialTheme.typography.bodySmall,
                            color = OttColors.AccentSecondary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (!meta.description.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = meta.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = OttColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onWatchClick(meta) },
                            modifier = Modifier
                                .weight(1.2f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = OttColors.AccentPrimary,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Watch Now",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = { onWatchClick(meta) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = OttColors.CardSurface.copy(alpha = 0.72f),
                                contentColor = OttColors.TextPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "More Details",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (items.size > 1) {
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(items.size) { index ->
                    val active = index == pagerState.currentPage
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 22.dp else 6.dp,
                        animationSpec = tween(250),
                        label = "heroDotW"
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) OttColors.AccentPrimary else OttColors.BorderSubtle,
                        animationSpec = tween(250),
                        label = "heroDotC"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = dotWidth, height = 6.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogRow(
    item: CatalogCardItem,
    row: CatalogRowState?,
    onLoad: () -> Unit,
    onRetry: () -> Unit,
    onSeeAll: (title: String) -> Unit,
    onMetaClick: (MetaPreview) -> Unit
) {
    // Keyed on "row == null" so a row reloads after the cache is cleared
    LaunchedEffect(item, row == null) { onLoad() }

    val typeLabel = item.catalog.type.replaceFirstChar { it.uppercase() }
    val title = item.catalog.name.ifBlank { item.catalog.id }
    val displayTitle = "$title · $typeLabel"

    Column {
        SectionHeader(
            title = displayTitle,
            subtitle = item.addonName,
            actionLabel = "See all",
            onAction = { onSeeAll(displayTitle) },
            modifier = Modifier.padding(start = 16.dp, end = 8.dp)
        )
        Spacer(Modifier.height(12.dp))

        val metas = row?.items
        when {
            row?.failed == true -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(OttColors.CardSurface)
                        .border(1.dp, OttColors.Divider, RoundedCornerShape(14.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Retry",
                        tint = OttColors.AccentSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Couldn't load catalog. Tap to retry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OttColors.TextSecondary
                    )
                }
            }

            metas == null -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    userScrollEnabled = false
                ) {
                    items(List(4) { it }) {
                        Column(Modifier.width(124.dp)) {
                            ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                            Spacer(Modifier.height(8.dp))
                            ShimmerBox(Modifier.fillMaxWidth(0.8f).height(12.dp))
                        }
                    }
                }
            }

            metas.isEmpty() -> {
                Text(
                    text = "Nothing here yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OttColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            else -> {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(metas.take(20), key = { "${it.type}|${it.id}" }) { meta ->
                        PosterCard(
                            name = meta.name,
                            poster = meta.poster,
                            year = meta.displayYear,
                            rating = meta.imdbRating,
                            modifier = Modifier.width(124.dp),
                            onClick = { onMetaClick(meta) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLoadingSkeleton() {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        userScrollEnabled = false,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        item {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(440.dp)
            )
        }
        items(2) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                ShimmerBox(Modifier.width(160.dp).height(18.dp))
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        ShimmerBox(Modifier.width(124.dp).aspectRatio(2f / 3f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchModeContent(
    query: String,
    searchedQuery: String,
    isSearching: Boolean,
    results: List<Pair<String, MetaPreview>>,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit
) {
    val trimmed = query.trim()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OttColors.BackgroundPrimary)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = "Discover",
                style = MaterialTheme.typography.headlineMedium,
                color = OttColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Search movies and series across your catalogs",
                style = MaterialTheme.typography.bodySmall,
                color = OttColors.TextSecondary
            )
            Spacer(Modifier.height(14.dp))
            SearchField(
                query = query,
                onChange = onQueryChange,
                onSearch = onSearch
            )
        }

        when {
            isSearching -> {
                SearchLoadingGrid()
            }

            trimmed.isNotEmpty() && results.isNotEmpty() -> {
                SearchResults(results = results, onOpen = onMetaClick)
            }

            trimmed.isNotEmpty() && trimmed == searchedQuery -> {
                EmptyState(
                    title = "No results found",
                    subtitle = "We couldn't find anything matching \"$trimmed\". Try checking the spelling or searching a different title.",
                    icon = Icons.Rounded.Search,
                    actionLabel = "Clear search",
                    onAction = { onQueryChange("") }
                )
            }

            else -> {
                EmptyState(
                    title = "Find something to watch",
                    subtitle = "Type a movie or series title above and press search.",
                    icon = Icons.Rounded.Search
                )
            }
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) OttColors.AccentPrimary else OttColors.Divider,
        animationSpec = tween(200),
        label = "searchBorder"
    )
    val shape = RoundedCornerShape(16.dp)

    TextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.2.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused },
        placeholder = {
            Text(
                text = "Search movies, series...",
                style = MaterialTheme.typography.bodyMedium,
                color = OttColors.TextSecondary
            )
        },
        singleLine = true,
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = if (focused) OttColors.AccentSecondary else OttColors.TextSecondary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(
                        imageVector = Icons.Rounded.Clear,
                        contentDescription = "Clear search",
                        tint = OttColors.TextSecondary
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = {
            focusManager.clearFocus()
            onSearch()
        }),
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = OttColors.CardSurface,
            unfocusedContainerColor = OttColors.CardSurface,
            focusedTextColor = OttColors.TextPrimary,
            unfocusedTextColor = OttColors.TextPrimary,
            cursorColor = OttColors.AccentPrimary,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        )
    )
}

@Composable
private fun SearchLoadingGrid() {
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 110.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 110.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            userScrollEnabled = false
        ) {
            items(List(9) { it }) {
                Column {
                    ShimmerBox(Modifier.fillMaxWidth().aspectRatio(2f / 3f))
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.fillMaxWidth(0.75f).height(12.dp))
                }
            }
        }
        Loader(Modifier.align(Alignment.Center))
    }
}
