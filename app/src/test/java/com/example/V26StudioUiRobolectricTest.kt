package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class V26StudioUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `persistent mini transport bar stays docked across tabs and undo history sheet works`() {
        composeRule.waitForIdle()

        // Mini transport bar visible on Home
        composeRule.onNodeWithTag("persistent_mini_transport_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("mini_transport_play_btn").assertIsDisplayed()

        // Bump BPM via mini transport bar so an undo entry is recorded
        composeRule.onNodeWithTag("mini_transport_bpm_plus").performClick()
        composeRule.waitForIdle()

        // Open Undo History Bottom Sheet from mini transport bar
        composeRule.onNodeWithTag("mini_transport_history_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("undo_history_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("undo_history_item_0").performClick()
        composeRule.waitForIdle()

        // Switch to AI Director and scroll LazyColumn to trigger AI section generation
        composeRule.onNodeWithTag("nav_director").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("persistent_mini_transport_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("director_lazy_list")
            .performScrollToNode(hasTestTag("director_ai_section_gen_card"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("director_ai_sec_drop").performClick()
        composeRule.waitForIdle()

        // Switch to Studio Workspace: Mix & Export EQ toggle and Samples Slicer
        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("persistent_mini_transport_bar").assertIsDisplayed()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_mix_export").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("console_drums_eq_toggle"))
        composeRule.onNodeWithTag("console_drums_eq_toggle").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("console_drums_eq_drawer").assertIsDisplayed()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_samples").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("sample_slicer_card"))
        composeRule.onNodeWithTag("sample_slicer_card").assertIsDisplayed()
        composeRule.onNodeWithTag("slicer_demo_break_btn").performClick()
        composeRule.waitForIdle()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h600dp-xhdpi")
    fun `wide tablet viewport displays split pane companion rack in studio workspace`() {
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rail_workspace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_split_companion_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("companion_pane_tab_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("companion_pane_tab_2").performClick()
        composeRule.waitForIdle()
    }
}
