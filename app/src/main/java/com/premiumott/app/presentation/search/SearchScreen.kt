package com.premiumott.app.presentation.search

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.premiumott.app.R
import com.premiumott.app.domain.model.MediaItem
import com.premiumott.app.presentation.components.PosterCard
import com.premiumott.app.presentation.components.StatePlaceholder
import com.premiumott.app.presentation.theme.OttDivider
import com.premiumott.app.presentation.theme.OttPrimaryAccent
import com.premiumott.app.presentation.theme.OttSurface
import com.premiumott.app.presentation.theme.OttSurfaceSecondary
import com.premiumott.app.presentation.theme.OttTextPrimary
import com.premiumott.app.presentation.theme.OttTextSecondary

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onMediaClick: (MediaItem) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.headlineMedium,
            color = OttTextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        OutlinedTextField(
            value = uiState.query,
            onValueChange = viewModel::onQueryChange,
            placeholder = { Text(stringResource(R.string.search_placeholder), color = OttTextSecondary) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = OttPrimaryAccent) },
            trailingIcon = {
                if (uiState.query.isNotBlank()) {
                    IconButton(onClick = { viewModel.onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = OttTextSecondary)
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.submitSearch() }),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = OttSurface,
                unfocusedContainerColor = OttSurface,
                focusedBorderColor = OttPrimaryAccent,
                unfocusedBorderColor = OttDivider,
                focusedTextColor = OttTextPrimary,
                unfocusedTextColor = OttTextPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )

        // Filter chips: All / Movies / TV Shows
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                null to R.string.search_filter_all,
                "movie" to R.string.discover_movies,
                "series" to R.string.discover_series
            ).forEach { (filter, labelRes) ->
                FilterChip(
                    selected = uiState.typeFilter == filter,
                    onClick = { viewModel.setTypeFilter(filter) },
                    label = { Text(stringResource(labelRes)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = OttPrimaryAccent,
                        selectedLabelColor = OttTextPrimary,
                        containerColor = OttSurfaceSecondary,
                        labelColor = OttTextSecondary
                    )
                )
            }
        }

        when {
            uiState.isLoading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = OttPrimaryAccent)
                }
            }
            uiState.query.isBlank() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    if (uiState.recentSearches.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.search_recent),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OttTextPrimary
                                )
                                TextButton(onClick = viewModel::clearHistory) {
                                    Text(stringResource(R.string.search_clear_history), color = OttPrimaryAccent)
                                }
                            }
                        }
                        items(uiState.recentSearches, key = { it }) { query ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.submitSearch(query) }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = OttTextSecondary)
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = query,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = OttTextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { viewModel.deleteHistoryItem(query) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = OttTextSecondary)
                                }
                            }
                        }
                        item { Spacer(Modifier.height(14.dp)) }
                    }

                    item {
                        Text(
                            text = stringResource(R.string.search_suggestions),
                            style = MaterialTheme.typography.titleMedium,
                            color = OttTextPrimary
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.suggestions) { suggestion ->
                                AssistChip(
                                    onClick = { viewModel.submitSearch(suggestion) },
                                    label = { Text(suggestion, color = OttTextPrimary) }
                                )
                            }
                        }
                    }

                    if (uiState.recentSearches.isEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            StatePlaceholder(
                                icon = Icons.Rounded.Search,
                                title = stringResource(R.string.search_empty_title),
                                subtitle = stringResource(R.string.search_empty_subtitle)
                            )
                        }
                    }
                }
            }
            uiState.hasSearched && uiState.results.isEmpty() -> {
                StatePlaceholder(
                    icon = Icons.Rounded.Search,
                    title = stringResource(R.string.search_title),
                    subtitle = stringResource(R.string.search_no_results, uiState.query)
                )
            }
            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 112.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(uiState.results, key = { "${it.type}_${it.id}" }) { item ->
                        PosterCard(
                            item = item,
                            onClick = { onMediaClick(item) },
                            width = 120.dp
                        )
                    }
                }
            }
        }
    }
}
