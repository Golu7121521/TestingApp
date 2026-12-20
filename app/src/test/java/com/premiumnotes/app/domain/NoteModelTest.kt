package com.premiumnotes.app.domain

import com.premiumnotes.app.domain.model.Note
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteModelTest {

    private fun noteWith(content: String) = Note(
        id = 1, title = "", content = content, colorArgb = 0xFFFFFFFF, categoryId = null,
        isPinned = false, isArchived = false, isTrashed = false, createdAt = 0, updatedAt = 0
    )

    @Test
    fun wordCountIgnoresExtraWhitespace() {
        assertEquals(3, noteWith("  one   two\nthree  ").wordCount)
    }

    @Test
    fun emptyContentHasZeroWords() {
        assertEquals(0, noteWith("   ").wordCount)
    }

    @Test
    fun charCountCountsAllCharacters() {
        assertEquals(5, noteWith("hello").charCount)
    }
}
