package com.cinestream.app.ui.home

import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.cinestream.app.data.model.*
import com.cinestream.app.ui.components.*
import com.cinestream.app.ui.theme.CineColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDetail: (type: String, id: String, addonUrl: String?) -> Unit,
    onOpenCatalogBrowse: (addonUrl: String, type: String, catalogId: String, title: String, genre: String?) -> Unit,
    onResumeHistory: (WatchHistoryItem) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filter by remember { mutableIntStateOf(0) }
    val type = listOf(null, "movie", "series")[filter]
    val rows = state.catalogRows.filter { type == null || it.catalog.type == type }
    val hero: List<MetaSummary> = if (type == null) state.heroItems else rows.firstOrNull()?.items.orEmpty().take(6)

    PullToRefreshBox(state.isRefreshing, viewModel::refresh, Modifier.fillMaxSize()) {
        if (state.catalogRows.isEmpty()) {
            if (state.isLoading) CircularProgressIndicator(Modifier.align(Alignment.Center))
            else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.error ?: "No catalogs available", Modifier.padding(24.dp), color = CineColors.TextSecondary)
                Button(viewModel::refresh) { Text("Retry") }
            }
            return@PullToRefreshBox
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item(key = "header") {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFF3D2A04), CineColors.ObsidianBg)))
                        .statusBarsPadding()
                ) {
                    ScreenTitle("CineStream")
                    Pills(listOf("All", "Movies", "Series"), filter) { filter = it }
                    Spacer(Modifier.height(18.dp))
                    if (hero.isNotEmpty()) key(filter) {
                        val pager = rememberPagerState { hero.size }
                        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 40.dp), pageSpacing = 14.dp) { page ->
                            val item = hero[page]
                            val saved = "${item.type}:${item.id}" in state.watchlistIds
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(0.68f).clip(RoundedCornerShape(24.dp))
                                    .clickable { onOpenDetail(item.type, item.id, null) }
                            ) {
                                Art(item.poster ?: item.background, Modifier.fillMaxSize(), 24)
                                Column(
                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.95f))))
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Spacer(Modifier.height(48.dp))
                                    Text(item.displayGenres.take(3).joinToString(", "), color = Color.White, fontSize = 13.sp)
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button({ onOpenDetail(item.type, item.id, null) }, Modifier.weight(1f)) {
                                            Icon(Icons.Rounded.PlayArrow, null)
                                            Text("Watch")
                                        }
                                        FilledTonalButton({ viewModel.toggleWatchlist(item) }, Modifier.weight(1f)) {
                                            Icon(if (saved) Icons.Rounded.Check else Icons.Rounded.Add, null)
                                            Text("My List")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (state.continueWatching.isNotEmpty()) item(key = "continue") {
                Heading("Continue watching")
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.continueWatching, key = { it.key }) { h ->
                        Column(Modifier.width(230.dp).clickable { onResumeHistory(h) }) {
                            Box {
                                Art(h.background ?: h.poster, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                                Icon(Icons.Rounded.PlayCircle, "Resume", Modifier.align(Alignment.Center).size(46.dp), Color.White)
                                LinearProgressIndicator(
                                    progress = { h.progressFraction },
                                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(8.dp)
                                )
                            }
                            Text(h.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold, color = CineColors.TextPrimary)
                            Text(
                                listOfNotNull(h.season?.let { "S$it E${h.episode}" }, h.remainingLabel).joinToString(", "),
                                fontSize = 11.sp, color = CineColors.TextMuted
                            )
                        }
                    }
                }
            }
            itemsIndexed(rows, key = { _, r -> r.key }) { index, row ->
                Heading(row.title, "See all") {
                    onOpenCatalogBrowse(row.addon.manifestUrl, row.catalog.type, row.catalog.id, row.title, row.defaultGenre)
                }
                val ranked = index == 0
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(if (ranked) row.items.take(10) else row.items, key = { _, m -> m.id }) { i, media ->
                        Row(
                            Modifier.clickable { onOpenDetail(media.type, media.id, row.addon.manifestUrl) },
                            verticalAlignment = Alignment.Bottom
                        ) {
                            if (ranked) Text("${i + 1}", fontSize = 72.sp, fontWeight = FontWeight.Black, color = CineColors.Accent)
                            Art(media.poster, Modifier.width(118.dp).aspectRatio(2f / 3f))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
