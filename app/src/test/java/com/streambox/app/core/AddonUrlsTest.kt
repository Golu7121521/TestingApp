package com.streambox.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AddonUrlsTest {
    @Test
    fun acceptsHttpsAndLocalHttpManifests() {
        assertEquals("https://a.example/manifest.json", AddonUrls.normalizeManifestUrl(" https://a.example/manifest.json "))
        assertEquals("https://a.example/x/manifest.json", AddonUrls.normalizeManifestUrl("stremio://a.example/x/manifest.json"))
        assertEquals("http://192.168.1.5:7000/manifest.json", AddonUrls.normalizeManifestUrl("http://192.168.1.5:7000/manifest.json"))
    }

    @Test
    fun rejectsBadManifests() {
        assertNull(AddonUrls.normalizeManifestUrl("http://a.example/manifest.json"))
        assertNull(AddonUrls.normalizeManifestUrl("https://a.example/other.json"))
        assertNull(AddonUrls.normalizeManifestUrl("not a url"))
    }

    @Test
    fun onlyDirectWebLinksArePlayable() {
        assertTrue(AddonUrls.isPlayableUrl("https://a.example/v.mp4"))
        assertFalse(AddonUrls.isPlayableUrl("magnet:?xt=urn:btih:abc"))
        assertFalse(AddonUrls.isPlayableUrl("https://a.example/v.torrent"))
        assertFalse(AddonUrls.isPlayableUrl("file:///sdcard/v.mp4"))
    }

    @Test
    fun buildsStreamUrls() {
        assertEquals(
            "https://a.example/x/stream/series/tt1:2:3.json",
            AddonUrls.streamUrl("https://a.example/x/manifest.json", "series", "tt1:2:3")
        )
    }
}
