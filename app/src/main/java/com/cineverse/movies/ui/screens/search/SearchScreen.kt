package com.cineverse.movies.ui.screens.search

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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cineverse.movies.data.model.MediaType
import com.cineverse.movies.ui.components.EmptyStateView
import com.cineverse.movies.ui.components.ErrorStateView
import com.cineverse.movies.ui.components.GridLoadingShimmer
import com.cineverse.movies.ui.components.PosterCard
import com.cineverse.movies.ui.theme.CineBlack
import com.cineverse.movies.ui.theme.CineBorder
import com.cineverse.movies.ui.theme.CineCard
import com.cineverse.movies.ui.theme.CineCrimson
import com.cineverse.movies.ui.theme.CineSurface
import com.cineverse.movies.ui.theme.CineTextMuted
import com.cineverse.movies.ui.theme.CineTextPrimary
import com.cineverse.movies.ui.theme.CineTextSecondary

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onBackClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onTvClick: (Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CineBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Search Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(CineCard)
                    .border(0.75.dp, CineBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = CineTextPrimary
                )
            }

            OutlinedTextField(
                value = state.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Search movies & TV series...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CineTextMuted
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = CineTextSecondary
                    )
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = CineTextSecondary
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CineSurface,
                    unfocusedContainerColor = CineSurface,
                    focusedBorderColor = CineCrimson,
                    unfocusedBorderColor = CineBorder,
                    focusedTextColor = CineTextPrimary,
                    unfocusedTextColor = CineTextPrimary,
                    cursorColor = CineCrimson
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboard?.hide()
                        viewModel.submitSearch()
                    }
                )
            )
        }

        // Filter Chips when searching
        if (state.query.isNotBlank()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SearchFilter.entries) { filter ->
                    val selected = state.selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.selectFilter(filter) },
                        label = { Text(filter.label) },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = CineCard,
                            labelColor = CineTextSecondary,
                            selectedContainerColor = CineCrimson,
                            selectedLabelColor = CineTextPrimary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = CineBorder,
                            selectedBorderColor = CineCrimson
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        when {
            state.query.isBlank() -> {
                // Empty Search State + Recent History + Suggestions
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (recentSearches.isNotEmpty()) {
                        item(key = "recent_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Recent Searches",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CineTextPrimary
                                )
                                TextButton(onClick = { viewModel.clearHistory() }) {
                                    Text("Clear History", color = CineCrimson)
                                }
                            }
                        }

                        items(recentSearches, key = { it.query }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineSurface)
                                    .clickable {
                                        keyboard?.hide()
                                        viewModel.submitSearch(item.query)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = CineTextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = item.query,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = CineTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.deleteHistoryItem(item.query) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove",
                                        tint = CineTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (state.suggestions.isNotEmpty()) {
                        item(key = "suggestions_header") {
                            Text(
                                text = "Popular Searches",
                                style = MaterialTheme.typography.titleMedium,
                                color = CineTextPrimary
                            )
                        }

                        items(state.suggestions, key = { "sug_$it" }) { suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(CineCard)
                                    .border(0.75.dp, CineBorder, RoundedCornerShape(12.dp))
                                    .clickable {
                                        keyboard?.hide()
                                        viewModel.submitSearch(suggestion)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = CineCrimson,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = CineTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (recentSearches.isEmpty() && state.suggestions.isEmpty()) {
                        item(key = "empty_search_prompt") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp)
                            ) {
                                EmptyStateView(
                                    icon = Icons.Rounded.Search,
                                    title = "Discover Movies & TV Series",
                                    subtitle = "Type a title to search across thousands of movies and TV shows."
                                )
                            }
                        }
                    }
                }
            }

            state.isLoading -> {
                GridLoadingShimmer(modifier = Modifier.fillMaxSize())
            }

            state.errorMessage != null -> {
                ErrorStateView(
                    message = state.errorMessage.orEmpty(),
                    onRetry = { viewModel.submitSearch() }
                )
            }

            state.hasSearched && state.filteredResults.isEmpty() -> {
                EmptyStateView(
                    icon = Icons.Rounded.SearchOff,
                    title = "No Results Found",
                    subtitle = "We couldn't find any movies or TV shows matching \"${state.query}\"."
                )
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(
                        state.filteredResults,
                        key = { "${it.mediaType.apiValue}_${it.id}" }
                    ) { item ->
                        PosterCard(
                            item = item,
                            showTypeBadge = true,
                            onClick = {
                                viewModel.onResultClicked()
                                when (item.mediaType) {
                                    MediaType.MOVIE -> onMovieClick(item.id)
                                    MediaType.TV -> onTvClick(item.id)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
