package com.cinestream.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cinestream.app.AppContainer
import com.cinestream.app.data.model.InstalledCatalogAddon
import com.cinestream.app.data.model.LibraryItem
import com.cinestream.app.data.model.MetaSummary
import com.cinestream.app.data.model.StremioCatalogDef
import com.cinestream.app.data.model.WatchHistoryItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogRowUi(
    val key: String,
    val title: String,
    val addonName: String,
    val addon: InstalledCatalogAddon,
    val catalog: StremioCatalogDef,
    val defaultGenre: String? = null,
    val items: List<MetaSummary> = emptyList()
)

data class HomeUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val heroItems: List<MetaSummary> = emptyList(),
    val catalogRows: List<CatalogRowUi> = emptyList(),
    val continueWatching: List<WatchHistoryItem> = emptyList(),
    val watchlistIds: Set<String> = emptySet()
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val _catalogState = MutableStateFlow<Triple<Boolean, List<CatalogRowUi>, String?>>(
        Triple(true, emptyList(), null)
    )
    private val _isRefreshing = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        _catalogState,
        _isRefreshing,
        container.storage.watchHistory,
        container.storage.watchlist
    ) { (loading, rows, err), refreshing, history, watchlist ->
        val popularRow = rows.firstOrNull {
            it.catalog.type == "movie" && it.catalog.id in setOf("trending-movies", "popular-movies", "top")
        } ?: rows.firstOrNull()
        val hero = popularRow?.items?.filter { !it.background.isNullOrBlank() || !it.poster.isNullOrBlank() }
            ?.take(6) ?: emptyList()

        HomeUiState(
            isLoading = loading,
            isRefreshing = refreshing,
            error = err,
            heroItems = hero,
            catalogRows = rows,
            continueWatching = history.filter { !it.isCompleted }.take(15),
            watchlistIds = watchlist.map { "${it.type}:${it.id}" }.toSet()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    private var lastLoadedSignature: String = ""

    init {
        viewModelScope.launch {
            container.storage.catalogAddons.collect { addons ->
                val sig = addons.filter { it.enabled }
                    .joinToString("|") { "${it.manifestUrl}:${it.catalogs.size}" }
                if (sig != lastLoadedSignature) {
                    lastLoadedSignature = sig
                    loadCatalogs(addons, isRefresh = false)
                }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            loadCatalogs(container.storage.catalogAddons.value, isRefresh = true)
        }
    }

    fun toggleWatchlist(item: MetaSummary) {
        viewModelScope.launch {
            container.storage.toggleWatchlist(
                LibraryItem(
                    id = item.id,
                    type = item.type,
                    name = item.name,
                    poster = item.poster,
                    background = item.background,
                    year = item.displayYear,
                    imdbRating = item.imdbRating,
                    moviedbId = item.moviedbId
                )
            )
        }
    }

    private suspend fun loadCatalogs(
        addons: List<InstalledCatalogAddon>,
        isRefresh: Boolean
    ) {
        if (isRefresh) {
            _isRefreshing.value = true
        } else if (_catalogState.value.second.isEmpty()) {
            _catalogState.value = Triple(true, emptyList(), null)
        }

        val enabledAddons = addons.filter { it.enabled }
        val requests = enabledAddons.flatMap { addon ->
            addon.catalogs
                .filter { cat ->
                    val requiredExtras = cat.extra.filter { it.isRequired }.map { it.name }
                    requiredExtras.all { it == "genre" && cat.genreOptions().isNotEmpty() }
                }
                .take(14)
                .map { cat ->
                    val defaultGenre = if (cat.isGenreRequired()) cat.genreOptions().firstOrNull() else null
                    val typeLabel = when (cat.type.lowercase()) {
                        "movie" -> "Movies"
                        "series" -> "Series"
                        "anime" -> "Anime"
                        else -> cat.type.replaceFirstChar { it.uppercaseChar() }
                    }
                    val displayTitle = buildString {
                        append(cat.name.ifBlank { "Catalog" })
                        if (!cat.name.contains(typeLabel, ignoreCase = true)) {
                            append(" ")
                            append(typeLabel)
                        }
                        if (!defaultGenre.isNullOrBlank()) {
                            append(" ($defaultGenre)")
                        }
                    }
                    Triple(addon, cat, Pair(defaultGenre, displayTitle))
                }
        }

        val rows = coroutineScope {
            requests.map { (addon, cat, meta) ->
                async {
                    val (defaultGenre, displayTitle) = meta
                    val items = runCatching {
                        container.catalogClient.fetchCatalog(
                            addon = addon,
                            type = cat.type,
                            catalogId = cat.id,
                            genre = defaultGenre
                        )
                    }.getOrDefault(emptyList())

                    CatalogRowUi(
                        key = "${addon.id}_${cat.type}_${cat.id}_${defaultGenre ?: ""}",
                        title = displayTitle,
                        addonName = addon.name,
                        addon = addon,
                        catalog = cat,
                        defaultGenre = defaultGenre,
                        items = items.take(24)
                    )
                }
            }.awaitAll().filter { it.items.isNotEmpty() }
        }

        val err = if (rows.isEmpty()) {
            "Unable to load catalogs. Check your internet connection or Catalog Addons in Settings."
        } else null

        _catalogState.value = Triple(false, rows, err)
        _isRefreshing.value = false
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(container) as T
        }
    }
}
