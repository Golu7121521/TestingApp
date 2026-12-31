package com.cinestream.app.ui.player

import com.cinestream.app.data.model.MetaDetail
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.model.VideoEpisode
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class PlayerLaunchPayload(
    val detail: MetaDetail,
    val streams: List<StreamSource>,
    val initialStreamIndex: Int = 0,
    val season: Int? = null,
    val episode: Int? = null,
    val episodeTitle: String? = null,
    val episodesInSeason: List<VideoEpisode> = emptyList(),
    val startPositionMs: Long = 0L,
    val offline: androidx.media3.exoplayer.offline.DownloadRequest? = null
)

object PlayerLaunchStore {
    private val seq = AtomicLong(1L)
    private val payloads = ConcurrentHashMap<Long, PlayerLaunchPayload>()

    fun put(payload: PlayerLaunchPayload): Long {
        val id = seq.getAndIncrement()
        payloads[id] = payload
        return id
    }

    fun get(id: Long): PlayerLaunchPayload? = payloads[id]

    fun remove(id: Long) {
        payloads.remove(id)
    }
}
