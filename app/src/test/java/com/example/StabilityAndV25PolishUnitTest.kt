package com.example

import com.example.domain.ai.AiMixCritiqueEngine
import com.example.domain.ai.CritiqueFixId
import com.example.domain.ai.GenreCritiqueProfile
import com.example.domain.audio.DspAudioEngine
import com.example.domain.audio.MicRecorderManager
import com.example.domain.audio.MidiFileImporter
import com.example.domain.music.AlgorithmicMusicEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class StabilityAndV25PolishUnitTest {

    @Test
    fun micTrimAndNormalize_trimsLeadingAndTrailingSilenceWithoutBoostingNoise() {
        val sampleWithBothTails = ShortArray(2000) { i ->
            when {
                i < 400 -> 30
                i in 400..700 -> (if ((i % 16) < 8) 3000 else -3000).toShort()
                else -> 20
            }
        }
        val trimmed = MicRecorderManager.trimAndNormalize(sampleWithBothTails)
        assertTrue("Expected both leading and trailing silence trimmed, got ${trimmed.size}", trimmed.size < 800)
        assertEquals("Expected gentle fade-out at end", 0, trimmed.last().toInt())

        val deadSilence = ShortArray(500) { 10 }
        val quietOut = MicRecorderManager.trimAndNormalize(deadSilence)
        assertTrue("Dead silence noise floor must NOT be amplified", quietOut.maxOf { abs(it.toInt()) } <= 50)
    }

    @Test
    fun midiImporter_rejectsOversizedAndRespectsEndOfTrack() {
        val huge = ByteArray(2 * 1024 * 1024 + 16)
        assertTrue("Oversized >2MB MIDI must be rejected cleanly", MidiFileImporter.parseMidiBytes(huge).isFailure)

        val track = ByteArrayOutputStream().apply {
            write(byteArrayOf(0x00, 0x90.toByte(), 60, 100))
            write(byteArrayOf(0x78, 0x80.toByte(), 60, 0))
            // End-of-Track marker
            write(byteArrayOf(0x00, 0xFF.toByte(), 0x2F, 0x00))
            // Trailing junk note after EOT must be ignored
            write(byteArrayOf(0x00, 0x90.toByte(), 72, 120))
            write(byteArrayOf(0x78, 0x80.toByte(), 72, 0))
        }.toByteArray()

        val smf = ByteArrayOutputStream().apply {
            write("MThd".toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0x00, 0x00, 0x00, 0x06, 0x00, 0x00, 0x00, 0x01, 0x01, 0xE0.toByte()))
            write("MTrk".toByteArray(Charsets.US_ASCII))
            write((track.size shr 24) and 0xFF)
            write((track.size shr 16) and 0xFF)
            write((track.size shr 8) and 0xFF)
            write(track.size and 0xFF)
            write(track)
        }.toByteArray()

        val parsed = MidiFileImporter.parseMidiBytes(smf).getOrThrow()
        assertEquals("Trailing note after 0xFF 0x2F must be ignored", listOf(60), parsed.notes.map { it.midiNote })
    }

    @Test
    fun dspEngine_pingPongFftBuffersEmitDistinctFiniteReferences() {
        val engine = DspAudioEngine()
        val proj = AlgorithmicMusicEngine.buildDefaultProject()
        engine.updateProject(proj)
        engine.renderStepStereoPcm(proj, step = 0, sampleCount = 1024)
        val firstRef = engine.spectrumBands.value
        engine.renderStepStereoPcm(proj, step = 1, sampleCount = 1024)
        val secondRef = engine.spectrumBands.value
        assertNotSame("Ping-pong FFT buffers must alternate references so StateFlow emits", firstRef, secondRef)
        assertTrue(firstRef.all { it.isFinite() && it in 0f..1f })
        assertTrue(secondRef.all { it.isFinite() && it in 0f..1f })
        engine.release()
    }

    @Test
    fun aiCritique_recommendsAndConfiguresMasterGlueCompressorPerGenre() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val hotUncompressed = base.copy(
            masterGain = 1.15f,
            mix = base.mix.copy(compEnabled = false),
        )
        val report = AiMixCritiqueEngine.analyze(hotUncompressed, GenreCritiqueProfile.HOUSE_TECHNO)
        assertTrue(CritiqueFixId.ENABLE_MASTER_GLUE in report.issues.map { it.fixId })

        val fixedHouse = AiMixCritiqueEngine.applyFix(hotUncompressed, CritiqueFixId.ENABLE_MASTER_GLUE, GenreCritiqueProfile.HOUSE_TECHNO)
        assertTrue(fixedHouse.mix.compEnabled)
        assertEquals(3.5f, fixedHouse.mix.compRatio, 0.01f)

        val fixedAmbient = AiMixCritiqueEngine.applyFix(hotUncompressed, CritiqueFixId.ENABLE_MASTER_GLUE, GenreCritiqueProfile.AMBIENT_LOFI)
        assertTrue(fixedAmbient.mix.compEnabled)
        assertTrue("Ambient glue should be gentler than House/Techno", fixedAmbient.mix.compRatio < fixedHouse.mix.compRatio)
        assertFalse(base.mix.compEnabled)
    }
}
