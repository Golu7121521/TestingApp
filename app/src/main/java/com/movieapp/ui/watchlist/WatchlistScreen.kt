package com.movieapp.ui.watchlist

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movieapp.domain.model.MediaType
import com.movieapp.ui.common.EmptyStateView
import com.movieapp.ui.common.PosterCard
import com.movieapp.ui.theme.CinemaRed
import com.movieapp.ui.theme.DeepDark
import com.movieapp.ui.theme.SurfaceCharcoal
import com.movieapp.ui.theme.TextGray
import com.movieapp.ui.theme.TextWhite

@Composable
fun WatchlistScreen(
    viewModel: WatchlistViewModel,
    onMediaClick: (Int, MediaType) -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DeepDark)
            .statusBarsPadding()
    ) {
        Text(
            text = "Watchlist",
            style = MaterialTheme.typography.headlineMedium,
            color = TextWhite,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WatchlistFilterTab.entries.forEach { tab ->
                val selected = state.selectedFilter == tab
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.selectFilter(tab) },
                    label = { Text(text = tab.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = SurfaceCharcoal,
                        labelColor = TextGray,
                        selectedContainerColor = CinemaRed,
                        selectedLabelColor = TextWhite
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (selected) CinemaRed else Color(0xFF282D3C)
                    ),
                    shape = RoundedCornerShape(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (state.items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateView(
                    title = "Watchlist Empty",
                    subtitle = "Your watchlist is empty. Save movies and web series to watch later."
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(
                    items = state.items,
                    key = { "${it.mediaType.routeValue}_${it.id}" }
                ) { item ->
                    PosterCard(
                        item = item,
                        showTypeBadge = true,
                        onRemoveClick = { viewModel.removeItem(item) },
                        onClick = { onMediaClick(item.id, item.mediaType) }
                    )
                }
            }
        }
    }
}
