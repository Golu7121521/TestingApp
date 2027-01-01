package com.cinestream.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.SubcomposeAsyncImage
import com.cinestream.app.model.CatalogItem
import com.cinestream.app.model.StreamFormat
import com.cinestream.app.model.StreamQuality
import com.cinestream.app.model.WatchHistoryItem
import com.cinestream.app.ui.theme.CineColors
import com.cinestream.app.ui.theme.PrimaryGradient

enum class MainTab(
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home),
    SEARCH("Search", Icons.Rounded.Search, Icons.Outlined.Search),
    LIBRARY("Library", Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary),
    SETTINGS("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

@Composable
fun BrandLogoMark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(PrimaryGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "CineStream",
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "CineStream",
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.5).sp,
            color = CineColors.TextPrimary
        )
    }
}

@Composable
fun CinemaBottomBar(
    selectedTab: MainTab,
    activeDownloadCount: Int,
    onSelectTab: (MainTab) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CineColors.BottomBarBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.8.dp)
                .background(CineColors.GlassBorder)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            MainTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) CineColors.Accent.copy(alpha = 0.18f) else Color.Transparent,
                    label = "tabPill"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) CineColors.AccentBright else CineColors.TextMuted,
                    label = "tabTint"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(pillColor)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.activeIcon else tab.inactiveIcon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (tab == MainTab.LIBRARY && activeDownloadCount > 0) {
                            Box(
                                modifier = Modifier
                                    .offset(x = (-6).dp, y = (-2).dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(CineColors.SkyAccent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (activeDownloadCount > 9) "9+" else activeDownloadCount.toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.Black,
                                    lineHeight = 9.sp
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) Color.White else CineColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = Color.White
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(CineColors.GlassBg)
            .border(1.dp, CineColors.GlassBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(CineColors.AccentBright, CineColors.AccentDeep)
                        )
                    )
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = CineColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (onSeeAll != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(CineColors.SurfaceElevated)
                    .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(20.dp))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "See All ›",
                    style = MaterialTheme.typography.labelMedium,
                    color = CineColors.TextPrimary
                )
            }
        }
    }
}

@Composable
fun PosterCard(
    item: CatalogItem,
    isDownloaded: Boolean = false,
    showTypeBadge: Boolean = false,
    width: Dp? = 128.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceElevated)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
        ) {
            SubcomposeAsyncImage(
                model = item.poster ?: item.background,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = { PosterFallback(item.name) },
                loading = { PosterFallback(item.name) }
            )

            // Bottom dark gradient for year legibility
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xCC07090F))
                        )
                    )
            )

            // Top-left offline green checkmark or type badge
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isDownloaded) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(CineColors.EmeraldBadge),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Downloaded",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (showTypeBadge) {
                    BadgePill(
                        text = if (item.isSeries) "SERIES" else "MOVIE",
                        bgColor = if (item.isSeries) CineColors.SkyAccent.copy(alpha = 0.85f)
                        else CineColors.Accent.copy(alpha = 0.85f),
                        textColor = if (item.isSeries) Color.Black else Color.White
                    )
                }
            }

            // Top-right IMDb star rating pill
            if (!item.imdbRating.isNullOrBlank() && item.imdbRating != "N/A") {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xCC07090F))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = CineColors.GoldBadge,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = item.imdbRating,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            // Bottom-left release year
            if (item.displayYear.isNotBlank()) {
                Text(
                    text = item.displayYear,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CineColors.TextSecondary,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.name,
            style = MaterialTheme.typography.bodyMedium,
            color = CineColors.TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TopTenPosterCard(
    rank: Int,
    item: CatalogItem,
    isDownloaded: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(end = 4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = rank.toString(),
            fontSize = if (rank >= 10) 48.sp else 58.sp,
            fontWeight = FontWeight.Black,
            color = if (rank <= 3) CineColors.AccentBright else CineColors.SurfaceHighlight,
            modifier = Modifier
                .offset(x = 12.dp, y = (-12).dp)
        )
        PosterCard(
            item = item,
            isDownloaded = isDownloaded,
            width = 116.dp,
            onClick = onClick
        )
    }
}

@Composable
fun ContinueWatchingCard(
    item: WatchHistoryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(232.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(CineColors.SurfaceElevated)
                .border(1.dp, CineColors.GlassBorder, RoundedCornerShape(14.dp))
        ) {
            SubcomposeAsyncImage(
                model = item.backdrop ?: item.poster,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = { PosterFallback(item.title) }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x5507090F))
            )

            // Centered glass play orb
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .align(Alignment.Center)
                    .clip(CircleShape)
                    .background(CineColors.GlassBg)
                    .border(1.dp, CineColors.GlassBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Resume",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Top-left Sxx · Exx badge for series
            if (item.season != null && item.episode != null) {
                val tag = "S%02d · E%02d".format(item.season, item.episode)
                BadgePill(
                    text = tag,
                    bgColor = CineColors.GlassBg,
                    textColor = CineColors.SkyAccent,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                )
            }

            // Bottom-right remaining time
            BadgePill(
                text = item.remainingLabel,
                bgColor = Color(0xCC07090F),
                textColor = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            )

            // 3dp crimson progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .align(Alignment.BottomStart)
                    .background(CineColors.SurfaceHighlight)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.progressFraction.coerceIn(0.02f, 1f))
                        .height(3.dp)
                        .background(PrimaryGradient)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!item.episodeTitle.isNullOrBlank()) {
            Text(
                text = item.episodeTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = CineColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun PosterFallback(title: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(CineColors.SurfaceElevated, CineColors.SurfaceDark)
                )
            )
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = CineColors.TextMuted,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = CineColors.TextSecondary,
                maxLines = 3,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun BadgePill(
    text: String,
    bgColor: Color,
    textColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            maxLines = 1
        )
    }
}

@Composable
fun QualityBadge(quality: StreamQuality) {
    val (bg, fg) = when (quality) {
        StreamQuality.UHD_4K -> CineColors.Purple4K.copy(alpha = 0.22f) to CineColors.Purple4K
        StreamQuality.FHD_1080P -> CineColors.SkyAccent.copy(alpha = 0.22f) to CineColors.SkyAccent
        StreamQuality.HD_720P -> CineColors.EmeraldBadge.copy(alpha = 0.22f) to CineColors.EmeraldBadge
        StreamQuality.SD_480P -> CineColors.GoldBadge.copy(alpha = 0.22f) to CineColors.GoldBadge
        StreamQuality.UNKNOWN -> CineColors.SurfaceHighlight to CineColors.TextSecondary
    }
    BadgePill(text = quality.label, bgColor = bg, textColor = fg)
}

@Composable
fun FormatBadge(format: StreamFormat) {
    val (bg, fg) = when (format) {
        StreamFormat.TORRENT -> CineColors.GoldBadge.copy(alpha = 0.22f) to CineColors.GoldBadge
        StreamFormat.HLS -> CineColors.SkyAccent.copy(alpha = 0.18f) to CineColors.SkyAccent
        else -> CineColors.SurfaceHighlight to CineColors.TextSecondary
    }
    BadgePill(text = format.label, bgColor = bg, textColor = fg)
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(CineColors.SurfaceElevated)
                .border(1.dp, CineColors.GlassBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CineColors.TextMuted,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = CineColors.TextMuted,
            textAlign = TextAlign.Center
        )
    }
}
