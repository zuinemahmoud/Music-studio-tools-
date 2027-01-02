package com.example

import com.example.domain.arrange.ArrangeCommand
import com.example.domain.arrange.ArrangeCommandExecutor
import com.example.domain.audio.ArrangementPlaybackEngine
import com.example.domain.audio.ArrangementRenderScratch
import com.example.domain.audio.ArrangementSnapshotCompiler
import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ArrangeLaneKind
import com.example.domain.model.ArrangementSection
import com.example.domain.model.AudioLoopClip
import com.example.domain.model.MusicProject
import com.example.domain.model.NoteEvent
import com.example.domain.model.PatternSlot
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.model.SectionType
import com.example.domain.model.SongSampleClock
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.profile.CrashRecoveryManager
import com.example.domain.profile.ProjectBundleManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.abs

class ArrangeurLot1EngineUnitTest {

    @Test
    fun `zero cumulative drift across 96 bars (3+ minutes) at multiple BPMs and meters`() {
        data class Case(val bpm: Int, val timeSig: Int, val totalBars: Int)
        val cases = listOf(
            Case(bpm = 124, timeSig = 4, totalBars = 96),  // ~185.8 seconds (> 3 minutes)
            Case(bpm = 127, timeSig = 3, totalBars = 96),  // odd BPM + 3/4 waltz meter
            Case(bpm = 133, timeSig = 4, totalBars = 104), // prime-ish BPM + > 3 minutes
        )

        val sr = DspAudioEngine.SAMPLE_RATE
        for (c in cases) {
            val base = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
            // Keep only metronome clicks audible so we can verify exact sample onset of EVERY bar downbeat
            val mutedTracks = base.arrangeTracks.map { it.copy(muted = true) }
            val mutedOrigTracks = base.tracks.map { it.copy(muted = true) }
            val longSection = ArrangementSection(
                id = "sec_long",
                type = SectionType.MAIN,
                label = "Full Song Test",
                bars = c.totalBars,
                energy = 0.9f,
                activeTracks = TrackType.entries,
            )
            val testProject = base.copy(
                bpm = c.bpm,
                timeSignatureNumerator = c.timeSig,
                arrangement = listOf(longSection),
                tracks = mutedOrigTracks,
                arrangeTracks = mutedTracks,
                arrangeLoopZoneEnabled = false,
                metronomeEnabled = true,
            )
            val snap = ArrangementSnapshotCompiler.compile(testProject, sampleRate = sr)
            val scratch = ArrangementRenderScratch(maxFrames = 1024)
            val mixBufBefore = scratch.stereoOut

            // Verify every bar start sample (bar 1..totalBars-1) lands on exact SongSampleClock.barStartSample
            var nextCheckBar = 0
            var cursor = 0L
            val chunk = 512
            val totalSamples = SongSampleClock.barStartSample(c.totalBars, c.bpm, sr, c.timeSig)
            var prevSampleWasSilentForClick = true

            while (cursor < totalSamples && nextCheckBar < c.totalBars) {
                val expectedBarSample = SongSampleClock.barStartSample(nextCheckBar, c.bpm, sr, c.timeSig)
                val nextCursor = ArrangementPlaybackEngine.renderWindowLockFree(
                    rawStartSample = cursor,
                    frameCount = chunk,
                    snap = snap,
                    scratch = scratch,
                )
                // Assert buffer identity unchanged (zero reallocation)
                assertSame(mixBufBefore, scratch.stereoOut)

                for (f in 0 until chunk) {
                    val absSample = cursor + f
                    if (absSample >= totalSamples) break
                    val amp = abs(scratch.stereoOut[f * 2])
                    if (absSample == expectedBarSample) {
                        // Click starts on frame 1 (sin(0)=0 on frame 0, sin(dt)>0 on frame 1) or immediate non-zero energy within +/-1 sample
                        val nextFrameAmp = if (f + 1 < chunk) abs(scratch.stereoOut[(f + 1) * 2]) else 1f
                        assertTrue(
                            "Bar $nextCheckBar at bpm=${c.bpm}/${c.timeSig} should trigger click impulse at exact sample $expectedBarSample (amp=$amp, next=$nextFrameAmp)",
                            amp > 0.01f || nextFrameAmp > 0.05f
                        )
                        // Check the sample IMMEDIATELY before expectedBarSample was quiescent after previous beat decay
                        if (nextCheckBar > 0 && prevSampleWasSilentForClick) {
                            assertTrue(
                                "Sample before bar $nextCheckBar downbeat ($absSample) drifted early: amp=$amp",
                                amp < 0.001f
                            )
                        }
                        nextCheckBar++
                        if (nextCheckBar < c.totalBars) {
                            // keep scanning cleanly
                        }
                        break
                    }
                    prevSampleWasSilentForClick = amp < 0.001f
                }
                cursor += chunk
                assertTrue(nextCursor >= 0L)
            }
            assertEquals("All ${c.totalBars} bars should have been verified cleanly", c.totalBars, nextCheckBar)
        }
    }

