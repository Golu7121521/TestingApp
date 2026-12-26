package com.neonreel.app.data.repository

import com.neonreel.app.data.local.LibraryDao
import com.neonreel.app.data.local.LibraryEntity
import com.neonreel.app.data.remote.TmdbApiService
import com.neonreel.app.data.remote.dto.TmdbMediaDto
import com.neonreel.app.data.remote.dto.VideoDto
import com.neonreel.app.domain.model.CastMember
import com.neonreel.app.domain.model.FeedCategory
import com.neonreel.app.domain.model.MediaDetails
import com.neonreel.app.domain.model.MediaItem
import com.neonreel.app.domain.model.MediaType
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow

class MediaRepository(
    private val api: TmdbApiService,
    private val libraryDao: LibraryDao
) {

    suspend fun getCategoryPage(category: FeedCategory, page: Int = 1): Pair<List<MediaItem>, Int> {
        val response = when (category) {
            FeedCategory.TRENDING_MOVIES -> api.getTrendingMovies(page)
            FeedCategory.POPULAR_MOVIES -> api.getPopularMovies(page)
            FeedCategory.TOP_RATED_MOVIES -> api.getTopRatedMovies(page)
            FeedCategory.UPCOMING_MOVIES -> api.getUpcomingMovies(page)
            FeedCategory.TRENDING_WEB_SERIES -> api.getTrendingWebSeries(page)
            FeedCategory.POPULAR_WEB_SERIES -> api.getPopularWebSeries(page)
            FeedCategory.TOP_RATED_WEB_SERIES -> api.getTopRatedWebSeries(page)
            FeedCategory.AIRING_TODAY_WEB_SERIES -> api.getAiringTodayWebSeries(page)
        }
        val items = response.results.mapNotNull { it.toDomain(category.mediaType) }
        return items to response.totalPages
    }

    suspend fun search(query: String, filter: MediaType?): List<MediaItem> = coroutineScope {
        val moviesDeferred = if (filter == null || filter == MediaType.MOVIE) {
            async { api.searchMovies(query).results.mapNotNull { it.toDomain(MediaType.MOVIE) } }
        } else null

        val seriesDeferred = if (filter == null || filter == MediaType.WEB_SERIES) {
            async { api.searchWebSeries(query).results.mapNotNull { it.toDomain(MediaType.WEB_SERIES) } }
        } else null

        val movies = moviesDeferred?.await().orEmpty()
        val series = seriesDeferred?.await().orEmpty()
        (movies + series).sortedByDescending { it.popularity }
    }

    suspend fun getDetails(mediaType: MediaType, id: Int): MediaDetails {
        return when (mediaType) {
            MediaType.MOVIE -> {
                val dto = api.getMovieDetails(id)
                val similarList = (dto.recommendations?.results.orEmpty() + dto.similar?.results.orEmpty())
                    .distinctBy { it.id }
                    .mapNotNull { it.toDomain(MediaType.MOVIE) }
                    .take(15)
                MediaDetails(
                    id = dto.id,
                    mediaType = MediaType.MOVIE,
                    title = dto.title.orEmpty().ifBlank { "Untitled Movie" },
                    overview = dto.overview.orEmpty().ifBlank { "No synopsis available." },
                    posterPath = dto.posterPath,
                    backdropPath = dto.backdropPath,
                    releaseDate = dto.releaseDate,
                    rating = dto.voteAverage ?: 0.0,
                    genres = dto.genres.map { it.name }.filter { it.isNotBlank() },
                    runtimeMinutes = dto.runtime?.takeIf { it > 0 },
                    numberOfSeasons = null,
                    numberOfEpisodes = null,
                    cast = dto.credits?.cast.orEmpty().take(15).map {
                        CastMember(
                            id = it.id,
                            name = it.name.orEmpty(),
                            character = it.character.orEmpty(),
                            profilePath = it.profilePath
                        )
                    },
                    similar = similarList,
                    trailerKey = selectBestTrailerKey(dto.videos?.results.orEmpty())
                )
            }
            MediaType.WEB_SERIES -> {
                val dto = api.getWebSeriesDetails(id)
                val similarList = (dto.recommendations?.results.orEmpty() + dto.similar?.results.orEmpty())
                    .distinctBy { it.id }
                    .mapNotNull { it.toDomain(MediaType.WEB_SERIES) }
                    .take(15)
                MediaDetails(
                    id = dto.id,
                    mediaType = MediaType.WEB_SERIES,
                    title = dto.name.orEmpty().ifBlank { "Untitled Web Series" },
                    overview = dto.overview.orEmpty().ifBlank { "No synopsis available." },
                    posterPath = dto.posterPath,
                    backdropPath = dto.backdropPath,
                    releaseDate = dto.firstAirDate,
                    rating = dto.voteAverage ?: 0.0,
                    genres = dto.genres.map { it.name }.filter { it.isNotBlank() },
                    runtimeMinutes = null,
                    numberOfSeasons = dto.numberOfSeasons?.takeIf { it > 0 },
                    numberOfEpisodes = dto.numberOfEpisodes?.takeIf { it > 0 },
                    cast = dto.credits?.cast.orEmpty().take(15).map {
                        CastMember(
                            id = it.id,
                            name = it.name.orEmpty(),
                            character = it.character.orEmpty(),
                            profilePath = it.profilePath
                        )
                    },
                    similar = similarList,
                    trailerKey = selectBestTrailerKey(dto.videos?.results.orEmpty())
                )
            }
        }
    }

    suspend fun getTrailerKey(mediaType: MediaType, id: Int): String? {
        val videos = when (mediaType) {
            MediaType.MOVIE -> api.getMovieVideos(id).results
            MediaType.WEB_SERIES -> api.getWebSeriesVideos(id).results
        }
        return selectBestTrailerKey(videos)
    }

    private fun selectBestTrailerKey(videos: List<VideoDto>): String? {
        val youtubeVideos = videos.filter {
            it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank()
        }
        if (youtubeVideos.isEmpty()) return null

        val scored = youtubeVideos.sortedByDescending { v ->
            var score = 0
            if (v.type.equals("Trailer", ignoreCase = true)) score += 100
            else if (v.type.equals("Teaser", ignoreCase = true)) score += 50
            if (v.official == true) score += 30
            if (v.iso6391.equals("en", ignoreCase = true)) score += 20
            score
        }
        return scored.firstOrNull()?.key
    }

    fun observeWatchlist(): Flow<List<LibraryEntity>> = libraryDao.observeWatchlist()
    fun observeFavorites(): Flow<List<LibraryEntity>> = libraryDao.observeFavorites()
    fun observeLibraryItem(id: Int, mediaType: MediaType): Flow<LibraryEntity?> =
        libraryDao.observeItem(id, mediaType.apiValue)

    suspend fun toggleWatchlist(item: MediaItem) {
        val existing = libraryDao.getItem(item.id, item.mediaType.apiValue)
        val newWatchlist = !(existing?.isWatchlist ?: false)
        val currentFav = existing?.isFavorite ?: false
        if (!newWatchlist && !currentFav) {
            libraryDao.delete(item.id, item.mediaType.apiValue)
        } else {
            libraryDao.upsert(
                LibraryEntity(
                    id = item.id,
                    mediaType = item.mediaType.apiValue,
                    title = item.title,
                    overview = item.overview,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    releaseDate = item.releaseDate,
                    rating = item.rating,
                    isWatchlist = newWatchlist,
                    isFavorite = currentFav,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun toggleFavorite(item: MediaItem) {
        val existing = libraryDao.getItem(item.id, item.mediaType.apiValue)
        val newFav = !(existing?.isFavorite ?: false)
        val currentWatchlist = existing?.isWatchlist ?: false
        if (!newFav && !currentWatchlist) {
            libraryDao.delete(item.id, item.mediaType.apiValue)
        } else {
            libraryDao.upsert(
                LibraryEntity(
                    id = item.id,
                    mediaType = item.mediaType.apiValue,
                    title = item.title,
                    overview = item.overview,
                    posterPath = item.posterPath,
                    backdropPath = item.backdropPath,
                    releaseDate = item.releaseDate,
                    rating = item.rating,
                    isWatchlist = currentWatchlist,
                    isFavorite = newFav,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun TmdbMediaDto.toDomain(forcedType: MediaType): MediaItem? {
        if (id <= 0) return null
        val resolvedTitle = when (forcedType) {
            MediaType.MOVIE -> title ?: name
            MediaType.WEB_SERIES -> name ?: title
        }?.trim().orEmpty()
        if (resolvedTitle.isBlank()) return null

        return MediaItem(
            id = id,
            mediaType = forcedType,
            title = resolvedTitle,
            overview = overview.orEmpty(),
            posterPath = posterPath,
            backdropPath = backdropPath,
            releaseDate = if (forcedType == MediaType.MOVIE) releaseDate else firstAirDate,
            rating = voteAverage ?: 0.0,
            popularity = popularity ?: 0.0
        )
    }
}
