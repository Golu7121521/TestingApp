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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.cineverse.movies.data.model.CastMemberDto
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
fun MovieDetailsScreen(
    viewModel: MovieDetailsViewModel,
    onBackClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onWatchTrailerClick: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isFavorite by viewModel.isFavorite.collectAsStateWithLifecycle()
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
                val movie = full.details
                val director = full.credits.crew
                    .firstOrNull { it.job.equals("Director", ignoreCase = true) }
                    ?.name

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    // Backdrop + Poster Header
                    item(key = "header") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp)
                        ) {
                            val backdrop = TmdbConfig.backdropUrl(movie.backdropPath ?: movie.posterPath)
                            if (backdrop != null) {
                                SubcomposeAsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(backdrop)
                                        .crossfade(350)
                                        .build(),
                                    contentDescription = movie.title,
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
                                val posterUrl = TmdbConfig.posterUrl(movie.posterPath)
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
                                            contentDescription = movie.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = movie.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = CineTextPrimary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!movie.tagline.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = movie.tagline,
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
                                                text = "${TmdbConfig.formatRating(movie.voteAverage)}/10",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = CineTextPrimary
                                            )
                                        }
                                        Text(
                                            text = movie.releaseDate?.take(4).orEmpty().ifBlank { "TBA" },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CineTextSecondary
                                        )
                                        Text(
                                            text = TmdbConfig.formatRuntime(movie.runtime),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CineTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Action Buttons: Watch Trailer, Favorites, Share
                    item(key = "actions") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onWatchTrailerClick(movie.title) },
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
                                        appendLine("Check out \"${movie.title}\" on CineVerse!")
                                        appendLine("TMDB Rating: ${TmdbConfig.formatRating(movie.voteAverage)}/10")
                                        append("https://www.themoviedb.org/movie/${movie.id}")
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, movie.title)
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share Movie"))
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
                                    contentDescription = "Share movie",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Genres
                    if (movie.genres.isNotEmpty()) {
                        item(key = "genres") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(movie.genres, key = { it.id }) { genre ->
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
                    item(key = "overview") {
                        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = "Overview",
                                style = MaterialTheme.typography.titleLarge,
                                color = CineTextPrimary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = movie.overview?.takeIf { it.isNotBlank() }
                                    ?: "No overview is currently available for this movie.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = CineTextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.height(20.dp))
                    }

                    // Info Metadata Card (Release Date, Runtime, Original Language, Director, Production Companies)
                    item(key = "metadata") {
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
                            MetadataRow("Release Date", movie.releaseDate?.ifBlank { "TBA" } ?: "TBA")
                            MetadataRow("Runtime", TmdbConfig.formatRuntime(movie.runtime))
                            MetadataRow("Original Language", TmdbConfig.formatLanguage(movie.originalLanguage))
                            if (!director.isNullOrBlank()) {
                                MetadataRow("Director", director)
                            }
                            if (movie.productionCompanies.isNotEmpty()) {
                                MetadataRow(
                                    "Production",
                                    movie.productionCompanies.joinToString(", ") { it.name }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }

                    // Cast Carousel
                    if (full.credits.cast.isNotEmpty()) {
                        item(key = "cast") {
                            CastSection(cast = full.credits.cast.take(18))
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    // Similar Movies
                    if (full.similar.isNotEmpty()) {
                        item(key = "similar") {
                            MediaCarouselSection(
                                title = "Similar Movies",
                                items = full.similar.map { it.toMediaCardItem() },
                                onItemClick = { onMovieClick(it.id) }
                            )
                            Spacer(modifier = Modifier.height(24.dp))
                        }
                    }

                    // Recommended Movies
                    if (full.recommended.isNotEmpty()) {
                        item(key = "recommended") {
                            MediaCarouselSection(
                                title = "Recommended Movies",
                                items = full.recommended.map { it.toMediaCardItem() },
                                onItemClick = { onMovieClick(it.id) }
                            )
                        }
                    }
                }
            }
        }

        // Floating Back Button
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
internal fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = CineTextMuted,
            modifier = Modifier.width(136.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = CineTextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun CastSection(cast: List<CastMemberDto>) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Top Cast",
            style = MaterialTheme.typography.titleLarge,
            color = CineTextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(cast, key = { "${it.id}_${it.order}" }) { member ->
                Column(
                    modifier = Modifier.width(96.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(CineCard)
                            .border(1.dp, CineBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val url = TmdbConfig.profileUrl(member.profilePath)
                        if (url != null) {
                            SubcomposeAsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(url)
                                    .crossfade(250)
                                    .build(),
                                contentDescription = member.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                error = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = CineTextMuted,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = CineTextMuted,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.labelLarge,
                        color = CineTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!member.character.isNullOrBlank()) {
                        Text(
                            text = member.character,
                            style = MaterialTheme.typography.labelSmall,
                            color = CineTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
