package com.cineverse.movies.ui.screens.home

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cineverse.movies.data.model.MovieDto
import com.cineverse.movies.data.remote.TmdbConfig
import com.cineverse.movies.data.repository.ResultState
import com.cineverse.movies.ui.components.CineVerseLogo
import com.cineverse.movies.ui.components.ErrorStateView
import com.cineverse.movies.ui.components.HomeLoadingShimmer
import com.cineverse.movies.ui.components.MediaCarouselSection
import com.cineverse.movies.ui.components.shimmerBrush
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineBorder
import com.cineverse.movies.ui.theme.CineCard
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineGold
import com.cineverse.movies.ui.theme.CineTextPrimary
import com.cineverse.movies.ui.theme.CineTextSecondary

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    bottomBarPadding: Dp,
    onMovieClick: (Int) -> Unit,
    onTvClick: (Int) -> Unit,
    onWatchTrailerClick: (Int, String) -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBlack)
    ) {
        when (val current = state) {
            is ResultState.Loading -> {
                HomeLoadingShimmer(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomBarPadding)
                )
            }

            is ResultState.Error -> {
                ErrorStateView(
                    message = current.message,
                    onRetry = { viewModel.loadHomeFeed() },
                    modifier = Modifier.padding(bottom = bottomBarPadding)
                )
            }

            is ResultState.Success -> {
                val feed = current.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = bottomBarPadding + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    feed.featuredMovie?.let { featured ->
                        item(key = "hero_banner") {
                            FeaturedMovieHeroBanner(
                                movie = featured,
                                onMovieClick = { onMovieClick(featured.id) },
                                onWatchTrailerClick = {
                                    onWatchTrailerClick(featured.id, featured.title)
                                }
                            )
                        }
                    }

                    item(key = "trending_movies") {
                        MediaCarouselSection(
                            title = "Trending Movies",
                            items = feed.trendingMovies.map { it.toMediaCardItem() },
                            onItemClick = { onMovieClick(it.id) }
                        )
                    }

                    item(key = "popular_movies") {
                        MediaCarouselSection(
                            title = "Popular Movies",
                            items = feed.popularMovies.map { it.toMediaCardItem() },
                            onItemClick = { onMovieClick(it.id) }
                        )
                    }

                    item(key = "top_rated_movies") {
                        MediaCarouselSection(
                            title = "Top Rated Movies",
                            items = feed.topRatedMovies.map { it.toMediaCardItem() },
                            onItemClick = { onMovieClick(it.id) }
                        )
                    }

                    item(key = "upcoming_movies") {
                        MediaCarouselSection(
                            title = "Upcoming Movies",
                            items = feed.upcomingMovies.map { it.toMediaCardItem() },
                            onItemClick = { onMovieClick(it.id) }
                        )
                    }

                    item(key = "popular_tv") {
                        MediaCarouselSection(
                            title = "Popular TV Series",
                            items = feed.popularTvShows.map { it.toMediaCardItem() },
                            onItemClick = { onTvClick(it.id) }
                        )
                    }

                    item(key = "top_rated_tv") {
                        MediaCarouselSection(
                            title = "Top Rated TV Series",
                            items = feed.topRatedTvShows.map { it.toMediaCardItem() },
                            onItemClick = { onTvClick(it.id) }
                        )
                    }

                    item(key = "airing_today_tv") {
                        MediaCarouselSection(
                            title = "Airing Today TV Series",
                            items = feed.airingTodayTvShows.map { it.toMediaCardItem() },
                            onItemClick = { onTvClick(it.id) }
                        )
                    }
                }
            }
        }

        // Translucent floating top bar with Logo, Search, and Settings
        HomeTopHeader(
            onSearchClick = onSearchClick,
            onSettingsClick = onSettingsClick,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }
}

@Composable
private fun HomeTopHeader(
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        CineBlack.copy(alpha = 0.88f),
                        CineBlack.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        CineVerseLogo()

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(
                onClick = onSearchClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x88131419))
                    .border(0.75.dp, CineBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search",
                    tint = CineTextPrimary
                )
            }
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color(0x88131419))
                    .border(0.75.dp, CineBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = CineTextPrimary
                )
            }
        }
    }
}

@Composable
private fun FeaturedMovieHeroBanner(
    movie: MovieDto,
    onMovieClick: () -> Unit,
    onWatchTrailerClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(470.dp)
            .clickable(onClick = onMovieClick)
    ) {
        val backdropUrl = TmdbConfig.backdropUrl(movie.backdropPath ?: movie.posterPath)
        if (backdropUrl != null) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(backdropUrl)
                    .crossfade(400)
                    .build(),
                contentDescription = movie.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(modifier = Modifier.fillMaxSize().background(shimmerBrush()))
                },
                error = {
                    Box(modifier = Modifier.fillMaxSize().background(CineCard))
                }
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(CineCard))
        }

        // Cinematic bottom-to-top vignette gradient
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to CineBlack.copy(alpha = 0.45f),
                        0.38f to Color.Transparent,
                        0.72f to CineBlack.copy(alpha = 0.80f),
                        1.0f to CineBlack
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "FEATURED TRENDING",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = CineTextPrimary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(CineCrimson)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xBB131419))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = CineGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = TmdbConfig.formatRating(movie.voteAverage),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = CineTextPrimary
                    )
                }

                val year = movie.releaseDate?.take(4).orEmpty()
                if (year.isNotBlank()) {
                    Text(
                        text = year,
                        style = MaterialTheme.typography.labelMedium,
                        color = CineTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = movie.title,
                style = MaterialTheme.typography.displaySmall,
                color = CineTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (movie.overview.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = movie.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = CineTextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onWatchTrailerClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CineCrimson,
                        contentColor = CineTextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Watch Trailer",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onMovieClick,
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SolidColor(CineBorder)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0x991A1C24),
                        contentColor = CineTextPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Details",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