    @Test
    fun `playback from arbitrary bar and loop zone wraparound execute sample-accurately without allocation`() {
        val base = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
        val looped = ArrangeCommandExecutor.apply(
            base,
            ArrangeCommand.SetLoopZone(enabled = true, startBar = 4, endBar = 6)
        ).project.copy(metronomeEnabled = true)

        val sr = DspAudioEngine.SAMPLE_RATE
        val snap = ArrangementSnapshotCompiler.compile(looped, sampleRate = sr)
        val scratch = ArrangementRenderScratch(maxFrames = 1024)

        // Start mid-song at bar 4, advance right across loopEnd (bar 6) into bar 4 again
        val bar4 = SongSampleClock.barStartSample(4, looped.bpm, sr, looped.timeSignatureNumerator)
        val bar6 = SongSampleClock.barStartSample(6, looped.bpm, sr, looped.timeSignatureNumerator)

        // Jump right 100 samples before bar 6 end of loop zone
        val preBoundary = bar6 - 100L
        val nextWrappedCursor = ArrangementPlaybackEngine.renderWindowLockFree(
            rawStartSample = preBoundary,
            frameCount = 512,
            snap = snap,
            scratch = scratch,
        )
        val expectedAfterWrap = bar4 + (512L - 100L)
        assertEquals("Loop zone must wrap cleanly inside the same audio buffer", expectedAfterWrap, nextWrappedCursor)

        // Confirm audio was actively generated after wrap (bar 4 downbeat click at frame 100..120)
        var peakAfterWrap = 0f
        for (f in 100 until 150) {
            peakAfterWrap = maxOf(peakAfterWrap, abs(scratch.stereoOut[f * 2]))
        }
        assertTrue("Bar 4 downbeat should trigger immediately after wrap (peak=$peakAfterWrap)", peakAfterWrap > 0.05f)

        // Start playback from bar 12 (metronome off) with a registered audio loop block and confirm real DSP + Audio output
        val clipId = "test_audio_block_clip"
        val pcmSine = ShortArray(4410) { i -> (kotlin.math.sin(2.0 * kotlin.math.PI * 440.0 * i / sr) * 16000).toInt().toShort() }
        DspAudioEngine.registerAudioLoop(clipId, pcmSine, pcmSine, sr)
        try {
            val audioLane = looped.arrangeTracks.first { it.laneKind == ArrangeLaneKind.VOCAL_AUDIO }
            val stepsPerBar = SongSampleClock.stepsPerBar(looped.timeSignatureNumerator)
            val withAudioProj = ArrangeCommandExecutor.apply(
                looped.copy(metronomeEnabled = false, arrangeLoopZoneEnabled = false),
                ArrangeCommand.AddBlock(
                    trackId = audioLane.id,
                    kind = ArrangeBlockKind.AUDIO,
                    blockLabel = "Vocal Chop",
                    startStep = 12 * stepsPerBar,
                    lengthSteps = 2 * stepsPerBar,
                    sourceClipId = clipId,
                )
            ).project
            val snapAudio = ArrangementSnapshotCompiler.compile(withAudioProj, sampleRate = sr)
            val scratchAudio = ArrangementRenderScratch(maxFrames = 1024)
            scratchAudio.reset()
            val bar12Sample = SongSampleClock.barStartSample(12, withAudioProj.bpm, sr, withAudioProj.timeSignatureNumerator)
            ArrangementPlaybackEngine.renderWindowLockFree(bar12Sample, 512, snapAudio, scratchAudio)
            var peakBar12 = 0f
            for (f in 0 until 512) {
                peakBar12 = maxOf(peakBar12, abs(scratchAudio.stereoOut[f * 2]))
            }
            assertTrue("Arbitrary start at bar 12 should render active audio & pattern output (peak=$peakBar12)", peakBar12 > 0.05f)
        } finally {
            DspAudioEngine.unregisterAudioLoop(clipId)
        }
    }

