package com.example

import com.example.domain.ai.AiMixCritiqueEngine
import com.example.domain.ai.CritiqueFixId
import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.ArpMode
import com.example.domain.model.ArpRate
import com.example.domain.model.ArpSettings
import com.example.domain.model.ArrangementSection
import com.example.domain.model.NoteEvent
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.OfflineSoundPresetStore
import com.example.domain.profile.ProjectBundleManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class V24StudioAndCritiqueUnitTest {

    @Test
    fun aiMixCritiqueFlagsIntentionalIssuesAndBatchImprovesHealthScore() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val problematic = base.copy(
            masterGain = 1.32f,
            mix = base.mix.copy(
                masterEqLowDb = 7.5f,
                stereoWidth = 0.2f,
                reverbMix = 0.62f,
                delayMix = 0.55f,
                sidechainAmount = 0.05f,
            ),
            mastering = base.mastering.copy(targetLufs = -7.2f),
            tracks = base.tracks.map { it.copy(volume = 0.92f, pan = 0f) },
            arrangement = listOf(
                ArrangementSection("s1", SectionType.MAIN, "Verse", 8, 0.7f, listOf(TrackType.DRUMS)),
                ArrangementSection("s2", SectionType.DROP, "Drop", 8, 0.75f, listOf(TrackType.DRUMS)),
                ArrangementSection("s3", SectionType.MAIN, "Verse 2", 8, 0.72f, listOf(TrackType.DRUMS)),
            ),
        )

        val before = AiMixCritiqueEngine.analyze(problematic)
        val fixIds = before.issues.map { it.fixId }.toSet()
        assertTrue(CritiqueFixId.TRIM_HEADROOM in fixIds)
        assertTrue(CritiqueFixId.REDUCE_LOW_MUD in fixIds)
        assertTrue(CritiqueFixId.WIDEN_STEREO in fixIds)
        assertTrue(CritiqueFixId.TAME_DELAY_MUD in fixIds)
        assertTrue(CritiqueFixId.ENABLE_SIDECHAIN in fixIds)
        assertTrue(CritiqueFixId.ADD_INTRO_OUTRO in fixIds)
        assertTrue(CritiqueFixId.FIX_LOUDNESS_TARGET in fixIds)

        val (fixed, count) = AiMixCritiqueEngine.applySafeBatch(problematic)
        val after = AiMixCritiqueEngine.analyze(fixed)
        assertTrue("Expected at least 5 fixes applied, got $count", count >= 5)
        assertTrue("Health score must improve: before=${before.healthScore}, after=${after.healthScore}", after.healthScore > before.healthScore)
    }

    @Test
    fun arpeggiatorAndChordStrumAlterDspOutput() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val chordNotes = listOf(
            NoteEvent(midiNote = 60, startStep = 0, durationSteps = 8, velocity = 0.8f),
            NoteEvent(midiNote = 64, startStep = 0, durationSteps = 8, velocity = 0.8f),
            NoteEvent(midiNote = 67, startStep = 0, durationSteps = 8, velocity = 0.8f),
        )
        val clean = base.copy(
            mix = base.mix.copy(reverbMix = 0f, delayMix = 0f, chorusDepth = 0f),
            tracks = base.tracks.map {
                if (it.type == TrackType.CHORDS) it.copy(muted = false, volume = 0.85f, notes = chordNotes, arp = ArpSettings())
                else it.copy(muted = true)
            },
        )
        val arped = clean.copy(
            tracks = clean.tracks.map {
                if (it.type == TrackType.CHORDS) it.copy(
                    arp = ArpSettings(enabled = true, mode = ArpMode.UP, rate = ArpRate.SIXTEENTH, octaves = 2, gate = 0.5f, strumMs = 0),
                ) else it
            },
        )
        val strummed = clean.copy(
            tracks = clean.tracks.map {
                if (it.type == TrackType.CHORDS) it.copy(arp = ArpSettings(enabled = false, strumMs = 45)) else it
            },
        )

        val eClean = DspAudioEngine()
        val eArp = DspAudioEngine()
        val eStrum = DspAudioEngine()
        val n = 2048

        val pClean = eClean.renderStepStereoFloats(clean, 1, n)
        val pArp = eArp.renderStepStereoFloats(arped, 1, n)
        val pStrum = eStrum.renderStepStereoFloats(strummed, 0, n)
        val pClean0 = DspAudioEngine().renderStepStereoFloats(clean, 0, n)

        val arpDiff = pClean.indices.sumOf { abs(pClean[it] - pArp[it]).toDouble() }
        val strumDiff = pClean0.indices.sumOf { abs(pClean0[it] - pStrum[it]).toDouble() }
        assertTrue("Arp must measurably alter PCM (diff=$arpDiff)", arpDiff > 10.0)
        assertTrue("Chord strum must measurably alter PCM (diff=$strumDiff)", strumDiff > 10.0)
    }

    @Test
    fun volumeAutomationMeasurablyModulatesTrackRms() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val note = listOf(NoteEvent(midiNote = 57, startStep = 0, durationSteps = 16, velocity = 0.85f))
        val loudProj = base.copy(
            mix = base.mix.copy(reverbMix = 0f, delayMix = 0f, chorusDepth = 0f),
            tracks = base.tracks.map {
                if (it.type == TrackType.MAIN_MELODY) it.copy(muted = false, volume = 0.85f, notes = note, volumeAutomation = List(16) { 1.2f })
                else it.copy(muted = true)
            },
        )
        val quietProj = loudProj.copy(
            tracks = loudProj.tracks.map {
                if (it.type == TrackType.MAIN_MELODY) it.copy(volumeAutomation = List(16) { 0.1f }) else it
            },
        )
        val loudOut = DspAudioEngine().renderStepStereoFloats(loudProj, 0, 2048)
        val quietOut = DspAudioEngine().renderStepStereoFloats(quietProj, 0, 2048)
        val loudRms = sqrt(loudOut.map { it * it.toDouble() }.average())
        val quietRms = sqrt(quietOut.map { it * it.toDouble() }.average())
        assertTrue("Loud volume automation RMS ($loudRms) must exceed quiet RMS ($quietRms)", loudRms > quietRms * 3.0)
    }

    @Test
    fun extraDspFxEachMeasurablyAlterStereoOutput() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val dry = base.copy(
            mix = base.mix.copy(
                reverbMix = 0f, delayMix = 0f, chorusDepth = 0f,
                bitcrushDepth = 0f, bitcrushDownsample = 1, phaserDepth = 0f, tapeWobbleDepth = 0f,
            ),
        )
        val crushed = dry.copy(mix = dry.mix.copy(bitcrushDepth = 0.85f, bitcrushDownsample = 6))
        val phased = dry.copy(mix = dry.mix.copy(phaserDepth = 0.8f, phaserRateHz = 1.5f))
        val wobbled = dry.copy(mix = dry.mix.copy(tapeWobbleDepth = 0.75f))

        val n = 2500
        val outDry = DspAudioEngine().renderStepStereoFloats(dry, 0, n)
        val outCrush = DspAudioEngine().renderStepStereoFloats(crushed, 0, n)
        val outPhase = DspAudioEngine().renderStepStereoFloats(phased, 0, n)
        val outWobble = DspAudioEngine().renderStepStereoFloats(wobbled, 0, n)

        val crushDiff = outDry.indices.sumOf { abs(outDry[it] - outCrush[it]).toDouble() }
        val phaseDiff = outDry.indices.sumOf { abs(outDry[it] - outPhase[it]).toDouble() }
        val wobbleDiff = outDry.indices.sumOf { abs(outDry[it] - outWobble[it]).toDouble() }

        assertTrue("Bitcrusher diff=$crushDiff", crushDiff > 5.0)
        assertTrue("Phaser diff=$phaseDiff", phaseDiff > 5.0)
        assertTrue("Tape wobble diff=$wobbleDiff", wobbleDiff > 5.0)
    }

    @Test
    fun projectBundleRoundTripVerifiesChecksumClampsAndClonesId() {
        val base = AlgorithmicMusicEngine.buildDefaultProject().copy(
            title = "Night Drive Test",
            tracks = AlgorithmicMusicEngine.buildDefaultProject().tracks.mapIndexed { idx, t ->
                if (idx == 1) t.copy(
                    arp = ArpSettings(enabled = true, mode = ArpMode.UP_DOWN, rate = ArpRate.EIGHTH_TRIPLET, octaves = 2, gate = 0.6f, strumMs = 24),
                    volumeAutomation = List(16) { 0.8f },
                ) else t
            },
        )
        val mixWithFx = base.copy(
            mix = base.mix.copy(bitcrushDepth = 0.4f, bitcrushDownsample = 4, phaserDepth = 0.5f, phaserRateHz = 1.2f, tapeWobbleDepth = 0.3f),
        )
        val customPreset = OfflineSoundPresetStore.factoryPresets.first().copy(
            id = "snd_user_test1234",
            name = "My Custom Analog Lead",
            isFactory = false,
        )
        val exported = ProjectBundleManager.exportBundleJson(mixWithFx, listOf(customPreset) + OfflineSoundPresetStore.factoryPresets)
        val imported = ProjectBundleManager.importBundleJsonOrShareText(exported).getOrThrow()
        assertEquals(1, imported.importedPresetsCount)

        assertTrue("Checksum should be valid on untouched bundle", imported.checksumValid)
        assertNotEquals("Imported project must receive a cloned ID", mixWithFx.id, imported.project.id)
        assertEquals(mixWithFx.title, imported.project.title)
        assertEquals(0.4f, imported.project.mix.bitcrushDepth, 0.001f)
        assertEquals(4, imported.project.mix.bitcrushDownsample)
        assertEquals(ArpMode.UP_DOWN, imported.project.tracks[1].arp.mode)
        assertEquals(24, imported.project.tracks[1].arp.strumMs)

        // Tamper checksum and verify mismatch flag
        val tampered = exported.replace("Night Drive Test", "Tampered Title")
        val tamperedResult = ProjectBundleManager.importBundleJsonOrShareText(tampered).getOrThrow()
        assertFalse("Tampered bundle must report invalid checksum", tamperedResult.checksumValid)
    }
}
