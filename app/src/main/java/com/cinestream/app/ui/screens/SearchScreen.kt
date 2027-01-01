package com.cinestream.app.ui.screens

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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinestream.app.data.repository.CineStreamRepository
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.DownloadStatus
import com.cinestream.app.model.StremioCatalog
import com.cinestream.app.ui.components.EmptyState
import com.cinestream.app.ui.components.PosterCard
import com.cinestream.app.ui.theme.CineColors
import kotlinx.coroutines.delay

private data class GenreCardSpec(
    val name: String,
    val startColor: Color,
    val endColor: Color,
    val icon: ImageVector
)

private val BrowseGenres = listOf(
    GenreCardSpec("Action", Color(0xFFB91C1C), Color(0xFF450A0A), Icons.Rounded.LocalFireDepartment),
    GenreCardSpec("Sci-Fi", Color(0xFF0369A1), Color(0xFF082F49), Icons.Rounded.RocketLaunch),
    GenreCardSpec("Thriller", Color(0xFF6D28D9), Color(0xFF2E1065), Icons.Rounded.Bolt),
    GenreCardSpec("Comedy", Color(0xFFD97706), Color(0xFF451A03), Icons.Rounded.Mood),
    GenreCardSpec("Drama", Color(0xFF1D4ED8), Color(0xFF172554), Icons.Rounded.TheaterComedy),
    GenreCardSpec("Horror", Color(0xFF3F3F46), Color(0xFF09090B), Icons.Rounded.Psychology),
    GenreCardSpec("Animation", Color(0xFF0F766E), Color(0xFF042F2E), Icons.Rounded.AutoAwesome),
    GenreCardSpec("Romance", Color(0xFFBE185D), Color(0xFF500724), Icons.Rounded.Favorite),
    GenreCardSpec("Crime", Color(0xFF475569), Color(0xFF0F172A), Icons.Rounded.Gavel),
    GenreCardSpec("Documentary", Color(0xFF15803D), Color(0xFF052E16), Icons.Rounded.Public)
)

@Composable
fun SearchScreen(
    repository: CineStreamRepository,
    onOpenDetail: (type: String, id: String) -> Unit,
    onOpenGenreBrowse: (addonId: String, addonName: String, catalog: StremioCatalog, genre: String) -> Unit
) {
    val recentSearches by repository.recentSearches.collectAsState()
    val downloads by repository.downloads.collectAsState()
    val downloadedIds = remember(downloads) {
        downloads.filter { it.status == DownloadStatus.COMPLETED }.map { it.metaId }.toSet()
    }

    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("All") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<CatalogItem>>(emptyList()) }
    val focusManager = LocalFocusManager.current

    // 380ms debounced search
    LaunchedEffect(query, typeFilter) {
        val clean = query.trim()
        if (clean.length < 2) {
            results = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(380L)
        val filterParam = when (typeFilter) {
            "Movies" -> "movie"
            "Series" -> "series"
            else -> null
        }
        results = repository.searchCatalogs(clean, filterParam)
        isSearching = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineColors.ObsidianBg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Search", style = MaterialTheme.typography.headlineLarge)
        Text(
            text = "Explore movies, series & genres",
            style = MaterialTheme.typography.bodyMedium,
            color = CineColors.TextMuted
        )
        Spacer(Modifier.height(14.dp))

        // Rounded 16dp frosted search input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(CineColors.SurfaceElevated)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = CineColors.TextMuted)
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search movies, shows, actors...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = CineColors.TextMuted
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                    cursorBrush = SolidColor(CineColors.AccentBright),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            repository.addRecentSearch(query)
                            focusManager.clearFocus()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = CineColors.TextSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable { query = "" }
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Type filter pills + live result count
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Movies", "Series").forEach { tab ->
                    val active = tab == typeFilter
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) CineColors.Accent else CineColors.SurfaceElevated)
                            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(20.dp))
                            .clickable { typeFilter = tab }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = tab,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) Color.White else CineColors.TextSecondary
                        )
                    }
                }
            }

            if (query.trim().length >= 2 && !isSearching) {
                Text(
                    text = "${results.size} found",
                    style = MaterialTheme.typography.labelMedium,
                    color = CineColors.SkyAccent
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (query.trim().length < 2) {
            // Default Browse View
            if (recentSearches.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Searches", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        color = CineColors.CoralAccent,
                        modifier = Modifier.clickable { repository.clearRecentSearches() }
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(recentSearches) { item ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(CineColors.SurfaceElevated)
                                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(18.dp))
                                .clickable { query = item }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.History,
                                contentDescription = null,
                                tint = CineColors.TextMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(item, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            Text("Browse by Genre", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(10.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(BrowseGenres) { spec ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.linearGradient(listOf(spec.startColor, spec.endColor)))
                            .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                val pair = repository.primaryCatalogAndAddon()
                                if (pair != null) {
                                    onOpenGenreBrowse(pair.first.id, pair.first.name, pair.second, spec.name)
                                } else {
                                    query = spec.name
                                }
                            }
                            .padding(14.dp)
                    ) {
                        Icon(
                            imageVector = spec.icon,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(62.dp)
                                .align(Alignment.BottomEnd)
                                .offset(x = 8.dp, y = 8.dp)
                        )
                        Text(
                            text = spec.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.align(Alignment.BottomStart)
                        )
                    }
                }
            }
        } else if (isSearching) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CineColors.AccentBright)
            }
        } else if (results.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = "No Matches Found",
                    subtitle = "Try a different title, keyword, or switch the Movies/Series filter."
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(106.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(results, key = { "${it.type}_${it.id}" }) { item ->
                    PosterCard(
                        item = item,
                        isDownloaded = item.id in downloadedIds,
                        showTypeBadge = true,
                        width = null,
                        onClick = {
                            repository.addRecentSearch(query)
                            onOpenDetail(item.type, item.id)
                        }
                    )
                }
            }
        }
    }
}
