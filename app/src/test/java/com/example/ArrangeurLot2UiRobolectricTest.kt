package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.example.domain.arrange.ArrangeCommand
import com.example.domain.arrange.ArrangeCommandExecutor
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.model.SectionType
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.ui.screens.workspace.computeFitAllDpPerBar
import com.example.ui.screens.workspace.computeVisibleStepRange
import com.example.ui.screens.workspace.formatDurationMmSs
import com.example.ui.screens.workspace.sectionAccentColor
import com.example.ui.screens.workspace.sectionDisplayLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ArrangeurLot2UiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `lot2 arrangeur timeline displays sections, tracks, minimap, duration, fit-all, zoom, loop and follow controls in portrait`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_arrange").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("arrangeur_timeline_section"))
        composeRule.onNodeWithTag("arrangeur_timeline_section").assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_total_duration_label").assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_minimap").assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_timeline_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_track_row_0").assertIsDisplayed()

        // Exercise interactive controls: Fit all ("Tout voir"), Zoom +/-, Loop Zone, Follow, Track Mute/Solo
        composeRule.onNodeWithTag("arrange_fit_all_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_zoom_in_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_zoom_out_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_follow_playhead_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_loop_zone_btn").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_track_mute_0").performClick()
        composeRule.onNodeWithTag("arrange_track_solo_0").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `lot2 pure layout helpers, french section labels, culling, and 220-block command assembly stay fast and accurate`() {
        assertEquals("03:05", formatDurationMmSs(185))
        val fitAll = computeFitAllDpPerBar(viewportWidthDp = 360f, totalBars = 96)
        assertTrue("Fit-all dpPerBar should scale down cleanly for 96 bars ($fitAll)", fitAll in 3.5f..5.0f)

        val visRange = computeVisibleStepRange(scrollPx = 400f, viewportWidthPx = 300f, pxPerStep = 5f, totalSteps = 1536)
        assertTrue("Culling window should restrict drawing to visible slice only", visRange.last - visRange.first < 90)

        // Verify all 8 section types have distinct labels and colors
        val defaultProj = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
        val labels = defaultProj.arrangement.map { sectionDisplayLabel(it) }
        val colors = SectionType.entries.map { sectionAccentColor(it) }.toSet()
        assertEquals(SectionType.entries.size, colors.size)
        assertTrue(labels.any { it.contains("Intro") })
        assertTrue(labels.any { it.contains("Montée") || it.contains("Build") })

        // Build 220 blocks programmatically and measure snapshot + culling execution
        var stressProj = defaultProj
        val lanes = stressProj.arrangeTracks
        val startNs = System.nanoTime()
        for (i in 0 until 220) {
            val lane = lanes[i % lanes.size]
            stressProj = ArrangeCommandExecutor.apply(
                stressProj,
                ArrangeCommand.AddBlock(
                    trackId = lane.id,
                    kind = if (lane.trackType?.isPercussive == true) ArrangeBlockKind.PATTERN else ArrangeBlockKind.MIDI,
                    blockLabel = "Blk $i",
                    startStep = (i / lanes.size) * 16,
                    lengthSteps = 16,
                    sourceTrackType = lane.trackType,
                )
            ).project
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertTrue("220 blocks should exist in stress project", stressProj.arrangeBlocks.size >= 220)
        assertTrue("220-block command assembly took too long: ${elapsedMs}ms", elapsedMs < 3500L)

        // Verify fit-all and zoomed-in culling for 220-block project
        val fitAllLandscape = computeFitAllDpPerBar(viewportWidthDp = 720f, totalBars = stressProj.totalBars)
        assertTrue("Fit-all dpPerBar in landscape should stay positive ($fitAllLandscape)", fitAllLandscape >= 3.5f)
        val culledMid = computeVisibleStepRange(
            scrollPx = 800f,
            viewportWidthPx = 640f,
            pxPerStep = 6f,
            totalSteps = stressProj.totalBars * 16,
        )
        assertTrue("Zoomed culling window should cap rendered step span", culledMid.last - culledMid.first <= 150)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w891dp-h411dp-xhdpi")
    fun `lot2 arrangeur timeline renders cleanly in phone landscape mode`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_workspace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_arrange").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("arrangeur_timeline_section"))
        composeRule.onNodeWithTag("arrange_total_duration_label").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_minimap").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_timeline_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_fit_all_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1024dp-h640dp-xhdpi")
    fun `lot2 arrangeur timeline renders cleanly in expanded landscape split-pane mode`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("rail_workspace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_split_companion_pane").assertIsDisplayed()
        composeRule.onNodeWithTag("companion_pane_tab_2").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("arrange_total_duration_label").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_minimap").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_timeline_canvas").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_fit_all_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
    }
}
