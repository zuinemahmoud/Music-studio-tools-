package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class V27StudioUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `v27 live audio loop card, midi hardware card, piano zoom velocity, transitions, and compact mode work`() {
        composeRule.waitForIdle()

        // 1. Mini transport metronome button is accessible globally
        composeRule.onNodeWithTag("persistent_mini_transport_bar").assertIsDisplayed()
        composeRule.waitForIdle()

        // 2. Navigate to Studio Workspace -> Live tab: AudioLoopTrackCard & MidiHardwareCard
        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_live").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("audio_loop_track_card"))
        composeRule.onNodeWithTag("audio_loop_track_card").assertIsDisplayed()
        composeRule.onNodeWithTag("audio_metronome_toggle_btn").performClick()
        composeRule.onNodeWithTag("audio_countin_toggle_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("midi_hardware_card"))
        composeRule.onNodeWithTag("midi_hardware_card").assertIsDisplayed()
        composeRule.onNodeWithTag("midi_scan_btn").performClick()
        composeRule.waitForIdle()

        // 3. Piano Roll Zoom, Octave switch, and Velocity Draw Lane
        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_piano_roll").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("piano_zoom_in_btn"))
        composeRule.onNodeWithTag("piano_zoom_in_btn").performClick()
        composeRule.onNodeWithTag("piano_octave_2").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("piano_velocity_draw_lane"))
        composeRule.onNodeWithTag("piano_velocity_draw_lane").assertIsDisplayed()

        // 4. Arrange tab AI Transitions & Fills button
        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_arrange").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("arrange_ai_transitions_btn"))
        composeRule.onNodeWithTag("arrange_ai_transitions_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // 5. Compact Studio Mode hides advanced FX / compressor cards in Mix & Export
        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_mix_export").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("master_comp_limiter_card"))
        composeRule.onNodeWithTag("master_comp_limiter_card").assertIsDisplayed()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(2)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_compact_mode_chip").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(
            "Compact Studio Mode should hide advanced Master Compressor / Limiter card",
            composeRule.onAllNodesWithTag("master_comp_limiter_card").fetchSemanticsNodes().isEmpty(),
        )
    }
}
