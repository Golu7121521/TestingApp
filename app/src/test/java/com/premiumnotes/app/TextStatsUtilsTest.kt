package com.premiumnotes.app

import com.premiumnotes.app.utilities.TextStatsUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class TextStatsUtilsTest {
    @Test
    fun compute_returnsZeroForEmptyText() {
        val stats = TextStatsUtils.compute("", "")
        assertEquals(0, stats.words)
        assertEquals(0, stats.characters)
    }

    @Test
    fun compute_countsWordsAndCharactersAccurately() {
        val stats = TextStatsUtils.compute("Meeting Notes", "Discuss Q3 roadmap")
        assertEquals(5, stats.words)
        assertEquals(31, stats.characters)
    }
}
