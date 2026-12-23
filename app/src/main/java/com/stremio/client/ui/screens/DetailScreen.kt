package com.stremio.client.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.stremio.client.data.download.VideoDownloader
import com.stremio.client.data.model.StreamSource
import com.stremio.client.ui.viewmodel.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    addonBaseUrl: String,
    type: String,
    metaId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onPlayStream: (streamUrl: String, title: String, fileIdx: Int?, headers: Map<String, String>) -> Unit
) {
    val state by viewModel.detailState.collectAsState()
    val streamingServerUrl by viewModel.streamingServerUrl.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(addonBaseUrl, type, metaId) {
        viewModel.loadDetail(addonBaseUrl, type, metaId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.meta?.name ?: "Details",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (state.isLoadingMeta) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val meta = state.meta
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (meta != null) {
                item {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = meta.poster,
                            contentDescription = meta.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(120.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = meta.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            val subtitle = listOfNotNull(
                                meta.displayYear.takeIf { it.isNotBlank() },
                                meta.runtime?.takeIf { it.isNotBlank() },
                                meta.imdbRating?.takeIf { it.isNotBlank() }?.let { "IMDb $it" }
                            ).joinToString(" • ")
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                            if (meta.genres.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = meta.genres.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!meta.description.isNullOrBlank()) {
                    item {
                        Text(
                            text = "Synopsis",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = meta.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (meta.videos.isNotEmpty()) {
                    item {
                        Text(
                            text = "Episodes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(meta.videos) { video ->
                                val label = if (video.season != null && video.episode != null) {
                                    "S${video.season}E${video.episode}"
                                } else {
                                    video.displayTitle
                                }
                                FilterChip(
                                    selected = state.selectedEpisodeId == video.id,
                                    onClick = { viewModel.selectEpisode(type, video.id) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Available Streams",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (state.isLoadingStreams) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (state.streams.isEmpty()) {
                item {
                    Text(
                        text = "No streams found from your installed addons.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(state.streams) { source ->
                    val stream = source.stream
                    val displayTitle = meta?.name ?: stream.displayName

                    StreamSourceRow(
                        source = source,
                        onClick = {
                            when {
                                stream.isDirectHttpStream -> {
                                    onPlayStream(stream.url!!, displayTitle, null, stream.behaviorHints?.proxyHeaders?.request.orEmpty())
                                }

                                stream.isTorrentStream -> {
                                    val server = streamingServerUrl.trim().trimEnd('/')
                                    if (server.isNotBlank()) {
                                        val idx = stream.fileIdx ?: 0
                                        onPlayStream("$server/${stream.infoHash}/$idx", displayTitle, null, emptyMap())
                                    } else {
                                        val magnetUri = stream.buildMagnetUri(displayTitle)
                                        if (magnetUri != null) {
                                            onPlayStream(magnetUri, displayTitle, stream.fileIdx, emptyMap())
                                        }
                                    }
                                }

                                stream.isExternalLinkStream -> {
                                    openExternalUri(context, stream.externalUrl!!)
                                }
                            }
                        },
                        onDownload = when {
                            stream.isDirectHttpStream -> {
                                { VideoDownloader.downloadDirectVideo(context, stream.url!!, displayTitle) }
                            }
                            stream.isTorrentStream -> {
                                {
                                    val magnetUri = stream.buildMagnetUri(displayTitle)
                                    if (magnetUri != null) {
                                        VideoDownloader.downloadTorrentVideo(context, magnetUri, stream.fileIdx)
                                    }
                                }
                            }
                            else -> null
                        }
                    )
                }
            }
        }
    }
}

private fun openExternalUri(context: Context, uriString: String): Boolean {
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString))
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
private fun StreamSourceRow(
    source: StreamSource,
    onClick: () -> Unit,
    onDownload: (() -> Unit)?
) {
    val stream = source.stream
    val isPlayable = stream.isDirectHttpStream || stream.isExternalLinkStream || stream.isTorrentStream

    val icon = when {
        stream.isDirectHttpStream || stream.isTorrentStream -> Icons.Default.PlayArrow
        else -> Icons.AutoMirrored.Filled.OpenInNew
    }

    val badge = when {
        stream.isDirectHttpStream -> "HTTP"
        stream.isTorrentStream -> "TORRENT"
        stream.isExternalLinkStream -> "EXTERNAL"
        else -> ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isPlayable, onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPlayable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${source.addonName} • ${stream.displayName}" + if (badge.isNotBlank()) " [$badge]" else "",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stream.displayDescription,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onDownload != null) {
                IconButton(onClick = onDownload) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Download Video",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}
