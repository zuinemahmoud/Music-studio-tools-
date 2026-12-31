package com.example

import com.example.domain.ai.AiSectionGenerator
import com.example.domain.audio.DspAudioEngine
import com.example.domain.audio.TransientAudioSlicer
import com.example.domain.model.ModMatrixRoute
import com.example.domain.model.ModSource
import com.example.domain.model.ModTarget
import com.example.domain.model.NoteEvent
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.SynthPresetLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

class V26StudioErgoAndDspUnitTest {

    private fun isolatedMelodyProject(
        waveform: OscillatorWaveform,
        wavetablePos: Float = 0.0f,
        fmRatio: Float = 2.0f,
        fmIndex: Float = 0.0f,
        modMatrix: List<ModMatrixRoute> = emptyList(),
    ) = AlgorithmicMusicEngine.buildDefaultProject().let { base ->
        base.copy(
            mix = base.mix.copy(reverbMix = 0f, delayMix = 0f, chorusDepth = 0f),
            tracks = base.tracks.map { trk ->
                if (trk.type == TrackType.MAIN_MELODY) {
                    trk.copy(
                        muted = false,
                        volume = 0.9f,
                        notes = listOf(NoteEvent(midiNote = 60, startStep = 0, durationSteps = 4, velocity = 0.95f)),
                        preset = trk.preset.copy(
                            waveform = waveform,
                            attackMs = 2,
                            filterCutoffHz = 2400f,
                            lfoRateHz = 4.5f,
                            lfoDepth = 0.6f,
                            wavetablePos = wavetablePos,
                            fmRatio = fmRatio,
                            fmIndex = fmIndex,
                            modMatrix = modMatrix,
                        ),
                    )
                } else {
                    trk.copy(muted = true)
                }
            },
        )
    }

    private fun meanAbsDelta(a: ShortArray, b: ShortArray): Double {
        val len = minOf(a.size, b.size).coerceAtLeast(1)
        var sum = 0.0
        for (i in 0 until len) sum += abs(a[i] - b[i])
        return sum / len
    }

    @Test
    fun dspEngine_fmAndWavetableAndModMatrixProduceDistinctRealPcm() {
        val engine = DspAudioEngine()

        val wtLowProj = isolatedMelodyProject(OscillatorWaveform.WAVETABLE, wavetablePos = 0.05f)
        val wtHighProj = isolatedMelodyProject(OscillatorWaveform.WAVETABLE, wavetablePos = 0.95f)
        val fmPureProj = isolatedMelodyProject(OscillatorWaveform.FM, fmRatio = 2.0f, fmIndex = 0.0f)
        val fmRichProj = isolatedMelodyProject(
            OscillatorWaveform.FM,
            fmRatio = 3.0f,
            fmIndex = 3.5f,
            modMatrix = listOf(
                ModMatrixRoute(ModSource.LFO, ModTarget.FILTER_CUTOFF, 0.85f),
                ModMatrixRoute(ModSource.ENV_ADSR, ModTarget.FM_INDEX, 0.75f),
            ),
        )

        val pcmWtLow = engine.renderStepStereoPcm(wtLowProj, step = 0, sampleCount = 4096)
        val pcmWtHigh = engine.renderStepStereoPcm(wtHighProj, step = 0, sampleCount = 4096)
        val pcmFmPure = engine.renderStepStereoPcm(fmPureProj, step = 0, sampleCount = 4096)
        val pcmFmRich = engine.renderStepStereoPcm(fmRichProj, step = 0, sampleCount = 4096)

        assertTrue("Wavetable low should be audible", pcmWtLow.maxOf { abs(it.toInt()) } > 250)
        assertTrue("Wavetable high should be audible", pcmWtHigh.maxOf { abs(it.toInt()) } > 250)
        assertTrue("FM rich should be audible", pcmFmRich.maxOf { abs(it.toInt()) } > 250)

        val wtMorphDelta = meanAbsDelta(pcmWtLow, pcmWtHigh)
        val fmModDelta = meanAbsDelta(pcmFmPure, pcmFmRich)
        assertTrue("Morphing wavetablePos should alter waveform ($wtMorphDelta)", wtMorphDelta > 40.0)
        assertTrue("FM Index + ModMatrix should reshape FM output ($fmModDelta)", fmModDelta > 80.0)
    }

