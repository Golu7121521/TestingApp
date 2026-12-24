package com.stremio.client.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocalMovies
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.stremio.client.ui.components.CinemaFilterPill
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.theme.BorderColor
import com.stremio.client.ui.theme.CardBackground
import com.stremio.client.ui.theme.ErrorRed
import com.stremio.client.ui.theme.MainBackground
import com.stremio.client.ui.theme.PrimaryAccent
import com.stremio.client.ui.theme.PrimaryText
import com.stremio.client.ui.theme.SecondaryAccent
import com.stremio.client.ui.theme.SecondaryBackground
import com.stremio.client.ui.theme.SecondaryText
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun LibraryScreen(
    viewModel: MainViewModel,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit,
    onBrowseClick: () -> Unit
) {
    val saved by viewModel.library.collectAsState()
    var activeFilter by rememberSaveable { mutableStateOf("All") }
    var isGridView by rememberSaveable { mutableStateOf(true) }

    val filters = listOf("All", "Movies", "Series")
    val filtered = remember(saved, activeFilter) {
        when (activeFilter) {
            "Movies" -> saved.filter { it.getOrNull(1).equals("movie", ignoreCase = true) }
            "Series" -> saved.filter { it.getOrNull(1).equals("series", ignoreCase = true) }
            else -> saved
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MainBackground)
            .statusBarsPadding()
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Watchlist",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PrimaryText
                )
                Text(
                    text = if (saved.size == 1) "1 saved title" else "${saved.size} saved titles",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryText
                )
            }

            if (saved.isNotEmpty()) {
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SecondaryBackground)
                        .border(1.dp, BorderColor, CircleShape)
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                        contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                        tint = PrimaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Watchlist filter pills (All / Movies / Series)
        if (saved.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                items(filters) { label ->
                    CinemaFilterPill(
                        label = label,
                        selected = activeFilter == label,
                        onClick = { activeFilter = label }
                    )
                }
            }
        }

        when {
            saved.isEmpty() -> {
                EmptyState(
                    title = "Your watchlist is empty",
                    subtitle = "Save movies and series you want to watch later by tapping the Watchlist button on any title.",
                    icon = Icons.Default.BookmarkBorder,
                    actionLabel = "Explore Movies",
                    onAction = onBrowseClick
                )
            }

            filtered.isEmpty() -> {
                EmptyState(
                    title = "No $activeFilter saved",
                    subtitle = "You haven't added any ${activeFilter.lowercase()} to your watchlist yet.",
                    icon = Icons.Default.Bookmark,
                    actionLabel = "Show All",
                    onAction = { activeFilter = "All" }
                )
            }

            isGridView -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 112.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(
                        items = filtered,
                        key = { it[2] }
                    ) { entry ->
                        Box {
                            PosterCard(
                                name = entry[3],
                                poster = entry[4],
                                year = entry[1].replaceFirstChar { it.uppercase() },
                                rating = null
                            ) {
                                onMetaClick(entry[0], entry[1], entry[2])
                            }
                            // Quick remove bookmark button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MainBackground.copy(alpha = 0.82f))
                                    .border(1.dp, BorderColor, CircleShape)
                                    .clickable { viewModel.toggleLibrary(entry) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bookmark,
                                    contentDescription = "Remove from watchlist",
                                    tint = SecondaryAccent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filtered,
                        key = { "list_${it[2]}" }
                    ) { entry ->
                        LibraryListRow(
                            entry = entry,
                            onClick = { onMetaClick(entry[0], entry[1], entry[2]) },
                            onRemove = { viewModel.toggleLibrary(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryListRow(
    entry: List<String>,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground)
            .border(1.dp, BorderColor, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(SecondaryBackground)
                .border(1.dp, BorderColor, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.LocalMovies,
                contentDescription = null,
                tint = SecondaryText.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
            if (entry[4].isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(entry[4])
                        .crossfade(250)
                        .build(),
                    contentDescription = entry[3],
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry[3],
                style = MaterialTheme.typography.titleMedium,
                color = PrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(PrimaryAccent.copy(alpha = 0.16f))
                    .border(1.dp, PrimaryAccent.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = entry[1].replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall,
                    color = SecondaryAccent
                )
            }
        }

        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Remove from watchlist",
                tint = SecondaryText
            )
        }
    }
}
