package com.streambox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.ApiConfig
import com.streambox.app.data.Media
import com.streambox.app.data.Progress
import com.streambox.app.ui.Loader
import com.streambox.app.ui.Poster
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

private data class HomeRow(val title: String, val items: List<Media>)

@Composable
fun HomeScreen(app: StreamBoxApp, history: List<Progress>, open: (Media) -> Unit, play: (Progress) -> Unit) {
    Loader(key = app.apiKey(), block = {
        coroutineScope {
            val trendingMovies = async { app.tmdb.trending("movie").results.map { it.toMedia("movie") } }
            val trendingShows = async { app.tmdb.trending("tv").results.map { it.toMedia("tv") } }
            val movies = async { app.tmdb.popular("movie").results.map { it.toMedia("movie") } }
            val shows = async { app.tmdb.popular("tv").results.map { it.toMedia("tv") } }
            listOf(
                HomeRow("Trending movies", trendingMovies.await()),
                HomeRow("Trending TV shows", trendingShows.await()),
                HomeRow("Popular movies", movies.await()),
                HomeRow("Popular TV shows", shows.await())
            )
        }
    }) { rows ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            rows.firstOrNull()?.items?.firstOrNull()?.let { featured ->
                item { Hero(featured, open) }
            }
            if (history.isNotEmpty()) {
                item {
                    Heading("Continue watching")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history, key = { it.videoKey }) { entry ->
                            AssistChip(onClick = { play(entry) }, label = { Text(entry.label) })
                        }
                    }
                }
            }
            items(rows, key = { it.title }) { row ->
                Heading(row.title)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(row.items, key = { it.key }) { Poster(it, Modifier.width(112.dp), open) }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
private fun Hero(media: Media, open: (Media) -> Unit) {
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clickable { open(media) }) {
        AsyncImage(
            model = ApiConfig.backdrop(media.backdropPath),
            contentDescription = media.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.background))
            )
        )
        Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
            Text(media.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Trending now  •  ${media.year}", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
