package com.movieapp.ui.home

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movieapp.data.remote.TmdbConstants
import com.movieapp.domain.model.Genre
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.model.MediaType
import com.movieapp.navigation.SeeAllCategory
import com.movieapp.ui.common.ErrorStateView
import com.movieapp.ui.common.HomeShimmerLoading
import com.movieapp.ui.common.MediaTypeBadge
import com.movieapp.ui.common.NetworkImage
import com.movieapp.ui.common.PosterCard
import com.movieapp.ui.common.SectionHeader
import com.movieapp.ui.player.TrailerPlayerActivity
import com.movieapp.ui.theme.CinemaRed
import com.movieapp.ui.theme.DeepDark
import com.movieapp.ui.theme.RatingGold
import com.movieapp.ui.theme.SurfaceCharcoal
import com.movieapp.ui.theme.TextGray
import com.movieapp.ui.theme.TextWhite
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onMediaClick: (Int, MediaType) -> Unit,
    onSeeAllClick: (SeeAllCategory) -> Unit,
    onGenreClick: (Genre) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.OpenTrailer -> {
                    TrailerPlayerActivity.launch(context, event.videoKey, event.title)
                }
                is HomeEvent.ShowMessage -> {
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    PullToRefreshBox(
        isRefreshing = state.isRefreshing,
        onRefresh = { viewModel.loadHome(isRefresh = true) },
        modifier = modifier
            .fillMaxSize()
            .background(DeepDark)
    ) {
        when {
            state.isLoading && state.heroItems.isEmpty() -> {
                HomeShimmerLoading()
            }

            state.errorMessage != null && state.heroItems.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorStateView(
                        message = state.errorMessage.orEmpty(),
                        onRetry = { viewModel.loadHome(isRefresh = false) }
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    if (state.heroItems.isNotEmpty()) {
                        item(key = "hero_carousel") {
                            HeroFeaturedCarousel(
                                items = state.heroItems,
                                genreNameMap = state.genreNameMap,
                                isFetchingTrailer = state.isFetchingTrailer,
                                onWatchTrailer = { viewModel.onWatchHeroTrailer(it) },
                                onDetailsClick = { onMediaClick(it.id, it.mediaType) }
                            )
                        }
                    }

                    item(key = "quick_genres") {
                        Spacer(modifier = Modifier.height(16.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(viewModel.quickGenres, key = { it.id }) { genre ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onGenreClick(genre) },
                                    label = {
                                        Text(
                                            text = genre.name,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SurfaceCharcoal,
                                        labelColor = TextWhite
                                    ),
                                    border = BorderStroke(1.dp, Color(0xFF282D3C)),
                                    shape = RoundedCornerShape(20.dp)
                                )
                            }
                        }
                    }

                    if (state.trendingMovies.isNotEmpty()) {
                        item(key = "trending_movies") {
                            HomeMediaCarousel(
                                title = "Trending Movies",
                                items = state.trendingMovies,
                                onSeeAllClick = { onSeeAllClick(SeeAllCategory.TRENDING_MOVIES) },
                                onMediaClick = onMediaClick
                            )
                        }
                    }

                    if (state.trendingWebSeries.isNotEmpty()) {
                        item(key = "trending_web_series") {
                            HomeMediaCarousel(
                                title = "Trending Web Series",
                                items = state.trendingWebSeries,
                                onSeeAllClick = { onSeeAllClick(SeeAllCategory.TRENDING_WEB_SERIES) },
                                onMediaClick = onMediaClick
                            )
                        }
                    }

                    if (state.popularMovies.isNotEmpty()) {
                        item(key = "popular_movies") {
                            HomeMediaCarousel(
                                title = "Popular Movies",
                                items = state.popularMovies,
                                onSeeAllClick = { onSeeAllClick(SeeAllCategory.POPULAR_MOVIES) },
                                onMediaClick = onMediaClick
                            )
                        }
                    }

                    if (state.topRatedWebSeries.isNotEmpty()) {
                        item(key = "top_rated_web_series") {
                            HomeMediaCarousel(
                                title = "Top Rated Web Series",
                                items = state.topRatedWebSeries,
                                onSeeAllClick = { onSeeAllClick(SeeAllCategory.TOP_RATED_WEB_SERIES) },
                                onMediaClick = onMediaClick
                            )
                        }
                    }

                    if (state.nowPlayingMovies.isNotEmpty()) {
                        item(key = "now_playing_movies") {
                            HomeMediaCarousel(
                                title = "Now Playing in Theaters",
                                items = state.nowPlayingMovies,
                                onSeeAllClick = { onSeeAllClick(SeeAllCategory.NOW_PLAYING_MOVIES) },
                                onMediaClick = onMediaClick
                            )
                        }
                    }

                    if (state.upcomingMovies.isNotEmpty()) {
                        item(key = "upcoming_movies") {
                            HomeMediaCarousel(
                                title = "Upcoming Movies",
                                items = state.upcomingMovies,
                                onSeeAllClick = { onSeeAllClick(SeeAllCategory.UPCOMING_MOVIES) },
                                onMediaClick = onMediaClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroFeaturedCarousel(
    items: List<MediaItem>,
    genreNameMap: Map<Int, String>,
    isFetchingTrailer: Boolean,
    onWatchTrailer: (MediaItem) -> Unit,
    onDetailsClick: (MediaItem) -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { items.size })

    LaunchedEffect(items.size) {
        if (items.size > 1) {
            while (true) {
                delay(5000L)
                val nextPage = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(nextPage)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(450.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val item = items[page]
            val genresText = item.genreIds
                .mapNotNull { genreNameMap[it] }
                .take(3)
                .joinToString(" • ")

            Box(modifier = Modifier.fillMaxSize()) {
                NetworkImage(
                    url = TmdbConstants.heroBackdropUrl(item.backdropPath ?: item.posterPath),
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxSize()
                )

                // Top and bottom gradient scrims
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.0f to DeepDark.copy(alpha = 0.45f),
                                    0.4f to Color.Transparent,
                                    0.72f to DeepDark.copy(alpha = 0.85f),
                                    1.0f to DeepDark
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 32.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MediaTypeBadge(mediaType = item.mediaType)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = RatingGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = item.formattedRating,
                                style = MaterialTheme.typography.labelLarge,
                                color = TextWhite
                            )
                        }
                        Text(
                            text = "• ${item.releaseYear}",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextGray
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.headlineLarge,
                        color = TextWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (genresText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = genresText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onWatchTrailer(item) },
                            enabled = !isFetchingTrailer,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaRed),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            if (isFetchingTrailer) {
                                CircularProgressIndicator(
                                    color = TextWhite,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = TextWhite,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Watch Trailer",
                                    color = TextWhite,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { onDetailsClick(item) },
                            border = BorderStroke(1.dp, TextWhite.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = SurfaceCharcoal.copy(alpha = 0.65f),
                                contentColor = TextWhite
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Details",
                                color = TextWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Dot Indicators
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(items.size) { index ->
                val isSelected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(if (isSelected) 20.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) CinemaRed else TextGray.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
private fun HomeMediaCarousel(
    title: String,
    items: List<MediaItem>,
    onSeeAllClick: () -> Unit,
    onMediaClick: (Int, MediaType) -> Unit
) {
    Column(modifier = Modifier.padding(top = 22.dp)) {
        SectionHeader(
            title = title,
            onSeeAllClick = onSeeAllClick
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(items, key = { "${it.mediaType.routeValue}_${it.id}" }) { item ->
                PosterCard(
                    item = item,
                    onClick = { onMediaClick(item.id, item.mediaType) },
                    modifier = Modifier.width(126.dp)
                )
            }
        }
    }
}
