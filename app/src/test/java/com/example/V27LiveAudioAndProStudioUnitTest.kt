package com.example

import com.example.domain.ai.AiTransitionGenerator
import com.example.domain.audio.DspAudioEngine
import com.example.domain.audio.MidiHardwareBridge
import com.example.domain.audio.ParsedMidiMessage
import com.example.domain.audio.VocalPitchAndDoublerProcessor
import com.example.domain.model.ArrangementSection
import com.example.domain.model.AudioLoopClip
import com.example.domain.model.DrumVoice
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.PatternSlot
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class V27LiveAudioAndProStudioUnitTest {

    @After
    fun tearDown() {
        DspAudioEngine.clearAudioLoops()
    }

    @Test
    fun `vocal pitch correction moves off-pitch sine toward scale note and doubler widens stereo`() {
        val sr = 22050
        val len = sr / 2 // 0.5s clean tone at 453 Hz (between A4=440 and A#4=466, closest in A minor is A4=440)
        val inputFreq = 453.0
        val pcm = ShortArray(len) { i ->
            val v = sin(2.0 * PI * inputFreq * i / sr) * 0.65
            (v * 32767.0).toInt().toShort()
        }

        // Verify YIN pitch detector detects ~453 Hz
        val floatIn = FloatArray(len) { pcm[it] / 32768f }
        val estBefore = VocalPitchAndDoublerProcessor.estimateFundamentalHz(floatIn, 2000, 768, sr)
        assertNotNull(estBefore)
        assertTrue("Expected ~453Hz before correction, got $estBefore", abs(estBefore!! - 453f) < 12f)

        // Apply full scale-locked pitch correction (no doubler)
        val corrected = VocalPitchAndDoublerProcessor.processPitchCorrectionAndDoubler(
            pcmMono = pcm,
            sampleRate = sr,
            rootKey = MusicalKey.A,
            scale = MusicalScale.MINOR,
            pitchCorrectionAmount = 1.0f,
            doublerAmount = 0f,
        )
        assertEquals(len, corrected.left.size)
        assertEquals(len, corrected.right.size)

        val floatAfter = FloatArray(len) { corrected.left[it] / 32768f }
        val estAfter = VocalPitchAndDoublerProcessor.estimateFundamentalHz(floatAfter, 3000, 768, sr)
        assertNotNull(estAfter)
        assertTrue(
            "Pitch correction should pull 453Hz closer to A4=440Hz (before=$estBefore, after=$estAfter)",
            abs(estAfter!! - 440f) < abs(estBefore - 440f),
        )

        // Apply stereo chorus doubler -> left and right channels must diverge cleanly
        val doubled = VocalPitchAndDoublerProcessor.processPitchCorrectionAndDoubler(
            pcmMono = pcm,
            sampleRate = sr,
            rootKey = MusicalKey.A,
            scale = MusicalScale.MINOR,
            pitchCorrectionAmount = 0f,
            doublerAmount = 0.85f,
        )
        var stereoDiffSum = 0L
        for (i in 1000 until len) {
            stereoDiffSum += abs(doubled.left[i].toInt() - doubled.right[i].toInt())
        }
        assertTrue("Stereo doubler should produce genuine L/R stereo difference", stereoDiffSum > 50_000L)
    }

    @Test
    fun `dsp engine metronome clicks only when enabled live and keeps offline renders click-free`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val silentProject = base.copy(
            tracks = base.tracks.map { it.copy(muted = true, notes = emptyList()) },
            audioLoopClips = emptyList(),
            metronomeEnabled = true,
        )
        val engine = DspAudioEngine()
        engine.metronomeEnabled = true
        engine.metronomeVolume = 0.8f

        val samplesPerStep = 2048
        val offlineBuf = engine.renderStepStereoFloats(
            project = silentProject,
            step = 0,
            sampleCount = samplesPerStep,
            includeMetronomeClick = false,
        )
        val liveClickBuf = engine.renderStepStereoFloats(
            project = silentProject,
            step = 0,
            sampleCount = samplesPerStep,
            includeMetronomeClick = true,
        )

        val offlinePeak = offlineBuf.maxOfOrNull { abs(it) } ?: 0f
        val livePeak = liveClickBuf.maxOfOrNull { abs(it) } ?: 0f
        assertTrue("Offline export render must stay click-free ($offlinePeak)", offlinePeak < 0.01f)
        assertTrue("Live metronome step 0 click must be clearly audible ($livePeak)", livePeak > 0.08f)
    }

    @Test
    fun `dsp engine mixes registered audio loop clips into stereo render`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val clipId = "loop_test_unit"
        val clipSamples = ShortArray(22050) { i ->
            (sin(2.0 * PI * 330.0 * i / 22050.0) * 16000.0).toInt().toShort()
        }
        DspAudioEngine.registerAudioLoop(clipId, clipSamples, clipSamples, sampleRate = 22050)

        val silentWithClip = base.copy(
            tracks = base.tracks.map { it.copy(muted = true, notes = emptyList()) },
            audioLoopClips = listOf(
                AudioLoopClip(
                    id = clipId,
                    name = "Vocal Hook",
                    filePath = "/tmp/fake.wav",
                    bars = 2,
                    sampleRate = 22050,
                    volume = 0.9f,
                    muted = false,
                ),
            ),
        )
        val engine = DspAudioEngine()
        val out = engine.renderStepStereoFloats(
            project = silentWithClip,
            step = 0,
            sampleCount = 2048,
            includeMetronomeClick = false,
        )
        val peak = out.maxOfOrNull { abs(it) } ?: 0f
        assertTrue("Audio loop clip must be mixed into stereo output (peak=$peak)", peak > 0.05f)
    }

    @Test
    fun `ai transition generator adds fx risers, drum fills, and sweeps while preserving locked tracks`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val projectWithSections = base.copy(
            arrangement = listOf(
                ArrangementSection(id = "s1", type = SectionType.BUILD_UP, label = "Build", bars = 4, energy = 0.55f, filterSweep = false, activeTracks = listOf(TrackType.DRUMS, TrackType.MAIN_BASS)),
                ArrangementSection(id = "s2", type = SectionType.DROP, label = "Drop", bars = 8, energy = 0.95f, filterSweep = false, activeTracks = listOf(TrackType.DRUMS, TrackType.MAIN_BASS)),
            ),
            tracks = base.tracks.map { trk ->
                if (trk.type == TrackType.MAIN_BASS) trk.copy(locked = true) else trk
            },
        )
        val originalBass = projectWithSections.tracks.first { it.type == TrackType.MAIN_BASS }

        val result = AiTransitionGenerator.generateTransitionsAndFills(projectWithSections)
        assertTrue(result.transitionsCount >= 1)
        assertTrue(result.updatedProject.arrangement.first().filterSweep)

        val fxTrack = result.updatedProject.tracks.first { it.type == TrackType.FX }
        assertTrue("FX riser notes should be populated", fxTrack.notes.isNotEmpty())
        assertEquals(16, fxTrack.cutoffAutomation.size)

        val bankB = result.updatedProject.patternBanks.firstOrNull { it.slot == PatternSlot.B }
        assertNotNull(bankB)
        val snare = bankB!!.rows.first { it.voice == DrumVoice.SNARE }
        assertTrue("Snare fill steps should be active at end of bar", snare.steps.takeLast(4).any { it })

        val updatedBass = result.updatedProject.tracks.first { it.type == TrackType.MAIN_BASS }
        assertEquals("Locked track must remain untouched", originalBass, updatedBass)
    }

    @Test
    fun `midi hardware packet parser decodes note on, note off, running status, cc, and pitch bend`() {
        // NoteOn C4 (60) vel=100, then running-status NoteOn E4 (64) vel=0 (-> NoteOff), CC#74 (cutoff)=64, PitchBend center (0, 64)
        val packet = byteArrayOf(
            0x90.toByte(), 60, 100,
            64, 0,
            0xB0.toByte(), 74, 64,
            0xE0.toByte(), 0x00, 0x40,
        )
        val parsed = MidiHardwareBridge.parseMidiPacket(packet)
        assertEquals(4, parsed.size)
        assertTrue(parsed[0] is ParsedMidiMessage.NoteOn)
        assertEquals(60, (parsed[0] as ParsedMidiMessage.NoteOn).note)
        assertTrue(parsed[1] is ParsedMidiMessage.NoteOff)
        assertEquals(64, (parsed[1] as ParsedMidiMessage.NoteOff).note)
        assertTrue(parsed[2] is ParsedMidiMessage.ControlChange)
        assertEquals(74, (parsed[2] as ParsedMidiMessage.ControlChange).controller)
        assertTrue(parsed[3] is ParsedMidiMessage.PitchBend)
        assertTrue(abs((parsed[3] as ParsedMidiMessage.PitchBend).bendNormalized) < 0.02f)
    }
}
