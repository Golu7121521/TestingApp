package com.premiumnotes.app

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.waitUntil
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Basic UI checks for core flows. Runs on a device or emulator via connectedDebugAndroidTest. */
@RunWith(AndroidJUnit4::class)
class HomeUiTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenShowsAfterSplash() {
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithText("Notes").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Notes").assertIsDisplayed()
    }

    @Test
    fun newNoteFabOpensEditor() {
        rule.waitUntil(timeoutMillis = 10_000) {
            rule.onAllNodesWithContentDescription("Create new note").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Create new note").performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithContentDescription("Back").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Back").assertIsDisplayed()
    }
}
