package com.cinestream.app.ui.detail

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
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.cinestream.app.data.download.DownloadMeta
import com.cinestream.app.data.download.Downloads

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(viewModel: DetailViewModel, onBack: () -> Unit, onLaunchPlayer: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var seasonMenu by remember { mutableStateOf(false) }
    val detail = state.detail

    Box(Modifier.fillMaxSize().background(CineColors.ObsidianBg)) {
        if (detail == null) {
            if (state.isLoading) CircularProgressIndicator(Modifier.align(Alignment.Center))
            else Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.error ?: "Title not found.", Modifier.padding(24.dp), color = CineColors.TextPrimary)
                Button(viewModel::loadMeta) { Text("Retry") }
            }
        } else {
            val series = state.availableSeasons.isNotEmpty()
            val hist = state.latestSeriesHistory
            val playLabel = when {
                hist?.season != null -> "Resume S${hist.season} E${hist.episode}"
                hist != null && !hist.isCompleted -> "Resume"
                else -> "Play"
            }
            val trailer = detail.trailerStreams.firstOrNull()?.ytId
                ?: detail.trailers.firstOrNull()?.source?.takeIf { it.isNotBlank() }

            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
                item {
                    Box(Modifier.fillMaxWidth().height(440.dp)) {
                        Art(detail.background ?: detail.poster, Modifier.fillMaxSize(), 0)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            0f to Color.Black.copy(0.4f), 0.45f to Color.Transparent, 1f to CineColors.ObsidianBg
                        )))
                        Column(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!detail.logo.isNullOrBlank()) {
                                AsyncImage(detail.logo, detail.name, Modifier.fillMaxWidth(0.75f).height(90.dp))
                            } else {
                                Text(detail.name, fontSize = 32.sp, lineHeight = 36.sp, fontWeight = FontWeight.Black,
                                    textAlign = TextAlign.Center, color = Color.White)
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                detail.imdbRating?.takeIf { it.isNotBlank() && it != "0" }?.let {
                                    Text("IMDb $it", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = CineColors.GoldBadge)
                                }
                                Text(detail.displayYear, fontSize = 13.sp, color = CineColors.TextSecondary)
                                detail.runtime?.let { Text(it, fontSize = 13.sp, color = CineColors.TextSecondary) }
                            }
                            Text(detail.displayGenres.take(3).joinToString(", "), fontSize = 13.sp, color = CineColors.TextSecondary)
                        }
                    }
                }
                item {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(viewModel::findStreamsForMovieOrResume, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Text(playLabel, fontWeight = FontWeight.Bold)
                        }
                        // Downloading starts from the same source list as playback.
                        FilledTonalButton(viewModel::findStreamsForMovieOrResume, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Download, null)
                            Spacer(Modifier.width(6.dp))
                            Text(if (series) "Download episode" else "Download")
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            Action(if (state.isInLibrary) Icons.Rounded.Check else Icons.Rounded.Add, "My List", viewModel::toggleWatchlist)
                            if (trailer != null) Action(Icons.Rounded.Movie, "Trailer") {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$trailer")))
                                }
                            }
                            Action(Icons.Rounded.Share, "Share") {
                                context.startActivity(Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${detail.name} ${detail.displayYear}"),
                                    null
                                ))
                            }
                        }
                    }
                    if (series) Pills(listOf("Episodes", "About"), tab) { tab = it }
                }
                if (series && tab == 0) {
                    item {
                        Box(Modifier.padding(16.dp)) {
                            OutlinedButton({ seasonMenu = true }) {
                                Text(if (state.selectedSeason == 0) "Specials" else "Season ${state.selectedSeason}")
                                Icon(Icons.Rounded.ExpandMore, null)
                            }
                            DropdownMenu(seasonMenu, { seasonMenu = false }) {
                                state.availableSeasons.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(if (s == 0) "Specials" else "Season $s") },
                                        onClick = { viewModel.selectSeason(s); seasonMenu = false }
                                    )
                                }
                            }
                        }
                    }
                    items(state.episodesInSelectedSeason, key = { it.id }) { ep ->
                        val h = state.historyByKey["${detail.id}:${ep.season}:${ep.episodeNumber}"]
                        Column(Modifier.fillMaxWidth().clickable { viewModel.findStreamsForEpisode(ep) }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(132.dp).aspectRatio(16f / 9f)) {
                                    Art(ep.thumbnail, Modifier.fillMaxSize(), 10)
                                    if (h != null) LinearProgressIndicator(
                                        progress = { if (h.isCompleted) 1f else h.progressFraction },
                                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(6.dp)
                                    )
                                }
                                Text("${ep.episodeNumber}. ${ep.displayTitle}", Modifier.weight(1f).padding(horizontal = 12.dp),
                                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, color = CineColors.TextPrimary)
                                IconButton({ viewModel.findStreamsForEpisode(ep) }) { Icon(Icons.Rounded.Download, "Download or play") }
                            }
                            Text(ep.displayOverview, Modifier.padding(top = 6.dp), fontSize = 12.sp, maxLines = 2,
                                overflow = TextOverflow.Ellipsis, color = CineColors.TextMuted)
                        }
                    }
                } else item {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        detail.description?.let { Text(it, fontSize = 14.sp, lineHeight = 22.sp, color = CineColors.TextSecondary) }
                        if (detail.director.isNotEmpty()) Credit("Director", detail.director.joinToString(", "))
                        if (detail.cast.isNotEmpty()) Credit("Cast", detail.cast.take(10).joinToString(", "))
                        detail.country?.let { Credit("Country", it) }
                        detail.awards?.takeIf { it.isNotBlank() }?.let { Credit("Awards", it) }
                    }
                }
            }
        }
        IconButton(onBack, Modifier.statusBarsPadding().padding(12.dp).clip(CircleShape).background(Color.Black.copy(0.55f))) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
        }
    }

    if (state.showStreamSheet && detail != null) {
        var quality by remember { mutableIntStateOf(0) }
        val options = listOf("All", "4K", "1080p", "720p", "480p")
        val shown = state.discoveredStreams.withIndex()
            .filter { quality == 0 || options[quality] in it.value.normalizedQuality }
        ModalBottomSheet(viewModel::dismissStreamSheet, containerColor = CineColors.SurfaceDark) {
            Text(state.streamTargetTitle, Modifier.padding(horizontal = 16.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            val p = state.searchProgress
            Text(
                if (p.isFinished) "${state.discoveredStreams.size} sources found"
                else "Searching ${p.completedProviders} of ${p.totalProviders} providers",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), fontSize = 12.sp, color = CineColors.TextSecondary
            )
            if (!p.isFinished) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))
            Pills(options, quality) { quality = it }
            if (shown.isEmpty() && p.isFinished) {
                Text("No sources for this filter. Check your providers in Settings.", Modifier.padding(24.dp), color = CineColors.TextSecondary)
            }
            LazyColumn(Modifier.heightIn(max = 420.dp), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(shown) { (index, stream) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(CineColors.SurfaceElevated)
                            .clickable {
                                viewModel.preparePlayerPayload(index)?.let {
                                    viewModel.dismissStreamSheet()
                                    onLaunchPlayer(it)
                                }
                            }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stream.name.ifBlank { stream.providerName }, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            Text(
                                listOf(stream.normalizedQuality, stream.displayFormat, stream.language).filter { it.isNotBlank() }.joinToString(", "),
                                fontSize = 11.sp, color = CineColors.Accent
                            )
                        }
                        IconButton({
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(stream.url), "video/*"))
                            }
                        }) { Icon(Icons.Rounded.OpenInNew, "Open in external player") }
                        IconButton({
                            Downloads.enqueue(DownloadMeta(
                                metaId = detail.id, type = detail.type, name = detail.name, poster = detail.poster,
                                background = detail.background, year = detail.displayYear, season = state.targetSeason,
                                episode = state.targetEpisode, episodeTitle = state.targetEpisodeTitle,
                                quality = stream.normalizedQuality, provider = stream.providerName, stream = stream
                            ))
                            viewModel.dismissStreamSheet()
                        }) { Icon(Icons.Rounded.Download, "Download", tint = CineColors.Accent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Action(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(Modifier.clickable(onClick = onClick).padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = CineColors.TextPrimary)
        Text(label, fontSize = 12.sp, color = CineColors.TextSecondary)
    }
}

@Composable
private fun Credit(label: String, value: String) {
    Column {
        Text(label, fontSize = 12.sp, color = CineColors.TextMuted)
        Text(value, fontSize = 14.sp, color = CineColors.TextPrimary)
    }
}
