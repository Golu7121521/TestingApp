package com.premiumnotes.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.premiumnotes.app.data.database.NoteEntity
import com.premiumnotes.app.ui.components.NoteCard
import com.premiumnotes.app.ui.theme.PremiumNotesTheme
import org.junit.Rule
import org.junit.Test

class NoteCardUiTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun noteCard_displaysTitleAndContent() {
        composeTestRule.setContent {
            PremiumNotesTheme {
                NoteCard(
                    note = NoteEntity(id = 1L, title = "Project Plan", content = "Finish Compose UI"),
                    categoryName = "Work",
                    onClick = {}
                )
            }
        }
        composeTestRule.onNodeWithText("Project Plan").assertIsDisplayed()
        composeTestRule.onNodeWithText("Finish Compose UI").assertIsDisplayed()
        composeTestRule.onNodeWithText("Work").assertIsDisplayed()
    }
}
