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
                Column(Modifier.fillMaxWidth().statusBarsPadding()) {
                    ScreenTitle("CineStream")
                    Pills(listOf("For you", "Movies", "Series"), filter) { filter = it }
                    Spacer(Modifier.height(12.dp))
                    if (hero.isNotEmpty()) key(filter) {
                        val pager = rememberPagerState { hero.size }
                        LaunchedEffect(pager.currentPage, hero.size) {
                            kotlinx.coroutines.delay(5000)
                            if (hero.size > 1) pager.animateScrollToPage((pager.currentPage + 1) % hero.size)
                        }
                        HorizontalPager(pager, contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 10.dp) { page ->
                            val item = hero[page]
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(16f / 11f).clip(RoundedCornerShape(14.dp))
                                    .clickable { onOpenDetail(item.type, item.id, null) }
                            ) {
                                Art(item.background ?: item.poster, Modifier.fillMaxSize(), 14)
                                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                                    0.35f to Color.Transparent, 1f to Color.Black.copy(0.95f)
                                )))
                                Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(item.name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black,
                                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.displayGenres.take(2).joinToString(", "), color = CineColors.TextSecondary,
                                            fontSize = 12.sp, maxLines = 1)
                                    }
                                    FilledIconButton({ viewModel.toggleWatchlist(item) }, Modifier.size(44.dp),
                                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = CineColors.SurfaceHighlight)) {
                                        Icon(if ("${item.type}:${item.id}" in state.watchlistIds) Icons.Rounded.Check else Icons.Rounded.Add,
                                            "My List", tint = Color.White)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    FilledIconButton({ onOpenDetail(item.type, item.id, null) }, Modifier.size(44.dp)) {
                                        Icon(Icons.Rounded.PlayArrow, "Watch")
                                    }
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.Center) {
                            repeat(hero.size) { i ->
                                Box(Modifier.padding(horizontal = 3.dp).size(if (i == pager.currentPage) 18.dp else 6.dp, 6.dp)
                                    .clip(CircleShape).background(if (i == pager.currentPage) CineColors.Accent else CineColors.SurfaceHighlight))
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
