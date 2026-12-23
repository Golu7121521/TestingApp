package com.streambox.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.streambox.app.StreamBoxApp
import com.streambox.app.data.Media
import com.streambox.app.ui.Loader
import com.streambox.app.ui.Message
import com.streambox.app.ui.PosterGrid
import com.streambox.app.ui.friendlyError
import kotlinx.coroutines.CancellationException

@Composable
fun BrowseScreen(app: StreamBoxApp, open: (Media) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val type = if (tab == 0) "movie" else "tv"
    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Movies", "TV shows").forEachIndexed { index, title ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
            }
        }
        Loader(key = type, block = { app.tmdb.genres(type).genres }) { genres ->
            var chosen by rememberSaveable(type) { mutableIntStateOf(genres.firstOrNull()?.id ?: 0) }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(genres, key = { it.id }) { genre ->
                    FilterChip(selected = genre.id == chosen, onClick = { chosen = genre.id }, label = { Text(genre.name) })
                }
            }
            GenreResults(app, type, chosen, open)
        }
    }
}

@Composable
private fun GenreResults(app: StreamBoxApp, type: String, genre: Int, open: (Media) -> Unit) {
    var page by remember(type, genre) { mutableIntStateOf(1) }
    var items by remember(type, genre) { mutableStateOf<List<Media>>(emptyList()) }
    var totalPages by remember(type, genre) { mutableIntStateOf(1) }
    var error by remember(type, genre) { mutableStateOf<String?>(null) }
    var attempt by remember(type, genre) { mutableIntStateOf(0) }

    LaunchedEffect(type, genre, page, attempt) {
        error = null
        try {
            val result = app.tmdb.discover(type, genre, page)
            items = (items + result.results.map { it.toMedia(type) }).distinctBy { it.key }
            totalPages = result.totalPages.coerceAtMost(500)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = friendlyError(e)
        }
    }

    val problem = error
    when {
        problem != null -> Message(problem, action = "Retry") { attempt++ }
        items.isEmpty() -> Message("Loading…")
        else -> PosterGrid(items, open, onLoadMore = if (page < totalPages) ({ page++ }) else null)
    }
}
