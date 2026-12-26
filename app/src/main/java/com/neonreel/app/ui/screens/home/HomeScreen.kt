package com.neonreel.app.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neonreel.app.domain.model.HomeCategory
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.ui.components.ContentSectionRow
import com.neonreel.app.ui.components.ErrorStateView
import com.neonreel.app.ui.components.HeroBanner
import com.neonreel.app.ui.components.LoadingStateView
import com.neonreel.app.ui.components.NeonWordmark

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onMediaClick: (MediaItem) -> Unit,
    onWatchTrailer: (MediaItem) -> Unit,
    onSeeAllCategory: (HomeCategory) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { NeonWordmark() },
                actions = {
                    IconButton(onClick = { viewModel.loadHome(isRefresh = true) }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh discovery feed",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when {
            state.isLoading && state.feed == null -> {
                LoadingStateView(
                    message = "Loading trending movies & web series...",
                    modifier = Modifier.padding(innerPadding)
                )
            }
            state.errorMessage != null && state.feed == null -> {
                ErrorStateView(
                    message = state.errorMessage!!,
                    isOffline = state.isOffline,
                    onRetry = { viewModel.loadHome(isRefresh = false) },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            state.feed != null -> {
                val feed = state.feed!!
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.loadHome(isRefresh = true) },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        feed.hero?.let { heroItem ->
                            item(key = "hero_${heroItem.mediaType.routeValue}_${heroItem.id}") {
                                HeroBanner(
                                    item = heroItem,
                                    onViewDetails = { onMediaClick(heroItem) },
                                    onWatchTrailer = { onWatchTrailer(heroItem) }
                                )
                            }
                        }

                        feed.rows.forEach { (category, items) ->
                            if (items.isNotEmpty()) {
                                item(key = category.routeKey) {
                                    ContentSectionRow(
                                        title = category.title,
                                        items = items,
                                        onItemClick = onMediaClick,
                                        onSeeAllClick = { onSeeAllCategory(category) }
                                    )
                                }
                            }
                        }

                        item(key = "home_bottom_spacer") {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }
}
