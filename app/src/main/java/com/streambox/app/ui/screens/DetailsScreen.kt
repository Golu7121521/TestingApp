package com.streambox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.ApiConfig
import com.streambox.app.data.Details
import com.streambox.app.data.Episode
import com.streambox.app.data.UserData
import com.streambox.app.ui.Loader
import com.streambox.app.ui.SourceRequest
import com.streambox.app.ui.friendlyError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun DetailsScreen(
    app: StreamBoxApp,
    data: UserData,
    type: String,
    id: Int,
    onBack: () -> Unit,
    onWatch: (SourceRequest) -> Unit
) {
    Box(Modifier.fillMaxSize()) {
        Loader(key = "$type:$id", block = { app.tmdb.details(type, id) }) { details ->
            Content(app, data, type, details, onWatch)
        }
        FilledTonalIconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
    }
}

@Composable
private fun Content(
    app: StreamBoxApp,
    data: UserData,
    type: String,
    details: Details,
    onWatch: (SourceRequest) -> Unit
) {
    val media = details.toMedia(type)
    // Addons usually identify titles by IMDb id; the TMDB id is the fallback.
    val ids = listOfNotNull(details.externalIds?.imdbId?.takeIf { it.isNotBlank() }, "tmdb:${details.id}")
    val seasons = details.seasons.filter { it.episodeCount > 0 }
    var season by rememberSaveable {
        mutableIntStateOf(seasons.firstOrNull { it.number > 0 }?.number ?: seasons.firstOrNull()?.number ?: 1)
    }
    var episodes by remember { mutableStateOf<List<Episode>?>(null) }
    var episodeError by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    if (type == "tv" && seasons.isNotEmpty()) {
        LaunchedEffect(season, attempt) {
            episodes = null
            episodeError = null
            try {
                episodes = app.tmdb.season(details.id, season).episodes
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                episodeError = friendlyError(e)
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            AsyncImage(
                model = ApiConfig.backdrop(details.backdropPath),
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(media.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                val facts = listOfNotNull(
                    media.year.takeIf { it.isNotBlank() },
                    details.runtime?.takeIf { it > 0 }?.let { "$it min" },
                    media.rating.takeIf { it > 0 }?.let { "★ " + String.format(Locale.US, "%.1f", it) },
                    details.genres.joinToString { it.name }.takeIf { it.isNotBlank() }
                )
                Text(facts.joinToString("  •  "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (type == "movie") {
                        Button(onClick = {
                            onWatch(SourceRequest(media, media.title, media.key, "movie", ids))
                        }) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Text("Watch")
                        }
                    }
                    val saved = data.watchlist.any { it.key == media.key }
                    IconButton(onClick = { app.scope.launch { app.store.toggleWatchlist(media) } }) {
                        Icon(
                            if (saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (saved) "Remove from watchlist" else "Add to watchlist"
                        )
                    }
                    val liked = data.favorites.any { it.key == media.key }
                    IconButton(onClick = { app.scope.launch { app.store.toggleFavorite(media) } }) {
                        Icon(
                            if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (liked) "Remove from favorites" else "Add to favorites"
                        )
                    }
                }
                details.tagline?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.titleSmall)
                }
                Text(media.overview.ifBlank { "No description available." })
            }
        }
        if (type == "tv" && seasons.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(seasons, key = { it.number }) {
                        FilterChip(selected = it.number == season, onClick = { season = it.number }, label = { Text(it.name) })
                    }
                }
            }
            val problem = episodeError
            val list = episodes
            when {
                problem != null -> item {
                    Column(Modifier.padding(16.dp)) {
                        Text(problem)
                        TextButton(onClick = { attempt++ }) { Text("Retry") }
                    }
                }
                list == null -> item { CircularProgressIndicator(Modifier.padding(24.dp)) }
                else -> items(list, key = { it.id }) { episode ->
                    EpisodeRow(episode) {
                        val code = "S$season E${episode.number}"
                        onWatch(
                            SourceRequest(
                                media = media,
                                label = "${media.title} $code",
                                videoKey = "${media.key}:$season:${episode.number}",
                                type = "series",
                                ids = ids.map { "$it:$season:${episode.number}" }
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AsyncImage(
            model = ApiConfig.still(episode.stillPath),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.width(120.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Column(Modifier.weight(1f)) {
            Text("${episode.number}. ${episode.name}", fontWeight = FontWeight.SemiBold)
            Text(
                episode.overview.orEmpty(),
                maxLines = 3,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
