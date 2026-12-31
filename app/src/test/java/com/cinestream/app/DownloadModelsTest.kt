package com.cinestream.app

import com.cinestream.app.data.download.DownloadEntry
import com.cinestream.app.data.download.DownloadMeta
import com.cinestream.app.data.model.StreamSource
import com.cinestream.app.data.network.NetworkClient
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadModelsTest {

    private fun sampleStream() = StreamSource(
        name = "Test 1080p",
        url = "https://cdn.example.com/video.mp4",
        quality = "1080p",
        type = "mp4",
        providerName = "TestProv"
    )

    @Test
    fun downloadMetaKeyAndJsonRoundTripWork() {
        val movieMeta = DownloadMeta(
            metaId = "tt0137523",
            type = "movie",
            name = "Fight Club",
            stream = sampleStream()
        )
        assertEquals("tt0137523", movieMeta.key)

        val epMeta = DownloadMeta(
            metaId = "tt0903747",
            type = "series",
            name = "Breaking Bad",
            season = 1,
            episode = 3,
            episodeTitle = "...And the Bag's in the River",
            stream = sampleStream()
        )
        assertEquals("tt0903747:1:3", epMeta.key)

        val encoded = NetworkClient.json.encodeToString(epMeta)
        val decoded = NetworkClient.json.decodeFromString<DownloadMeta>(encoded)
        assertEquals(epMeta.key, decoded.key)
        assertEquals(epMeta.episodeTitle, decoded.episodeTitle)
        assertEquals(epMeta.stream.url, decoded.stream.url)
    }

    @Test
    fun downloadProgressFractionHandlesPercentAndContentLength() {
        assertEquals(1.0f, DownloadEntry.computeProgressFraction(true, 10f, 100L, 1000L), 0.001f)
        assertEquals(0.45f, DownloadEntry.computeProgressFraction(false, 45f, 100L, 1000L), 0.001f)
        assertEquals(0.25f, DownloadEntry.computeProgressFraction(false, -1f, 250L, 1000L), 0.001f)
        assertEquals(0.0f, DownloadEntry.computeProgressFraction(false, -1f, 250L, -1L), 0.001f)
    }
}
