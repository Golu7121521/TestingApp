package com.cinestream.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cinestream.app.AppContainer
import com.cinestream.app.data.download.DownloadEntry
import com.cinestream.app.data.model.LibraryItem
import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.StreamSearchProgress
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.VideoEpisode
import com.cinestream.app.data.model.WatchHistoryItem
import com.cinestream.app.ui.player.PlayerLaunchPayload
import com.cinestream.app.ui.player.PlayerLaunchStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val detail: MetaDetail? = null,
    val isInLibrary: Boolean = false,
    val selectedSeason: Int = 1,
    val availableSeasons: List<Int> = emptyList(),
    val episodesInSelectedSeason: List<VideoEpisode> = emptyList(),
    val historyByKey: Map<String, WatchHistoryItem> = emptyMap(),
    val latestSeriesHistory: WatchHistoryItem? = null,
    // Stream / Download picker state
    val showStreamSheet: Boolean = false,
    val streamSheetForDownload: Boolean = false,
    val streamTargetTitle: String = "",
    val targetSeason: Int? = null,
    val targetEpisode: Int? = null,
    val targetEpisodeTitle: String? = null,
    val discoveredStreams: List<StreamSource> = emptyList(),
    val searchProgress: StreamSearchProgress = StreamSearchProgress()
)

