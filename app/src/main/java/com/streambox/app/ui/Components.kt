package com.streambox.app.ui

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.streambox.app.data.ApiConfig
import com.streambox.app.data.Media
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val message: String) : Load<Nothing>
}

fun friendlyError(error: Throwable): String = when (error) {
    is HttpException -> when (error.code()) {
        401 -> "TMDB rejected the API key. Check it in Settings."
        404 -> "This title was not found."
        429 -> "Too many requests. Wait a moment and try again."
        else -> "TMDB error ${error.code()}."
    }
    is IOException -> "Network problem. Check your connection and try again."
    else -> error.message ?: "Something went wrong."
}

/** Loads [block] whenever [key] changes and shows loading, error with retry, or the content. */
@Composable
fun <T> Loader(
    key: Any?,
    modifier: Modifier = Modifier,
    block: suspend () -> T,
    content: @Composable (T) -> Unit
) {
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(key) { mutableStateOf<Load<T>>(Load.Loading) }
    LaunchedEffect(key, attempt) {
        if (state !is Load.Ready) {
            state = Load.Loading
            state = try {
                Load.Ready(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Load.Failed(friendlyError(e))
            }
        }
    }
    when (val current = state) {
        is Load.Loading -> Box(modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        is Load.Failed -> Message(current.message, modifier, "Retry") { attempt++ }
        is Load.Ready -> content(current.value)
    }
}

@Composable
fun Message(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) Button(onClick = onAction, modifier = Modifier.padding(top = 16.dp)) { Text(action) }
    }
}

@Composable
fun Poster(media: Media, modifier: Modifier = Modifier, onClick: (Media) -> Unit) {
    Column(modifier.clickable { onClick(media) }) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            Alignment.Center
        ) {
            Text(media.title, Modifier.padding(8.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium)
            AsyncImage(
                model = ApiConfig.poster(media.posterPath),
                contentDescription = media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Text(
            media.title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
fun PosterGrid(
    items: List<Media>,
    onClick: (Media) -> Unit,
    modifier: Modifier = Modifier,
    onLoadMore: (() -> Unit)? = null
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(104.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.key }) { Poster(it, onClick = onClick) }
        if (onLoadMore != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TextButton(onClick = onLoadMore) { Text("Load more") }
            }
        }
    }
}
