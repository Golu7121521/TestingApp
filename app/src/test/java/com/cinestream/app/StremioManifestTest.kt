package com.cinestream.app

import com.cinestream.app.data.network.HttpClientProvider
import com.cinestream.app.data.network.StremioClient
import com.cinestream.app.model.StremioManifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StremioManifestTest {

    @Test
    fun parsesPolymorphicResourcesStringsAndObjects() {
        val sampleJson = """
            {
              "id": "org.nuvio.catalog",
              "version": "1.2.0",
              "name": "Nuvio Catalog Addon",
              "resources": [
                "catalog",
                {
                  "name": "meta",
                  "types": ["movie", "series"],
                  "idPrefixes": ["tt", "tmdb:"]
                },
                "stream"
              ],
              "catalogs": [
                {
                  "type": "movie",
                  "id": "trending",
                  "name": "Trending Movies",
                  "extra": [
                    { "name": "genre", "options": ["Action", "Science Fiction"] },
                    { "name": "search", "isRequired": false }
                  ]
                }
              ]
            }
        """.trimIndent()

        val manifest = HttpClientProvider.json.decodeFromString(StremioManifest.serializer(), sampleJson)
        assertEquals("Nuvio Catalog Addon", manifest.name)
        assertEquals(3, manifest.resources.size)
        assertTrue(manifest.supportsResource("catalog"))
        assertTrue(manifest.supportsResource("meta"))
        assertTrue(manifest.supportsResource("stream"))

        val metaResource = manifest.resources[1]
        assertEquals(listOf("movie", "series"), metaResource.types)
        assertEquals(listOf("tt", "tmdb:"), metaResource.idPrefixes)

        val catalog = manifest.catalogs.first()
        assertTrue(catalog.supportsSearch())
        assertEquals(listOf("Action", "Science Fiction"), catalog.allGenres())
    }

    @Test
    fun normalizesStremioAndHttpManifestUrls() {
        assertEquals(
            "https://catalog.nuvio.tv/manifest.json",
            StremioClient.normalizeManifestUrl("stremio://catalog.nuvio.tv/manifest.json")
        )
        assertEquals(
            "https://pipe.boringways.workers.dev/manifest.json",
            StremioClient.normalizeManifestUrl("https://pipe.boringways.workers.dev")
        )
    }
}
