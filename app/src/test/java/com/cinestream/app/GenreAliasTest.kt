package com.cinestream.app

import com.cinestream.app.data.repository.GenreAliases
import org.junit.Assert.assertEquals
import org.junit.Test

class GenreAliasTest {

    @Test
    fun resolvesSciFiAliasesToCatalogGenres() {
        val movieGenres = listOf("Action", "Comedy", "Science Fiction", "Drama")
        val seriesGenres = listOf("Action & Adventure", "Sci-Fi & Fantasy", "Crime")

        assertEquals("Science Fiction", GenreAliases.resolveMatchingGenre("Sci-Fi", movieGenres))
        assertEquals("Sci-Fi & Fantasy", GenreAliases.resolveMatchingGenre("Sci-Fi", seriesGenres))
        assertEquals("Action & Adventure", GenreAliases.resolveMatchingGenre("Action", seriesGenres))
    }
}