class DetailViewModel(
    private val container: AppContainer,
    private val type: String,
    private val id: String,
    private val preferredAddonUrl: String?
) : ViewModel() {

    private val _detail = MutableStateFlow<MetaDetail?>(null)
    private val _loading = MutableStateFlow(true)
    private val _error = MutableStateFlow<String?>(null)
    private val _selectedSeason = MutableStateFlow(1)

    private val _showSheet = MutableStateFlow(false)
    private val _sheetForDownload = MutableStateFlow(false)
    private val _streamTargetTitle = MutableStateFlow("")
    private val _targetSeason = MutableStateFlow<Int?>(null)
    private val _targetEpisode = MutableStateFlow<Int?>(null)
    private val _targetEpisodeTitle = MutableStateFlow<String?>(null)
    private val _streams = MutableStateFlow<List<StreamSource>>(emptyList())
    private val _progress = MutableStateFlow(StreamSearchProgress())

    private var streamSearchJob: Job? = null

    val uiState: StateFlow<DetailUiState> = combine(
        _loading,
        _error,
        _detail,
        _selectedSeason,
        container.storage.watchlist,
        container.storage.watchHistory,
        _showSheet,
        _sheetForDownload,
        _streamTargetTitle,
        _targetSeason,
        _targetEpisode,
        _targetEpisodeTitle,
        _streams,
        _progress
    ) { arr ->
        val loading = arr[0] as Boolean
        val err = arr[1] as String?
        val detail = arr[2] as MetaDetail?
        val season = arr[3] as Int
        @Suppress("UNCHECKED_CAST")
        val watchlist = arr[4] as List<LibraryItem>
        @Suppress("UNCHECKED_CAST")
        val history = arr[5] as List<WatchHistoryItem>
        val showSheet = arr[6] as Boolean
        val forDownload = arr[7] as Boolean
        val targetTitle = arr[8] as String
        val tSeason = arr[9] as Int?
        val tEp = arr[10] as Int?
        val tEpTitle = arr[11] as String?
        @Suppress("UNCHECKED_CAST")
        val streams = arr[12] as List<StreamSource>
        val prog = arr[13] as StreamSearchProgress

        val videos = detail?.videos.orEmpty()
        val seasons = videos.map { it.season }.distinct().sortedWith(
            compareBy<Int> { if (it <= 0) Int.MAX_VALUE else it }
        )
        val activeSeason = if (season in seasons) season else (seasons.firstOrNull() ?: 1)
        val eps = videos.filter { it.season == activeSeason }.sortedBy { it.episodeNumber }
        val inLib = watchlist.any { it.id == id && it.type == type }
        val histMap = history.filter { it.metaId == id }.associateBy { it.key }
        val latestSeries = history.firstOrNull { it.metaId == id }

        DetailUiState(
            isLoading = loading,
            error = err,
            detail = detail,
            isInLibrary = inLib,
            selectedSeason = activeSeason,
            availableSeasons = seasons,
            episodesInSelectedSeason = eps,
            historyByKey = histMap,
            latestSeriesHistory = latestSeries,
            showStreamSheet = showSheet,
            streamSheetForDownload = forDownload,
            streamTargetTitle = targetTitle,
            targetSeason = tSeason,
            targetEpisode = tEp,
            targetEpisodeTitle = tEpTitle,
            discoveredStreams = streams,
            searchProgress = prog
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DetailUiState())

    init {
        loadMeta()
    }

    fun loadMeta() {
        viewModelScope.launch {
            _loading.value = true
            _error.value = null

            val addons = container.storage.catalogAddons.value
            val ordered = if (!preferredAddonUrl.isNullOrBlank()) {
                addons.sortedByDescending { it.manifestUrl == preferredAddonUrl }
            } else {
                addons
            }

            val meta = container.catalogClient.fetchMetaWithFallback(ordered, type, id)
            if (meta == null) {
                _error.value = "Unable to load metadata for this title."
            } else {
                _detail.value = meta
                val seasons = meta.videos.map { it.season }.filter { it > 0 }.distinct().sorted()
                val latestHist = container.storage.watchHistory.value.firstOrNull { it.metaId == id }
                _selectedSeason.value = latestHist?.season ?: seasons.firstOrNull() ?: 1
            }
            _loading.value = false
        }
    }

    fun selectSeason(season: Int) {
        _selectedSeason.value = season
    }

    fun toggleWatchlist() {
        val d = _detail.value ?: return
        viewModelScope.launch {
            container.storage.toggleWatchlist(
                LibraryItem(
                    id = d.id,
                    type = d.type,
                    name = d.name,
                    poster = d.poster,
                    background = d.background,
                    year = d.displayYear,
                    imdbRating = d.imdbRating,
                    moviedbId = d.moviedbId
                )
            )
        }
    }

    fun resolvePrimaryTarget(): Triple<Int?, Int?, String?> {
        val d = _detail.value ?: return Triple(null, null, null)
        if (d.type == "movie") return Triple(null, null, null)
        val hist = container.storage.watchHistory.value.firstOrNull { it.metaId == d.id }
        val season = hist?.season ?: uiState.value.selectedSeason
        val ep = hist?.episode ?: uiState.value.episodesInSelectedSeason.firstOrNull()?.episodeNumber ?: 1
        val epTitle = d.videos.firstOrNull { it.season == season && it.episodeNumber == ep }?.displayTitle
        return Triple(season, ep, epTitle)
    }

    fun findStreamsForMovieOrResume(forDownload: Boolean = false) {
        val (season, ep, epTitle) = resolvePrimaryTarget()
        startStreamSearch(season = season, episode = ep, episodeTitle = epTitle, forDownload = forDownload)
    }

    fun findStreamsForEpisode(ep: VideoEpisode, forDownload: Boolean = false) {
        startStreamSearch(
            season = ep.season,
            episode = ep.episodeNumber,
            episodeTitle = ep.displayTitle,
            forDownload = forDownload
        )
    }

    fun startStreamSearch(
        season: Int?,
        episode: Int?,
        episodeTitle: String?,
        forDownload: Boolean = false
    ) {
        val d = _detail.value ?: return
        streamSearchJob?.cancel()

        _sheetForDownload.value = forDownload
        _showSheet.value = true
        _targetSeason.value = season
        _targetEpisode.value = episode
        _targetEpisodeTitle.value = episodeTitle
        _streams.value = emptyList()
        _progress.value = StreamSearchProgress()
        _streamTargetTitle.value = if (season != null && episode != null) {
            "${d.name} • S${season.toString().padStart(2, '0')}E${episode.toString().padStart(2, '0')}"
        } else {
            d.name
        }

        streamSearchJob = viewModelScope.launch {
            val currentManifests = container.storage.providerManifests.value
            val hydrated = currentManifests.map { m ->
                if (m.enabled && m.scrapers.isEmpty()) {
                    runCatching {
                        val fetched = container.pluginRepository.fetchProviderManifest(
                            m.manifestUrl,
                            isDefault = m.isDefault
                        )
                        container.storage.updateProviderManifests { list ->
                            list.map { if (it.manifestUrl == m.manifestUrl) fetched else it }
                        }
                        fetched
                    }.getOrDefault(m)
                } else {
                    m
                }
            }

            container.streamManager.discoverStreams(
                detail = d,
                season = season,
                episode = episode,
                manifests = hydrated,
                settings = container.storage.settings.value,
                streamAddons = container.storage.streamAddons.value
            ).collect { update ->
                _streams.value = update.streams
                _progress.value = update.progress
            }
        }
    }

    fun dismissStreamSheet() {
        streamSearchJob?.cancel()
        _showSheet.value = false
    }

    fun preparePlayerPayload(streamIndex: Int): Long? {
        val d = _detail.value ?: return null
        val streams = _streams.value
        if (streamIndex !in streams.indices) return null

        val s = _targetSeason.value
        val e = _targetEpisode.value
        val histKey = if (s != null && e != null) "${d.id}:$s:$e" else d.id
        val existingPos = container.storage.watchHistory.value
            .firstOrNull { it.key == histKey }
            ?.takeIf { !it.isCompleted }
            ?.positionMs ?: 0L

        val epsInSeason = if (s != null) {
            d.videos.filter { it.season == s }.sortedBy { it.episodeNumber }
        } else emptyList()

        return PlayerLaunchStore.put(
            PlayerLaunchPayload(
                detail = d,
                streams = streams,
                initialStreamIndex = streamIndex,
                season = s,
                episode = e,
                episodeTitle = _targetEpisodeTitle.value,
                episodesInSeason = epsInSeason,
                startPositionMs = existingPos
            )
        )
    }

    fun prepareOfflinePlayerPayload(entry: DownloadEntry): Long? {
        val d = _detail.value ?: return null
        val m = entry.meta
        val histKey = m.key
        val existingPos = container.storage.watchHistory.value
            .firstOrNull { it.key == histKey }
            ?.takeIf { !it.isCompleted }
            ?.positionMs ?: 0L

        val epsInSeason = if (m.season != null) {
            d.videos.filter { it.season == m.season }.sortedBy { it.episodeNumber }
        } else emptyList()

        return PlayerLaunchStore.put(
            PlayerLaunchPayload(
                detail = d,
                streams = listOf(m.stream),
                initialStreamIndex = 0,
                season = m.season,
                episode = m.episode,
                episodeTitle = m.episodeTitle,
                episodesInSeason = epsInSeason,
                startPositionMs = existingPos,
                offline = entry.request
            )
        )
    }

    class Factory(
        private val container: AppContainer,
        private val type: String,
        private val id: String,
        private val preferredAddonUrl: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DetailViewModel(container, type, id, preferredAddonUrl) as T
        }
    }
}
