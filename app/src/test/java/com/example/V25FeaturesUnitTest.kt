package com.example

import com.example.domain.ai.AiMixCritiqueEngine
import com.example.domain.ai.CritiqueFixId
import com.example.domain.ai.GenreCritiqueProfile
import com.example.domain.audio.DspAudioEngine
import com.example.domain.audio.MicRecorderManager
import com.example.domain.audio.MidiFileImporter
import com.example.domain.music.AlgorithmicMusicEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class V25FeaturesUnitTest {

    private fun buildSyntheticSmfFormat0(bpm: Int = 128): ByteArray {
        val usPerQuarter = 60_000_000 / bpm
        val track = ByteArrayOutputStream().apply {
            // Tempo meta event at delta 0
            write(byteArrayOf(0x00, 0xFF.toByte(), 0x51, 0x03))
            write((usPerQuarter shr 16) and 0xFF)
            write((usPerQuarter shr 8) and 0xFF)
            write(usPerQuarter and 0xFF)

            // C4 (60) ON at 0, OFF at 120 (1/16th if TPQ=480)
            write(byteArrayOf(0x00, 0x90.toByte(), 60, 100))
            write(byteArrayOf(0x78, 0x80.toByte(), 60, 0))
            // E4 (64) ON immediately, OFF at 120
            write(byteArrayOf(0x00, 0x90.toByte(), 64, 108))
            write(byteArrayOf(0x78, 0x80.toByte(), 64, 0))
            // G4 (67) ON immediately, OFF at 240 (VLQ 0x81 0x70)
            write(byteArrayOf(0x00, 0x90.toByte(), 67, 96))
            write(byteArrayOf(0x81.toByte(), 0x70, 0x80.toByte(), 67, 0))
            // End of track
            write(byteArrayOf(0x00, 0xFF.toByte(), 0x2F, 0x00))
        }.toByteArray()

        return ByteArrayOutputStream().apply {
            write("MThd".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0x00, 0x00, 0x00, 0x06)) // Header length 6
            write(byteArrayOf(0x00, 0x00)) // Format 0
            write(byteArrayOf(0x00, 0x01)) // 1 track
            write(byteArrayOf(0x01, 0xE0.toByte())) // 480 TPQ
            write("MTrk".toByteArray(Charsets.US_ASCII))
            write((track.size shr 24) and 0xFF)
            write((track.size shr 16) and 0xFF)
            write((track.size shr 8) and 0xFF)
            write(track.size and 0xFF)
            write(track)
        }.toByteArray()
    }

    @Test
    fun midiImporter_parsesTempoAndQuantizesNotes() {
        val smf = buildSyntheticSmfFormat0(bpm = 128)
        val result = MidiFileImporter.parseMidiBytes(smf, targetStepCount = 16)
        assertTrue(result.isSuccess)
        val parsed = result.getOrThrow()
        assertEquals(128, parsed.detectedBpm)
        assertEquals(3, parsed.notes.size)
        assertEquals(listOf(60, 64, 67), parsed.notes.map { it.midiNote })
        assertTrue(parsed.notes.all { it.startStep in 0..15 && it.durationSteps >= 1 })
    }

    @Test
    fun midiImporter_rejectsCorruptAndEmptyBytes() {
        assertTrue(MidiFileImporter.parseMidiBytes(ByteArray(0)).isFailure)
        assertTrue(MidiFileImporter.parseMidiBytes("NOT_MIDI_DATA_12345".toByteArray()).isFailure)
    }

    @Test
    fun micRecorder_trimAndNormalizeRemovesLeadingSilenceAndBoostsQuietTake() {
        val raw = ShortArray(1000) { i ->
            when {
                i < 300 -> 50 // silence below threshold (400)
                else -> (if ((i % 20) < 10) 2000 else -2000).toShort()
            }
        }
        val processed = MicRecorderManager.trimAndNormalize(raw)
        assertTrue("Expected leading silence trimmed", processed.size < raw.size)
        val peak = processed.maxOf { abs(it.toInt()) }
        assertTrue("Expected normalized peak near -1 dBFS, got $peak", peak in 10000..32767)
    }

    @Test
    fun dspEngine_masterCompLimiterAndXyFxProduceBoundedTelemetry() {
        val engine = DspAudioEngine()
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val hotCompProject = base.copy(
            masterGain = 1.6f,
            mix = base.mix.copy(
                compEnabled = true,
                compThresholdDb = -20f,
                compRatio = 6f,
                compMakeupDb = 6f,
                limiterCeilingDb = -1.0f,
            ),
        )
        engine.updateProject(hotCompProject)
        engine.setLiveXyFx(active = true, filterCutoffHz = 650f, fxThrow = 0.55f)

        val pcm0 = engine.renderStepStereoPcm(hotCompProject, step = 0, sampleCount = 2048)
        val pcm1 = engine.renderStepStereoPcm(hotCompProject, step = 1, sampleCount = 2048)
        assertTrue(pcm0.isNotEmpty() && pcm1.isNotEmpty())
        // Limiter ceiling at -1.0 dBTP ~ 0.891 -> ~ 29200
        val maxAbs = maxOf(pcm0.maxOf { abs(it.toInt()) }, pcm1.maxOf { abs(it.toInt()) })
        assertTrue("Expected brickwall ceiling enforced, maxAbs=$maxAbs", maxAbs <= 29800)

        val spectrum = engine.spectrumBands.value
        assertEquals(24, spectrum.size)
        assertTrue(spectrum.all { it.isFinite() && it in 0f..1f })

        val corr = engine.stereoCorrelation.value
        assertTrue("Expected valid correlation, got $corr", corr.isFinite() && corr in -1f..1f)

        val lufs = engine.lufsEstimate.value
        assertTrue("Expected finite LUFS, got $lufs", lufs.isFinite())

        val gr = engine.compGainReductionDb.value
        assertTrue("Expected finite non-positive GR, got $gr", gr.isFinite() && gr <= 0f)

        engine.resetLiveXyFx()
        engine.release()
    }

    @Test
    fun aiCritique_genreProfilesApplyDistinctTargets() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val houseFixed = AiMixCritiqueEngine.applyFix(
            project = base.copy(bpm = 90, mix = base.mix.copy(sidechainAmount = 0.05f, stereoWidth = 0.25f)),
            fixId = CritiqueFixId.FIX_EXTREME_BPM,
            profile = GenreCritiqueProfile.HOUSE_TECHNO,
        )
        assertTrue("House BPM should clamp into 118..142, got ${houseFixed.bpm}", houseFixed.bpm in 118..142)

        val ambientFixed = AiMixCritiqueEngine.applyFix(
            project = base.copy(bpm = 160, mix = base.mix.copy(stereoWidth = 0.25f)),
            fixId = CritiqueFixId.FIX_EXTREME_BPM,
            profile = GenreCritiqueProfile.AMBIENT_LOFI,
        )
        assertTrue("Ambient BPM should clamp into 60..105, got ${ambientFixed.bpm}", ambientFixed.bpm in 60..105)

        val houseLufs = AiMixCritiqueEngine.applyFix(base, CritiqueFixId.FIX_LOUDNESS_TARGET, GenreCritiqueProfile.HOUSE_TECHNO)
        val ambientLufs = AiMixCritiqueEngine.applyFix(base, CritiqueFixId.FIX_LOUDNESS_TARGET, GenreCritiqueProfile.AMBIENT_LOFI)
        assertTrue(houseLufs.mastering.targetLufs > ambientLufs.mastering.targetLufs)
    }
}
