package com.premiumnotes.app

import com.premiumnotes.app.data.database.Converters
import com.premiumnotes.app.domain.model.ChecklistItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun checklistRoundTrip_preservesItems() {
        val original = listOf(
            ChecklistItem(id = "1", text = "Buy groceries", isChecked = true),
            ChecklistItem(id = "2", text = "Prepare slides", isChecked = false)
        )
        val encoded = converters.fromChecklist(original)
        val decoded = converters.toChecklist(encoded)
        assertEquals(original, decoded)
    }
}