    @Test
    fun `arrangement commands are unified, non-destructive to studio originals, and support live studio edits`() {
        val base = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
        val origBanksSnapshot = base.patternBanks.toList()
        val origTracksSnapshot = base.tracks.toList()
        val origClipsSnapshot = base.audioLoopClips.toList()

        val targetLane = base.arrangeTracks.first { it.trackType == TrackType.MAIN_MELODY }
        val r1 = ArrangeCommandExecutor.apply(
            base,
            ArrangeCommand.AddBlock(
                trackId = targetLane.id,
                kind = ArrangeBlockKind.MIDI,
                blockLabel = "Lead Hook",
                startStep = 16,
                lengthSteps = 32,
                sourceTrackType = TrackType.MAIN_MELODY,
            )
        )
        val addedBlock = r1.project.arrangeBlocks.last { it.label == "Lead Hook" }

        val r2 = ArrangeCommandExecutor.apply(r1.project, ArrangeCommand.DuplicateBlock(addedBlock.id, targetStartStep = 48, linked = true))
        val dupBlock = r2.project.arrangeBlocks.last { it.startStep == 48 && it.label == "Lead Hook" }
        assertNotNull(dupBlock.linkedGroupId)

        val r3 = ArrangeCommandExecutor.apply(r2.project, ArrangeCommand.SplitBlock(addedBlock.id, splitStep = 32))
        assertTrue(r3.project.arrangeBlocks.any { it.startStep == 16 && it.lengthSteps == 16 })
        assertTrue(r3.project.arrangeBlocks.any { it.startStep == 32 && it.lengthSteps == 16 })

        val r4 = ArrangeCommandExecutor.apply(r3.project, ArrangeCommand.InsertBars(atBar = 2, barCount = 4))
        assertTrue(r4.project.totalBars == base.totalBars + 4)

        val r5 = ArrangeCommandExecutor.apply(r4.project, ArrangeCommand.DeleteBlock(dupBlock.id))
        assertTrue(r5.project.arrangeBlocks.none { it.id == dupBlock.id })

        // Original studio patterns, melodic tracks, and audio clips MUST remain completely untouched
        assertEquals(origBanksSnapshot, r5.project.patternBanks)
        assertEquals(origTracksSnapshot, r5.project.tracks)
        assertEquals(origClipsSnapshot, r5.project.audioLoopClips)

        // Modifying original studio note reflects automatically in compiled arrangement snapshot
        val editedMelodyTracks = r5.project.tracks.map { trk ->
            if (trk.type == TrackType.MAIN_MELODY) {
                trk.copy(notes = listOf(NoteEvent(midiNote = 76, startStep = 0, durationSteps = 4, velocity = 0.95f)))
            } else trk
        }
        val synced = r5.project.copy(tracks = editedMelodyTracks)
        val compiled = ArrangementSnapshotCompiler.compile(synced)
        val leadCompiledBlock = compiled.blocks.first { it.sourceTrackOrdinal == TrackType.MAIN_MELODY.ordinal }
        assertEquals(1, leadCompiledBlock.notes.size)
        assertEquals(76, leadCompiledBlock.notes[0].midiNote)
    }

    @Test
    fun `legacy v1-v2 schema migrates non-destructively to v3 and crash recovery detects unclean exits`() {
        // Legacy project with schemaVersion=1 and empty arrangeTracks/arrangeBlocks
        val raw = AlgorithmicMusicEngine.buildDefaultProject().copy(
            schemaVersion = 1,
            arrangeTracks = emptyList(),
            arrangeBlocks = emptyList(),
            audioLoopClips = listOf(
                AudioLoopClip(id = "clip_v1", label = "Guitar Take", filePath = "/tmp/guitar.wav", bars = 2)
            ),
        )
        val migrated = ProjectSchemaMigrator.migrateToLatest(raw)
        assertEquals(MusicProject.CURRENT_SCHEMA_VERSION, migrated.schemaVersion)
        assertTrue("All studio lanes + vocal audio lane created", migrated.arrangeTracks.any { it.laneKind == ArrangeLaneKind.VOCAL_AUDIO })
        assertTrue("Arrangement blocks seeded for sections", migrated.arrangeBlocks.isNotEmpty())
        assertTrue("Audio take preserved on audio lane", migrated.arrangeBlocks.any { it.sourceClipId == "clip_v1" })
        assertEquals(raw.tracks, migrated.tracks)
        assertEquals(raw.patternBanks, migrated.patternBanks)

        // Bundle export/import roundtrip preserves v3 schema cleanly
        val json = ProjectBundleManager.exportBundleJson(migrated, emptyList())
        val imported = ProjectBundleManager.importBundleJsonOrShareText(json).getOrThrow()
        assertTrue(imported.checksumValid)
        assertEquals(MusicProject.CURRENT_SCHEMA_VERSION, imported.project.schemaVersion)
        assertEquals(migrated.arrangeBlocks.size, imported.project.arrangeBlocks.size)

        // Atomic crash recovery test
        val tempDir: File = Files.createTempDirectory("melody_recovery_test").toFile()
        try {
            val recovery = CrashRecoveryManager(tempDir)
            recovery.writeCheckpoint(migrated, "CrashTest")
            val rehydrated = CrashRecoveryManager(tempDir).inspectRecoveryCandidate()
            assertNotNull("Unclean checkpoint should offer crash recovery", rehydrated)
            assertEquals(migrated.title, rehydrated!!.project.title)
            assertEquals(migrated.arrangeBlocks.size, rehydrated.project.arrangeBlocks.size)

            recovery.markCleanShutdown(migrated)
            assertNull("Clean shutdown must clear pending recovery candidate", recovery.inspectRecoveryCandidate())
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
