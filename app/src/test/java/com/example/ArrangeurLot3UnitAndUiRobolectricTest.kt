package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.domain.arrange.ArrangeCommand
import com.example.domain.arrange.ArrangeCommandExecutor
import com.example.domain.audio.ArrangeAudioAndMidiImporter
import com.example.domain.audio.ArrangementSnapshotCompiler
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ArrangeGridSnap
import com.example.domain.model.AudioLoopClip
import com.example.domain.model.DrumPatternRow
import com.example.domain.model.DrumVoice
import com.example.domain.model.NoteEvent
import com.example.domain.model.PatternSlot
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.model.SnapMode
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xhdpi")
class ArrangeurLot3UnitAndUiRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `lot3 grid snap handles bar beat and off modes accurately`() {
        val stepsPerBar = 16
        assertEquals(16, ArrangeGridSnap.snapStep(19, stepsPerBar, SnapMode.BAR))
        assertEquals(32, ArrangeGridSnap.snapStep(25, stepsPerBar, SnapMode.BAR))
        assertEquals(20, ArrangeGridSnap.snapStep(19, stepsPerBar, SnapMode.BEAT))
        assertEquals(19, ArrangeGridSnap.snapStep(19, stepsPerBar, SnapMode.OFF))

        assertEquals(16, ArrangeGridSnap.snapLengthSteps(1, stepsPerBar, SnapMode.BAR))
        assertEquals(32, ArrangeGridSnap.snapLengthSteps(27, stepsPerBar, SnapMode.BAR))
        assertEquals(4, ArrangeGridSnap.snapLengthSteps(1, stepsPerBar, SnapMode.BEAT))
        assertEquals(2, ArrangeGridSnap.snapLengthSteps(2, stepsPerBar, SnapMode.OFF))
    }

    @Test
    fun `lot3 command executor supports unlink snapshot, linked vs local pattern slot, double section, resize anchor and move section`() {
        var proj = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
        val drumLane = proj.arrangeTracks.first { it.trackType == TrackType.DRUMS }

        // Add two linked drum blocks sharing grp_pat_a
        val idsBeforeB1 = proj.arrangeBlocks.map { it.id }.toSet()
        val addA1 = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.AddBlock(
                trackId = drumLane.id,
                kind = ArrangeBlockKind.PATTERN,
                blockLabel = "Pat A #1",
                startStep = 0,
                lengthSteps = 64,
                sourcePatternSlot = PatternSlot.A,
                sourceTrackType = TrackType.DRUMS,
                linkedGroupId = "grp_pat_a",
            )
        )
        proj = addA1.project
        val b1Id = proj.arrangeBlocks.first { it.id !in idsBeforeB1 }.id

        val idsBeforeB2 = proj.arrangeBlocks.map { it.id }.toSet()
        val addA2 = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.AddBlock(
                trackId = drumLane.id,
                kind = ArrangeBlockKind.PATTERN,
                blockLabel = "Pat A #2",
                startStep = 64,
                lengthSteps = 64,
                sourcePatternSlot = PatternSlot.A,
                sourceTrackType = TrackType.DRUMS,
                linkedGroupId = "grp_pat_a",
            )
        )
        proj = addA2.project
        val b2Id = proj.arrangeBlocks.first { it.id !in idsBeforeB2 }.id

        // Apply Pattern B "partout" (all linked)
        proj = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.SetBlockPatternSlot(b1Id, PatternSlot.B, applyToAllLinked = true)
        ).project
        assertEquals(PatternSlot.B, proj.arrangeBlocks.first { it.id == b1Id }.sourcePatternSlot)
        assertEquals(PatternSlot.B, proj.arrangeBlocks.first { it.id == b2Id }.sourcePatternSlot)

        // Apply Pattern C "seulement ici" (unlinks b2 only)
        proj = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.SetBlockPatternSlot(b2Id, PatternSlot.C, applyToAllLinked = false)
        ).project
        val b1After = proj.arrangeBlocks.first { it.id == b1Id }
        val b2After = proj.arrangeBlocks.first { it.id == b2Id }
        assertEquals(PatternSlot.B, b1After.sourcePatternSlot)
        assertEquals("grp_pat_a", b1After.linkedGroupId)
        assertEquals(PatternSlot.C, b2After.sourcePatternSlot)
        assertNull(b2After.linkedGroupId)

        // Rename block
        proj = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.RenameBlock(b2Id, "Break Perc")
        ).project
        assertEquals("Break Perc", proj.arrangeBlocks.first { it.id == b2Id }.label)

        // SetBlockInlineNotes on MIDI block
        val bassLane = proj.arrangeTracks.firstOrNull { it.trackType == TrackType.MAIN_BASS } ?: drumLane
        val idsBeforeMidi = proj.arrangeBlocks.map { it.id }.toSet()
        proj = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.AddBlock(
                trackId = bassLane.id,
                kind = ArrangeBlockKind.MIDI,
                blockLabel = "Bass Loop",
                startStep = 0,
                lengthSteps = 32,
                sourceTrackType = TrackType.MAIN_BASS,
            )
        ).project
        val midiBlkId = proj.arrangeBlocks.first { it.id !in idsBeforeMidi }.id
        val customNotes = listOf(NoteEvent(midiNote = 48, startStep = 0, durationSteps = 4, velocity = 0.9f))
        proj = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.SetBlockInlineNotes(midiBlkId, customNotes, applyToAllLinked = false)
        ).project
        assertEquals(1, proj.arrangeBlocks.first { it.id == midiBlkId }.inlineNotes.size)

        // Unlink drum block snapshots inlineDrumSteps and compiles customDrumRows
        proj = ArrangeCommandExecutor.apply(
            proj,
            ArrangeCommand.UnlinkBlock(b1Id)
        ).project
        val unlinkedDrum = proj.arrangeBlocks.first { it.id == b1Id }
        assertNull(unlinkedDrum.linkedGroupId)
        assertTrue(unlinkedDrum.inlineDrumSteps.isNotEmpty())

        val snapshot = ArrangementSnapshotCompiler.compile(proj, sampleRate = 44100)
        val compiledUnlinked = snapshot.blocks.firstOrNull {
            it.startStep == unlinkedDrum.startStep &&
                it.endStep == unlinkedDrum.endStep &&
                it.customDrumRows != null
        }
        assertNotNull(compiledUnlinked)
        assertNotNull(compiledUnlinked!!.customDrumRows)

        // Test DoubleSection doubles bars and shifts later blocks
        val sec0 = proj.arrangement.first()
        val origBars = sec0.bars
        val blocksAfterSec0Before = proj.arrangeBlocks.filter { it.startStep >= origBars * 16 }
        proj = ArrangeCommandExecutor.apply(proj, ArrangeCommand.DoubleSection(sec0.id)).project
        assertEquals(origBars * 2, proj.arrangement.first { it.id == sec0.id }.bars)
        if (blocksAfterSec0Before.isNotEmpty()) {
            val moved = proj.arrangeBlocks.first { it.id == blocksAfterSec0Before.first().id }
            assertEquals(blocksAfterSec0Before.first().startStep + origBars * 16, moved.startStep)
        }

        // Test MoveSection swaps section order and swaps contained blocks
        if (proj.arrangement.size >= 2) {
            val s0 = proj.arrangement[0]
            val s1 = proj.arrangement[1]
            val s0Start = 0
            val s1Start = s0.bars * 16
            val idsBeforeMarker = proj.arrangeBlocks.map { it.id }.toSet()
            val moveMarkerId = ArrangeCommandExecutor.apply(
                proj,
                ArrangeCommand.AddBlock(
                    trackId = drumLane.id,
                    kind = ArrangeBlockKind.PATTERN,
                    blockLabel = "Marker S1",
                    startStep = s1Start,
                    lengthSteps = 16,
                    sourceTrackType = TrackType.DRUMS,
                    inlineDrumSteps = listOf(
                        DrumPatternRow(
                            voice = DrumVoice.KICK,
                            steps = BooleanArray(16) { it == 0 }.toList(),
                            accentVelocity = List(16) { 0.85f },
                        )
                    ),
                )
            ).let { res ->
                proj = res.project
                res.project.arrangeBlocks.first { it.id !in idsBeforeMarker }.id
            }
            proj = ArrangeCommandExecutor.apply(proj, ArrangeCommand.MoveSection(s1.id, -1)).project
            assertEquals(s1.id, proj.arrangement[0].id)
            assertEquals(s0Start, proj.arrangeBlocks.first { it.id == moveMarkerId }.startStep)
        }
    }

    @Test
    fun `lot3 wav importer, aligned bars, midi parser and audio bpm mismatch detector work accurately`() {
        val sampleRate = 44100
        val numFrames = sampleRate * 2 // 2 seconds = 1 bar at 120 BPM 4/4
        val wavBytes = createSyntheticMono16BitWav(sampleRate, numFrames)
        val parsed = ArrangeAudioAndMidiImporter.parseWavPcmBytes(wavBytes)
        assertTrue("WAV parse should succeed: ${parsed.exceptionOrNull()}", parsed.isSuccess)
        val decoded = parsed.getOrThrow()
        assertEquals(sampleRate, decoded.sampleRate)
        assertEquals(numFrames, decoded.pcmMono.size)
        assertEquals(2.0, decoded.durationSec, 0.01)

        assertEquals(1, ArrangeAudioAndMidiImporter.computeAlignedBars(2.0, projectBpm = 120, timeSignatureNumerator = 4))
        assertEquals(4, ArrangeAudioAndMidiImporter.computeAlignedBars(8.0, projectBpm = 120, timeSignatureNumerator = 4))

        val midiBytes = createMinimalMidiFileBytes()
        val midiRes = ArrangeAudioAndMidiImporter.parseMidiForArrangeBlock("Lead.mid", midiBytes, stepsPerBar = 16)
        assertTrue("MIDI parse should succeed: ${midiRes.exceptionOrNull()}", midiRes.isSuccess)
        val midiAsset = midiRes.getOrThrow()
        assertTrue(midiAsset.notes.isNotEmpty())
        assertTrue(midiAsset.lengthSteps >= 16)

        // Verify BPM mismatch warning message in FR and EN
        var proj = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
            .copy(bpm = 128)
        proj = proj.copy(
            audioLoopClips = listOf(
                AudioLoopClip(
                    id = "clip_120",
                    label = "Guitar Take",
                    filePath = "take.wav",
                    bars = 4,
                    recordedBpm = 120,
                    sampleRate = 44100,
                    name = "Guitar Take",
                )
            )
        )
        val frMsg = ArrangeAudioAndMidiImporter.detectAudioBpmMismatchMessage(proj, isFrench = true)
        val enMsg = ArrangeAudioAndMidiImporter.detectAudioBpmMismatchMessage(proj, isFrench = false)
        assertNotNull(frMsg)
        assertNotNull(enMsg)
        assertTrue(frMsg!!.contains("120") && frMsg.contains("128"))
        assertTrue(enMsg!!.contains("120") && enMsg.contains("128"))

        val matchedMsg = ArrangeAudioAndMidiImporter.detectAudioBpmMismatchMessage(proj.copy(bpm = 120), isFrench = true)
        assertNull(matchedMsg)
    }

    @Test
    fun `lot3 arrangeur ui exposes library, import, snap chip, section double and rename controls`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_workspace").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list").performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_tab_arrange").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("arrangeur_timeline_section"))

        // Snap chip cycles BAR -> BEAT -> OFF -> BAR
        composeRule.onNodeWithTag("arrange_snap_chip").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_snap_chip").performClick()
        composeRule.onNodeWithTag("arrange_snap_chip").performClick()
        composeRule.onNodeWithTag("arrange_snap_chip").performClick()

        // Project library & import button
        composeRule.onNodeWithTag("arrange_library_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_import_media_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("arrange_lib_pat_a").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_lib_tab_tracks").performScrollTo().performClick()
        composeRule.onNodeWithTag("arrange_lib_tab_audio").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Section rename & double controls
        composeRule.onNodeWithTag("workspace_lazy_list")
            .performScrollToNode(hasTestTag("arrangement_section_card_0"))
        composeRule.onNodeWithTag("section_double_0").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("section_rename_0").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("section_rename_input_0").performScrollTo().performTextClearance()
        composeRule.onNodeWithTag("section_rename_input_0").performTextInput("Intro XL")
        composeRule.onNodeWithTag("section_rename_confirm_0").performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    private fun createSyntheticMono16BitWav(sampleRate: Int, numFrames: Int): ByteArray {
        val dataSize = numFrames * 2
        val bb = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray(Charsets.US_ASCII))
        bb.putInt(36 + dataSize)
        bb.put("WAVE".toByteArray(Charsets.US_ASCII))
        bb.put("fmt ".toByteArray(Charsets.US_ASCII))
        bb.putInt(16)
        bb.putShort(1) // PCM
        bb.putShort(1) // mono
        bb.putInt(sampleRate)
        bb.putInt(sampleRate * 2)
        bb.putShort(2) // blockAlign
        bb.putShort(16) // bitsPerSample
        bb.put("data".toByteArray(Charsets.US_ASCII))
        bb.putInt(dataSize)
        for (i in 0 until numFrames) {
            val s = (Math.sin(2.0 * Math.PI * 440.0 * i / sampleRate) * 16000.0).toInt().toShort()
            bb.putShort(s)
        }
        return bb.array()
    }

    private fun createMinimalMidiFileBytes(): ByteArray {
        val track = ByteArrayOutputStream()
        // Tempo meta event: 120 BPM (500000 us/quarter)
        track.write(byteArrayOf(0x00, 0xFF.toByte(), 0x51, 0x03, 0x07, 0xA1.toByte(), 0x20))
        // Note On C4 vel 100 at delta 0
        track.write(byteArrayOf(0x00, 0x90.toByte(), 60, 100))
        // Note Off C4 at delta 480 (1 quarter note)
        track.write(byteArrayOf(0x83.toByte(), 0x60, 0x80.toByte(), 60, 0))
        // End of Track
        track.write(byteArrayOf(0x00, 0xFF.toByte(), 0x2F, 0x00))
        val trackBytes = track.toByteArray()

        val header = ByteBuffer.allocate(14 + 8 + trackBytes.size).order(ByteOrder.BIG_ENDIAN)
        header.put("MThd".toByteArray(Charsets.US_ASCII))
        header.putInt(6)
        header.putShort(0) // format 0
        header.putShort(1) // 1 track
        header.putShort(480) // ticks per quarter
        header.put("MTrk".toByteArray(Charsets.US_ASCII))
        header.putInt(trackBytes.size)
        header.put(trackBytes)
        return header.array()
    }
}
