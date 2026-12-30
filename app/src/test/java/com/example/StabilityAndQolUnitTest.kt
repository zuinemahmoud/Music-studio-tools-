package com.example

import com.example.data.preferences.AppLanguage
import com.example.domain.ai.AiMixCritiqueEngine
import com.example.domain.ai.CritiqueFixId
import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.NoteEvent
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.profile.ProjectBundleManager
import com.example.ui.i18n.StudioStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StabilityAndQolUnitTest {

    @Test
    fun dspEngineHandlesZeroAndExtremeParametersWithoutNanOrInf() {
        val engine = DspAudioEngine()
        val base = AlgorithmicMusicEngine.buildDefaultProject()

        // Invalid sampleCount safety
        assertEquals(0, engine.renderStepStereoFloats(base, 0, 0).size)
        assertEquals(0, engine.renderStepStereoFloats(base, 0, -128).size)

        // Extreme DSP stress across 12 consecutive steps
        val stressed = base.copy(
            bpm = 200,
            masterGain = 2.0f,
            mastering = base.mastering.copy(targetLufs = -5.0f, warmSaturation = 1.0f),
            mix = base.mix.copy(
                reverbMix = 1.0f,
                delayMix = 1.0f,
                delayFeedback = 0.99f,
                chorusDepth = 1.0f,
                distortionDrive = 1.0f,
                stereoWidth = 2.0f,
                masterEqLowDb = 15f,
                masterEqMidDb = 15f,
                masterEqHighDb = 15f,
                bitcrushDepth = 1.0f,
                bitcrushDownsample = 16,
                phaserDepth = 1.0f,
                phaserRateHz = 10f,
                tapeWobbleDepth = 1.0f,
            ),
            tracks = base.tracks.map { t ->
                t.copy(
                    volume = 1.5f,
                    eqLowDb = 12f,
                    eqMidDb = -12f,
                    eqHighDb = 12f,
                    preset = t.preset.copy(resonance = 0.99f, filterCutoffHz = 20000f, detuneCents = 100f),
                )
            },
        )
        engine.economyMode = true
        for (step in 0 until 12) {
            val out = engine.renderStepStereoFloats(stressed, step, 2048)
            assertEquals(4096, out.size)
            for (sample in out) {
                assertTrue("Sample must be finite at step $step, got $sample", sample.isFinite())
                assertTrue("Sample must remain bounded at step $step, got $sample", sample in -1.0f..1.0f)
            }
        }
        assertTrue(engine.peakLevel.value.isFinite())
    }

    @Test
    fun aiMixCritiqueDetectsAndFixesSilentMixDuplicateNotesSubBassClashAndExtremeBpm() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val dupNote = NoteEvent(midiNote = 60, startStep = 0, durationSteps = 2, velocity = 0.5f)
        val louderDup = NoteEvent(midiNote = 60, startStep = 0, durationSteps = 4, velocity = 0.9f)
        val broken = base.copy(
            bpm = 48,
            masterGain = 0.02f,
            tracks = base.tracks.map { t ->
                when (t.type) {
                    TrackType.MAIN_MELODY -> t.copy(muted = true, notes = listOf(dupNote, louderDup))
                    TrackType.CHORDS -> t.copy(muted = true, locked = true, notes = listOf(dupNote, dupNote))
                    TrackType.SUB_BASS -> t.copy(muted = false, volume = 0.90f)
                    TrackType.MAIN_BASS -> t.copy(muted = false, volume = 0.92f, eqLowDb = 5.0f)
                    else -> t.copy(muted = true)
                }
            },
        )

        val before = AiMixCritiqueEngine.analyze(broken)
        val ids = before.issues.map { it.fixId }.toSet()
        assertTrue(CritiqueFixId.DEDUPLICATE_NOTES in ids)
        assertTrue(CritiqueFixId.SEPARATE_SUB_AND_BASS in ids)
        assertTrue(CritiqueFixId.FIX_EXTREME_BPM in ids)

        val silentOnly = broken.copy(tracks = broken.tracks.map { it.copy(muted = true) })
        assertTrue(CritiqueFixId.UNMUTE_SILENT_MIX in AiMixCritiqueEngine.analyze(silentOnly).issues.map { it.fixId })

        val deduped = AiMixCritiqueEngine.applyFix(broken, CritiqueFixId.DEDUPLICATE_NOTES)
        val melody = deduped.tracks.first { it.type == TrackType.MAIN_MELODY }
        val lockedChords = deduped.tracks.first { it.type == TrackType.CHORDS }
        assertEquals(1, melody.notes.size)
        assertEquals(0.9f, melody.notes.first().velocity, 0.001f)
        assertEquals("Locked track notes must never be modified by critique fix", 2, lockedChords.notes.size)

        val separated = AiMixCritiqueEngine.applyFix(broken, CritiqueFixId.SEPARATE_SUB_AND_BASS)
        assertTrue(separated.tracks.first { it.type == TrackType.SUB_BASS }.volume <= 0.72f)
        assertTrue(separated.tracks.first { it.type == TrackType.MAIN_BASS }.eqLowDb <= -1.5f)

        val fixedBpm = AiMixCritiqueEngine.applyFix(broken, CritiqueFixId.FIX_EXTREME_BPM)
        assertTrue("Expected genre-aware BPM fix into 118..142, got ${fixedBpm.bpm}", fixedBpm.bpm in 118..142)

        val unmuted = AiMixCritiqueEngine.applyFix(silentOnly, CritiqueFixId.UNMUTE_SILENT_MIX)
        assertTrue(unmuted.masterGain >= 0.85f)
        assertTrue(unmuted.tracks.any { !it.muted })
    }

    @Test
    fun projectBundleImportFailsGracefullyOnMalformedInputs() {
        assertTrue(ProjectBundleManager.importBundleJsonOrShareText("").isFailure)
        assertTrue(ProjectBundleManager.importBundleJsonOrShareText("   ").isFailure)
        assertTrue(ProjectBundleManager.importBundleJsonOrShareText("{not json").isFailure)
        assertTrue(ProjectBundleManager.importBundleJsonOrShareText("{\"foo\": 123}").isFailure)
        assertTrue(ProjectBundleManager.extractPresetsFromBundleJson("corrupt").isEmpty())
    }

    @Test
    fun studioStringsAreNonBlankInBothFrenchAndEnglish() {
        AppLanguage.entries.forEach { lang ->
            listOf(
                StudioStrings.navHome(lang),
                StudioStrings.navDirector(lang),
                StudioStrings.navStudio(lang),
                StudioStrings.navCreate(lang),
                StudioStrings.navSettings(lang),
                StudioStrings.critiqueTitle(lang),
                StudioStrings.critiqueApplyAll(lang),
                StudioStrings.arpTitle(lang),
                StudioStrings.arrangeEditorTitle(lang),
                StudioStrings.extraFxTitle(lang),
                StudioStrings.sendAutoTitle(lang),
                StudioStrings.homeBundleTitle(lang),
            ).forEach { label ->
                assertTrue("Expected non-blank label for $lang", label.isNotBlank())
            }
        }
    }
}
