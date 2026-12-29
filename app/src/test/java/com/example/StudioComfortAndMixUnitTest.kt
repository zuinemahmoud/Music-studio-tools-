package com.example

import com.example.domain.audio.DspAudioEngine
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.ChordProgressionGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class StudioComfortAndMixUnitTest {

    @Test
    fun delayDivisionToMsMatchesBpmMath() {
        assertEquals(500, DspAudioEngine.delayDivisionToMs(120, "1/4"))
        assertEquals(250, DspAudioEngine.delayDivisionToMs(120, "1/8"))
        assertEquals(375, DspAudioEngine.delayDivisionToMs(120, "1/8D"))
        assertEquals(125, DspAudioEngine.delayDivisionToMs(120, "1/16"))
    }

    @Test
    fun bpmSyncedStereoDelayProducesAudibleEchoDifference() {
        val base = AlgorithmicMusicEngine.buildDefaultProject().copy(bpm = 120)
        val dryProject = base.copy(mix = base.mix.copy(delayMix = 0f, reverbMix = 0f, chorusDepth = 0f))
        val wetProject = base.copy(mix = base.mix.copy(delayMix = 0.6f, delayFeedback = 0.55f, delayDivision = "1/16", reverbMix = 0f, chorusDepth = 0f))

        val dryEngine = DspAudioEngine()
        val wetEngine = DspAudioEngine()
        val stepSamples = DspAudioEngine.SAMPLE_RATE / 8 // 125ms = 1/16 at 120 BPM

        var diffSum = 0.0
        for (step in 0 until 6) {
            val dryOut = dryEngine.renderStepStereoFloats(dryProject, step, stepSamples)
            val wetOut = wetEngine.renderStepStereoFloats(wetProject, step, stepSamples)
            if (step >= 2) {
                for (i in dryOut.indices) {
                    diffSum += abs(wetOut[i] - dryOut[i]).toDouble()
                }
            }
        }
        assertTrue("Stereo delay must create audible difference over dry signal (diffSum=$diffSum)", diffSum > 50.0)
    }

    @Test
    fun masterThreeBandEqMeasurablyChangesRms() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val flatProject = base.copy(mix = base.mix.copy(masterEqLowDb = 0f, masterEqMidDb = 0f, masterEqHighDb = 0f, reverbMix = 0f, delayMix = 0f))
        val boostedProject = base.copy(mix = base.mix.copy(masterEqLowDb = 9f, masterEqMidDb = 4f, masterEqHighDb = 8f, reverbMix = 0f, delayMix = 0f))

        val flatEngine = DspAudioEngine()
        val boostEngine = DspAudioEngine()
        val stepSamples = 2048

        val flatOut = flatEngine.renderStepStereoFloats(flatProject, 0, stepSamples)
        val boostOut = boostEngine.renderStepStereoFloats(boostedProject, 0, stepSamples)

        val flatRms = sqrt(flatOut.map { it * it.toDouble() }.average())
        val boostRms = sqrt(boostOut.map { it * it.toDouble() }.average())
        assertTrue("Boosted Master EQ RMS ($boostRms) should exceed flat RMS ($flatRms)", boostRms > flatRms * 1.05)
    }

    @Test
    fun trackPeakLevelsReportsActiveTracks() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val engine = DspAudioEngine()
        engine.renderStepStereoFloats(project, 0, 2048)
        val peaks = engine.trackPeakLevels.value
        assertTrue("Expected track peak map to be populated", peaks.isNotEmpty())
        assertTrue("Expected at least one unmuted track to report peak > 0", peaks.values.any { it > 0.01f })
    }

    @Test
    fun chordProgressionGeneratorProducesValidIdeasAcrossStyles() {
        ChordProgressionGenerator.styles.forEach { style ->
            val ideas = ChordProgressionGenerator.generateIdeas(
                rootKey = MusicalKey.A,
                scale = MusicalScale.MINOR,
                styleFilter = style,
                useSeventh = true,
                seed = 101L,
            )
            assertTrue("Expected at least 1 idea for $style", ideas.isNotEmpty())
            ideas.forEach { idea ->
                assertTrue("Expected non-empty chords in ${idea.name}", idea.chords.isNotEmpty())
                idea.chords.forEach { chord ->
                    assertTrue("Expected MIDI notes in ${chord.symbol}", chord.midiNotes.size >= 3)
                }
            }
        }
        val a = ChordProgressionGenerator.generateIdeas(MusicalKey.F_SHARP, MusicalScale.MINOR, "Deep House", true, 1L)
        val b = ChordProgressionGenerator.generateIdeas(MusicalKey.F_SHARP, MusicalScale.MINOR, "Deep House", true, 999L)
        assertNotEquals(a.first().id, b.first().id)
    }
}
