package com.movieapp.data.repository

import com.movieapp.data.local.RecentSearchDao
import com.movieapp.data.local.RecentSearchEntity
import com.movieapp.data.local.WatchlistDao
import com.movieapp.data.local.WatchlistEntity
import com.movieapp.data.remote.MediaItemDto
import com.movieapp.data.remote.MovieDetailDto
import com.movieapp.data.remote.PagedMediaResponseDto
import com.movieapp.data.remote.TmdbApiService
import com.movieapp.data.remote.TmdbConstants
import com.movieapp.data.remote.WebSeriesDetailDto
import com.movieapp.domain.model.CastMember
import com.movieapp.domain.model.EpisodeItem
import com.movieapp.domain.model.Genre
import com.movieapp.domain.model.MediaDetail
import com.movieapp.domain.model.MediaItem
import com.movieapp.domain.model.MediaType
import com.movieapp.domain.model.PaginatedResult
import com.movieapp.domain.model.RecentSearch
import com.movieapp.domain.model.SeasonSummary
import com.movieapp.domain.model.VideoItem
import com.movieapp.domain.repository.MediaRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MediaRepositoryImpl(
    private val api: TmdbApiService,
    private val watchlistDao: WatchlistDao,
    private val recentSearchDao: RecentSearchDao
) : MediaRepository {

    override suspend fun getTrendingMovies(page: Int): PaginatedResult =
        api.getTrendingMovies(page).toPaginatedResult(MediaType.MOVIE)

    override suspend fun getTrendingWebSeries(page: Int): PaginatedResult =
        api.getTrendingWebSeries(page).toPaginatedResult(MediaType.WEB_SERIES)

    override suspend fun getPopularMovies(page: Int): PaginatedResult =
        api.getPopularMovies(page).toPaginatedResult(MediaType.MOVIE)

    override suspend fun getNowPlayingMovies(page: Int): PaginatedResult =
        api.getNowPlayingMovies(page).toPaginatedResult(MediaType.MOVIE)

    override suspend fun getTopRatedMovies(page: Int): PaginatedResult =
        api.getTopRatedMovies(page).toPaginatedResult(MediaType.MOVIE)

    override suspend fun getUpcomingMovies(page: Int): PaginatedResult =
        api.getUpcomingMovies(page).toPaginatedResult(MediaType.MOVIE)

    override suspend fun discoverMoviesByGenre(genreId: Int, page: Int): PaginatedResult =
        api.discoverMovies(withGenres = genreId.toString(), page = page)
            .toPaginatedResult(MediaType.MOVIE)

    override suspend fun getPopularWebSeries(page: Int): PaginatedResult =
        api.discoverWebSeries(
            withoutGenres = TmdbConstants.WITHOUT_NON_WEB_SERIES_GENRES,
            sortBy = "popularity.desc",
            page = page
        ).toPaginatedResult(MediaType.WEB_SERIES)

    override suspend fun getTopRatedWebSeries(page: Int): PaginatedResult =
        api.discoverWebSeries(
            withoutGenres = TmdbConstants.WITHOUT_NON_WEB_SERIES_GENRES,
            sortBy = "vote_average.desc",
            minVoteCount = 200,
            page = page
        ).toPaginatedResult(MediaType.WEB_SERIES)

    override suspend fun discoverWebSeries(
        sortBy: String,
        genreId: Int?,
        page: Int
    ): PaginatedResult =
        api.discoverWebSeries(
            withoutGenres = TmdbConstants.WITHOUT_NON_WEB_SERIES_GENRES,
            sortBy = sortBy,
            withGenres = genreId?.toString(),
            minVoteCount = if (sortBy == "vote_average.desc") 150 else null,
            page = page
        ).toPaginatedResult(MediaType.WEB_SERIES)

    override suspend fun getMovieDetails(movieId: Int): MediaDetail =
        api.getMovieDetails(movieId).toDomain()

    override suspend fun getWebSeriesDetails(seriesId: Int): MediaDetail =
        api.getWebSeriesDetails(seriesId).toDomain()

    override suspend fun getWebSeriesSeasonEpisodes(
        seriesId: Int,
        seasonNumber: Int
    ): List<EpisodeItem> {
        val dto = api.getWebSeriesSeasonDetails(seriesId, seasonNumber)
        return dto.episodes.orEmpty().map { ep ->
            EpisodeItem(
                id = ep.id,
                episodeNumber = ep.episodeNumber,
                seasonNumber = ep.seasonNumber,
                name = ep.name?.takeIf { it.isNotBlank() } ?: "Episode ${ep.episodeNumber}",
                overview = ep.overview?.trim().orEmpty(),
                airDate = ep.airDate.orEmpty(),
                runtime = ep.runtime,
                stillPath = ep.stillPath,
                voteAverage = ep.voteAverage ?: 0.0
            )
        }
    }

    override suspend fun getPrimaryTrailer(id: Int, mediaType: MediaType): VideoItem? {
        val detail = when (mediaType) {
            MediaType.MOVIE -> getMovieDetails(id)
            MediaType.WEB_SERIES -> getWebSeriesDetails(id)
        }
        return detail.primaryTrailer
    }

    override suspend fun searchMovies(query: String, page: Int): PaginatedResult =
        api.searchMovies(query = query, page = page).toPaginatedResult(MediaType.MOVIE)

    override suspend fun searchWebSeries(query: String, page: Int): PaginatedResult =
        api.searchWebSeries(query = query, page = page).toPaginatedResult(MediaType.WEB_SERIES)

    override suspend fun getMovieGenres(): List<Genre> =
        api.getMovieGenres().genres.mapNotNull { dto ->
            val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Genre(id = dto.id, name = name)
        }

    override suspend fun getWebSeriesGenres(): List<Genre> =
        api.getWebSeriesGenres().genres
            .filterNot { it.id in TmdbConstants.EXCLUDED_WEB_SERIES_GENRE_IDS }
            .mapNotNull { dto ->
                val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                Genre(id = dto.id, name = name)
            }

    override fun observeWatchlist(): Flow<List<MediaItem>> =
        watchlistDao.observeAll().map { entities ->
            entities.map { entity ->
                MediaItem(
                    id = entity.id,
                    title = entity.title,
                    overview = entity.overview,
                    posterPath = entity.posterPath,
                    backdropPath = entity.backdropPath,
                    releaseDate = entity.releaseDate,
                    voteAverage = entity.voteAverage,
                    genreIds = emptyList(),
                    mediaType = MediaType.fromRoute(entity.mediaType)
                )
            }
        }

    override fun observeIsInWatchlist(id: Int, mediaType: MediaType): Flow<Boolean> =
        watchlistDao.observeExists(id, mediaType.routeValue)

    override suspend fun toggleWatchlist(item: MediaItem): Boolean {
        val exists = watchlistDao.exists(item.id, item.mediaType.routeValue)
        return if (exists) {
            watchlistDao.delete(item.id, item.mediaType.routeValue)
            false
        } else {
            watchlistDao.upsert(
                WatchlistEntity(
                    id = item.id,
                    mediaType = item.mediaType.routeValue,
                    title = item.title,
                    overview = item.overview,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    releaseDate = item.releaseDate,
                    voteAverage = item.voteAverage,
                    addedAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    override suspend fun removeFromWatchlist(id: Int, mediaType: MediaType) {
        watchlistDao.delete(id, mediaType.routeValue)
    }

    override fun observeRecentSearches(): Flow<List<RecentSearch>> =
        recentSearchDao.observeRecent().map { list ->
            list.map { RecentSearch(query = it.query, timestamp = it.timestamp) }
        }

    override suspend fun saveRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            recentSearchDao.upsert(
                RecentSearchEntity(
                    query = trimmed,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun deleteRecentSearch(query: String) {
        recentSearchDao.delete(query)
    }

    override suspend fun clearRecentSearches() {
        recentSearchDao.clearAll()
    }

    private fun PagedMediaResponseDto.toPaginatedResult(type: MediaType): PaginatedResult {
        val filtered = results
            .filter { dto ->
                if (type == MediaType.WEB_SERIES) {
                    val ids = dto.genreIds.orEmpty()
                    ids.none { it in TmdbConstants.EXCLUDED_WEB_SERIES_GENRE_IDS }
                } else {
                    true
                }
            }
            .map { it.toDomain(type) }
            .filter { it.title.isNotBlank() }

        return PaginatedResult(
            items = filtered,
            page = page,
            totalPages = totalPages.coerceAtLeast(1)
        )
    }

    private fun MediaItemDto.toDomain(type: MediaType): MediaItem {
        val resolvedTitle = when (type) {
            MediaType.MOVIE -> title ?: name
            MediaType.WEB_SERIES -> name ?: title
        }?.trim().orEmpty()

        val resolvedDate = when (type) {
            MediaType.MOVIE -> releaseDate ?: firstAirDate
            MediaType.WEB_SERIES -> firstAirDate ?: releaseDate
        }.orEmpty()

        return MediaItem(
            id = id,
            title = resolvedTitle,
            overview = overview?.trim().orEmpty(),
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = resolvedDate,
            voteAverage = voteAverage ?: 0.0,
            genreIds = genreIds.orEmpty(),
            mediaType = type
        )
    }

    private fun MovieDetailDto.toDomain(): MediaDetail = MediaDetail(
        id = id,
        title = title?.trim().orEmpty().ifBlank { "Untitled Movie" },
        tagline = tagline?.trim().orEmpty(),
        overview = overview?.trim().orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = releaseDate.orEmpty(),
        voteAverage = voteAverage ?: 0.0,
        runtimeMinutes = runtime,
        numberOfSeasons = null,
        numberOfEpisodes = null,
        genres = genres.orEmpty().mapNotNull { g ->
            g.name?.takeIf { it.isNotBlank() }?.let { Genre(g.id, it) }
        },
        cast = credits?.cast.orEmpty().take(20).map { c ->
            CastMember(
                id = c.id,
                name = c.name?.trim().orEmpty().ifBlank { "Unknown" },
                character = c.character?.trim().orEmpty(),
                profilePath = c.profilePath
            )
        },
        videos = videos?.results.orEmpty()
            .filter { it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank() }
            .map { v ->
                VideoItem(
                    id = v.id ?: v.key.orEmpty(),
                    key = v.key.orEmpty(),
                    name = v.name?.trim().orEmpty().ifBlank { v.type ?: "Trailer" },
                    site = v.site.orEmpty(),
                    type = v.type.orEmpty(),
                    official = v.official == true
                )
            },
        similar = similar?.results.orEmpty()
            .map { it.toDomain(MediaType.MOVIE) }
            .filter { it.title.isNotBlank() }
            .take(15),
        seasons = emptyList(),
        mediaType = MediaType.MOVIE
    )

    private fun WebSeriesDetailDto.toDomain(): MediaDetail = MediaDetail(
        id = id,
        title = name?.trim().orEmpty().ifBlank { "Untitled Web Series" },
        tagline = tagline?.trim().orEmpty(),
        overview = overview?.trim().orEmpty(),
        posterPath = posterPath,
        backdropPath = backdropPath,
        releaseDate = firstAirDate.orEmpty(),
        voteAverage = voteAverage ?: 0.0,
        runtimeMinutes = null,
        numberOfSeasons = numberOfSeasons,
        numberOfEpisodes = numberOfEpisodes,
        genres = genres.orEmpty()
            .filterNot { it.id in TmdbConstants.EXCLUDED_WEB_SERIES_GENRE_IDS }
            .mapNotNull { g ->
                g.name?.takeIf { it.isNotBlank() }?.let { Genre(g.id, it) }
            },
        cast = credits?.cast.orEmpty().take(20).map { c ->
            CastMember(
                id = c.id,
                name = c.name?.trim().orEmpty().ifBlank { "Unknown" },
                character = c.character?.trim().orEmpty(),
                profilePath = c.profilePath
            )
        },
        videos = videos?.results.orEmpty()
            .filter { it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank() }
            .map { v ->
                VideoItem(
                    id = v.id ?: v.key.orEmpty(),
                    key = v.key.orEmpty(),
                    name = v.name?.trim().orEmpty().ifBlank { v.type ?: "Trailer" },
                    site = v.site.orEmpty(),
                    type = v.type.orEmpty(),
                    official = v.official == true
                )
            },
        similar = similar?.results.orEmpty()
            .filter { dto ->
                dto.genreIds.orEmpty().none { it in TmdbConstants.EXCLUDED_WEB_SERIES_GENRE_IDS }
            }
            .map { it.toDomain(MediaType.WEB_SERIES) }
            .filter { it.title.isNotBlank() }
            .take(15),
        seasons = seasons.orEmpty()
            .map { s ->
                SeasonSummary(
                    id = s.id,
                    seasonNumber = s.seasonNumber,
                    name = s.name?.trim().orEmpty().ifBlank { "Season ${s.seasonNumber}" },
                    episodeCount = s.episodeCount ?: 0,
                    airDate = s.airDate.orEmpty(),
                    posterPath = s.posterPath
                )
            }
            .sortedBy { it.seasonNumber },
        mediaType = MediaType.WEB_SERIES
    )
}
