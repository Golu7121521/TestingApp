package com.cinestream.app

import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.data.stream.StreamManager
import com.cinestream.app.model.AppSettings
import com.cinestream.app.model.PreferredAudio
import com.cinestream.app.model.PreferredQuality
import com.cinestream.app.model.ResolvedStream
import com.cinestream.app.model.StreamFormat
import com.cinestream.app.model.StreamQuality
import com.cinestream.app.model.StremioRawStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamScoringTest {

    @Test
    fun filtersOutExternalDonationAndHtmlWrapperLinks() {
        val donationOnly = StremioRawStream(
            name = "Support Us",
            externalUrl = "https://example.com/donate"
        )
        val htmlWrapper = StremioRawStream(
            name = "Watch Online",
            url = "https://example.com/embed/movie.html"
        )
        val validTorrent = StremioRawStream(
            name = "Pipe 1080p",
            description = "Movie.2024.1080p.WEB-DL.HIN.ENG.4.2 GB",
            infoHash = "0123456789abcdef0123456789abcdef01234567",
            fileIdx = 0
        )

        assertNull(StremioClient.parseRawStremioStream("HdHub", donationOnly))
        assertNull(StremioClient.parseRawStremioStream("HdHub", htmlWrapper))

        val parsed = StremioClient.parseRawStremioStream("Pipe", validTorrent)
        assertNotNull(parsed)
        assertEquals(StreamQuality.FHD_1080P, parsed!!.quality)
        assertEquals(StreamFormat.TORRENT, parsed.format)
        assertTrue(parsed.magnetUri!!.startsWith("magnet:?xt=urn:btih:"))
    }

    @Test
    fun ranksPreferredQualityInstantHlsAndExactEpisodeMatchHighest() {
        val settings = AppSettings(
            preferredQuality = PreferredQuality.FHD_1080P,
            preferredAudio = PreferredAudio.ENGLISH
        )
        val hlsExact = ResolvedStream(
            id = "1",
            providerName = "HdHub",
            title = "Show S02E04 1080p ENG",
            url = "https://cdn.example.com/video.m3u8",
            quality = StreamQuality.FHD_1080P,
            format = StreamFormat.HLS,
            languageTag = "ENG"
        )
        val wrongEpisode = ResolvedStream(
            id = "2",
            providerName = "HdHub",
            title = "Show S02E05 4K 2160p",
            url = "https://cdn.example.com/wrong.mp4",
            quality = StreamQuality.UHD_4K,
            format = StreamFormat.MP4
        )
        val torrentExact = ResolvedStream(
            id = "3",
            providerName = "Pipe",
            title = "Show S02E04 1080p",
            infoHash = "abcdef0123456789abcdef0123456789abcdef01",
            quality = StreamQuality.FHD_1080P,
            format = StreamFormat.TORRENT
        )

        val ranked = StreamManager.rankAndDeduplicate(
            rawStreams = listOf(wrongEpisode, torrentExact, hlsExact),
            settings = settings,
            season = 2,
            episode = 4
        )

        assertEquals("1", ranked.first().id)
        assertEquals("2", ranked.last().id)
    }
}
