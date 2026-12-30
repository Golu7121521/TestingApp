package com.stremio.client.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.stremio.client.data.model.MetaPreview
import com.stremio.client.ui.components.EmptyState
import com.stremio.client.ui.components.History
import com.stremio.client.ui.components.Loader
import com.stremio.client.ui.components.PosterCard
import com.stremio.client.ui.components.SectionHeader
import com.stremio.client.ui.viewmodel.MainViewModel

@Composable
fun SearchScreen(
    viewModel: MainViewModel,
    onMetaClick: (addonBaseUrl: String, type: String, id: String) -> Unit
) {
    val state by viewModel.homeState.collectAsState()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var refreshKey by remember { mutableIntStateOf(0) }
    val recentSearches = remember(refreshKey, state.searchedQuery) {
        History.readStrings(context, "search_queries")
    }
    val recentlyViewed = remember(refreshKey) {
        History.read(context, "viewed")
    }

    fun triggerSearch(raw: String) {
        val q = raw.trim()
        if (q.isBlank()) return
        History.addString(context, "search_queries", q)
        refreshKey++
        viewModel.updateSearchQuery(q)
        focusManager.clearFocus()
        viewModel.performSearch()
    }

    BackHandler(enabled = state.searchQuery.isNotEmpty()) {
        viewModel.updateSearchQuery("")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        // Header + Search Box
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = "Discover",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = state.searchQuery,
                onValueChange = viewModel::updateSearchQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .border(
                        width = 1.dp,
                        color = if (state.searchQuery.isNotEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        else Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(18.dp)
                    ),
                placeholder = { Text("Search movies, web series, actors...") },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        Icons.Default.Search,
                        contentDescription = "Search",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { triggerSearch(state.searchQuery) }),
                shape = RoundedCornerShape(18.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
        }

        val query = state.searchQuery.trim()
        when {
            state.isSearching -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Loader() }
            }

            query.isNotEmpty() && state.searchResults.isNotEmpty() -> {
                UpgradedSearchResults(
                    results = state.searchResults,
                    onOpen = { base, type, meta ->
                        History.add(context, "viewed", listOf(base, type, meta.id, meta.name, meta.poster.orEmpty()))
                        refreshKey++
                        onMetaClick(base, type, meta.id)
                    }
                )
            }

            query.isNotEmpty() && query == state.searchedQuery -> {
                EmptyState("No results found", "Nothing matched \"$query\". Try another title or keyword.")
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(22.dp)
                ) {
                    // Quick Explore Topics
                    item(key = "quick_topics") {
                        Column {
                            SectionHeader("Explore Genres & Trends", Modifier.padding(horizontal = 16.dp))
                            Spacer(Modifier.height(10.dp))
                            val suggestions = listOf("Hindi", "Action", "Thriller", "Sci-Fi", "Marvel", "Anime", "South", "Comedy")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(suggestions) { topic ->
                                    AssistChip(
                                        onClick = { triggerSearch(topic) },
                                        label = { Text(topic, fontWeight = FontWeight.Medium) },
                                        shape = CircleShape,
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            labelColor = MaterialTheme.colorScheme.onSurface
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Recent Searches
                    if (recentSearches.isNotEmpty()) {
                        item(key = "recent_searches") {
                            Column(Modifier.padding(horizontal = 16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SectionHeader("Recent Searches")
                                    TextButton(onClick = {
                                        History.clear(context, "search_queries")
                                        refreshKey++
                                    }) {
                                        Text("Clear all")
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    recentSearches.forEach { term ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .clickable { triggerSearch(term) }
                                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.History,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Text(
                                                text = term,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    History.removeString(context, "search_queries", term)
                                                    refreshKey++
                                                },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Remove",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Recently Viewed
                    if (recentlyViewed.isNotEmpty()) {
                        item(key = "recently_viewed") {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    SectionHeader("Recently Viewed")
                                    TextButton(onClick = {
                                        History.clear(context, "viewed")
                                        refreshKey++
                                    }) {
                                        Text("Clear")
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(recentlyViewed) { e ->
                                        PosterCard(
                                            name = e[3],
                                            poster = e[4],
                                            year = if (e[1] == "series") "Series" else "Movie",
                                            rating = null,
                                            modifier = Modifier.width(114.dp)
                                        ) {
                                            onMetaClick(e[0], e[1], e[2])
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (recentSearches.isEmpty() && recentlyViewed.isEmpty()) {
                        item(key = "search_hint") {
                            EmptyState(
                                title = "Find your next watch",
                                subtitle = "Search any movie or web series above. Your recent searches and viewed titles will appear here."
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UpgradedSearchResults(
    results: List<Pair<String, MetaPreview>>,
    onOpen: (String, String, MetaPreview) -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    val movieCount = results.count { it.second.type == "movie" }
    val seriesCount = results.count { it.second.type == "series" }
    val shown = results.filter {
        when (filter) {
            "Movies" -> it.second.type == "movie"
            "Series" -> it.second.type == "series"
            else -> true
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                "All" to "All (${results.size})",
                "Movies" to "Movies ($movieCount)",
                "Series" to "Series ($seriesCount)"
            )
            tabs.forEach { (key, label) ->
                val selected = filter == key
                FilterChip(
                    selected = selected,
                    onClick = { filter = key },
                    label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(top = 8.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(shown) { (base, m) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(18.dp))
                        .clickable { onOpen(base, m.type, m) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 72.dp, height = 104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        if (m.poster.isNullOrBlank()) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                        } else {
                            AsyncImage(
                                model = m.poster,
                                contentDescription = m.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 14.dp, end = 6.dp)
                    ) {
                        Text(
                            text = m.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (m.type == "series") "SERIES" else "MOVIE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                            if (m.displayYear.isNotBlank()) {
                                Text(
                                    text = m.displayYear,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!m.imdbRating.isNullOrBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = m.imdbRating,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        if (!m.description.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = m.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