    @Test
    fun dspEngine_drums3BandEqShapesDrumBusEnergy() {
        val engine = DspAudioEngine()
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val boostDrums = base.copy(
            mix = base.mix.copy(reverbMix = 0f, delayMix = 0f),
            tracks = base.tracks.map { trk ->
                if (trk.type == TrackType.DRUMS) trk.copy(muted = false, eqLowDb = 10f, eqMidDb = 0f, eqHighDb = 6f)
                else trk.copy(muted = true)
            },
        )
        val cutDrums = boostDrums.copy(
            tracks = boostDrums.tracks.map { trk ->
                if (trk.type == TrackType.DRUMS) trk.copy(eqLowDb = -10f, eqHighDb = -8f) else trk
            },
        )

        val boostPcm = engine.renderStepStereoPcm(boostDrums, step = 0, sampleCount = 2048)
        val cutPcm = engine.renderStepStereoPcm(cutDrums, step = 0, sampleCount = 2048)
        val boostRms = boostPcm.map { abs(it.toDouble()) }.average()
        val cutRms = cutPcm.map { abs(it.toDouble()) }.average()

        assertTrue("Boosted drum EQ ($boostRms) should exceed cut drum EQ ($cutRms)", boostRms > cutRms * 1.25)
    }

    @Test
    fun transientAudioSlicer_detectsTransientsAndCreatesClickSafeSlices() {
        val sr = 44100
        val total = sr * 2
        val pcm = ShortArray(total)
        val hitStarts = listOf(0, sr / 2, sr, (sr * 3) / 2)
        hitStarts.forEachIndexed { idx, start ->
            val hitLen = (sr * 0.25).toInt()
            val freq = 90.0 + idx * 75.0
            for (i in 0 until hitLen) {
                val t = i.toDouble() / sr
                pcm[start + i] = (sin(2.0 * PI * freq * t) * exp(-t * 18.0) * 26000.0).toInt().toShort()
            }
        }

        val transientSlices = TransientAudioSlicer.sliceByTransients(pcm, sr, sensitivity = 0.65f, maxSlices = 6)
        assertTrue("Expected >= 3 transient slices, got ${transientSlices.size}", transientSlices.size >= 3)
        transientSlices.forEach { sl ->
            assertTrue(sl.pcmMono.isNotEmpty())
            assertTrue(sl.peakAmplitude in 0f..1f)
            // Micro fade keeps edge sample safe against loud clicks
            assertTrue(abs(sl.pcmMono.first().toInt()) < 1500)
        }

        val gridSlices = TransientAudioSlicer.sliceEqualGrid(pcm, sr, sliceCount = 4)
        assertEquals(4, gridSlices.size)
        val preview = TransientAudioSlicer.buildWavePreview(pcm, 64)
        assertEquals(64, preview.size)
        assertTrue(preview.all { it in 0f..1f })
    }

    @Test
    fun aiSectionGenerator_createsBuildDropAndFullArcPreservingLockedTracks() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val lockedNotes = listOf(NoteEvent(midiNote = 72, startStep = 2, durationSteps = 2, velocity = 0.9f))
        val withLocked = base.copy(
            tracks = base.tracks.map { trk ->
                if (trk.type == TrackType.MAIN_MELODY) trk.copy(locked = true, notes = lockedNotes)
                else trk
            },
        )

        val buildRes = AiSectionGenerator.generateSection(withLocked, SectionType.BUILD_UP)
        assertTrue(buildRes.updatedProject.arrangementPlaybackEnabled)
        assertTrue(buildRes.updatedProject.arrangement.any { it.type == SectionType.BUILD_UP })
        val melodyAfter = buildRes.updatedProject.tracks.first { it.type == TrackType.MAIN_MELODY }
        assertEquals(lockedNotes, melodyAfter.notes)

        val arcRes = AiSectionGenerator.generateFullSongArc(withLocked)
        assertEquals(6, arcRes.updatedProject.arrangement.size)
        assertEquals(
            listOf(
                SectionType.INTRO,
                SectionType.BUILD_UP,
                SectionType.DROP,
                SectionType.BREAKDOWN,
                SectionType.SECOND_DROP,
                SectionType.OUTRO,
            ),
            arcRes.updatedProject.arrangement.map { it.type },
        )
    }

    @Test
    fun synthPresetLibrary_includesFmAndWavetablePresetsAndCategories() {
        assertTrue("Expected FM & WT category", "FM & WT" in SynthPresetLibrary.allCategories)
        assertTrue("Expected >= 44 presets", SynthPresetLibrary.allPresets.size >= 44)
        assertTrue(SynthPresetLibrary.allPresets.any { it.waveform == OscillatorWaveform.FM && it.fmIndex > 0f })
        assertTrue(SynthPresetLibrary.allPresets.any { it.waveform == OscillatorWaveform.WAVETABLE && it.modMatrix.isNotEmpty() })
    }
}
