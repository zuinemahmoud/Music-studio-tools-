package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityNavigationRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `navigates across all 5 studio tabs and opens smart context popup cleanly`() {
        composeRule.waitForIdle()

        // Home is displayed initially with quick hub FAB
        composeRule.onNodeWithTag("global_quick_hub_fab").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_home").assertIsDisplayed()

        // Switch to AI Director
        composeRule.onNodeWithTag("nav_director").performClick()
        composeRule.waitForIdle()

        // Switch to Studio Workspace
        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()

        // Switch to Create Studio (Lyrics / Covers / Scripts)
        composeRule.onNodeWithTag("nav_create").performClick()
        composeRule.waitForIdle()

        // Switch to Settings (Mode A / Mode B / Themes / Portable Profile)
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Fournisseurs IA & Réglages").assertIsDisplayed()

        // Open global Smart Context Popup via FAB
        composeRule.onNodeWithTag("global_quick_hub_fab").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_context_popup_dialog").assertIsDisplayed()
    }
}
