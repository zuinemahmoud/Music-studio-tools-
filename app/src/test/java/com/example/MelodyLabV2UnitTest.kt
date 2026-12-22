package com.example

import com.example.domain.ai.CustomApiProviderService
import com.example.domain.audio.AudioToMidiAnalyzer
import com.example.domain.creative.LyricsGenerator
import com.example.domain.creative.MusicScriptGenerator
import com.example.domain.creative.SvgCoverGenerator
import com.example.domain.model.CoverDesign
import com.example.domain.model.CoverStyle
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.DrumVoice
import com.example.domain.model.PatternSlot
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.SequencerEngine
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MelodyLabV2UnitTest {

    @Test
    fun `sequencer supports 16 32 and 64 steps with all 13 drum voices`() {
        val b16 = SequencerEngine.buildPresetBank("Deep House", PatternSlot.A, 16)
        val b32 = SequencerEngine.buildPresetBank("UK Garage 2-Step", PatternSlot.B, 32)
        val b64 = SequencerEngine.buildPresetBank("Afro House", PatternSlot.C, 64)

        assertEquals(16, b16.stepCount)
        assertEquals(32, b32.stepCount)
        assertEquals(64, b64.stepCount)
        assertEquals(13, b16.rows.size)
        assertEquals(13, b32.rows.size)
        assertEquals(13, b64.rows.size)
        assertTrue(b64.rows.all { it.steps.size == 64 && it.stepDetails.size == 64 })
    }

    @Test
    fun `euclidean rhythm distributes pulses accurately and supports shift reverse fill`() {
        val euc = SequencerEngine.euclideanPattern(steps = 16, pulses = 5, rotation = 0)
        assertEquals(16, euc.size)
        assertEquals(5, euc.count { it })

        val row = SequencerEngine.buildRowFromIndices(DrumVoice.SNARE, listOf(0, 4), 16)
        val shifted = SequencerEngine.shiftRow(row, 1)
        assertTrue(shifted.steps[1])
        assertTrue(shifted.steps[5])
        assertFalse(shifted.steps[0])

        val reversed = SequencerEngine.reverseRow(row)
        assertTrue(reversed.steps[15])
        assertTrue(reversed.steps[11])

        val bank = SequencerEngine.buildPresetBank("Deep House", PatternSlot.A, 16)
        val filled = SequencerEngine.applyFillToLastBeat(bank)
        val snare = filled.rows.first { it.voice == DrumVoice.SNARE }
        assertTrue(snare.stepDetails.takeLast(4).all { it.active })
    }

    @Test
    fun `multilingual lyrics generator creates structured lyrics in FR EN AR`() {
        val fr = LyricsGenerator.generate("p1", "Nuit", "Français", "la mer", "Hypnotic", "Deep House", "AABB", 124, "Balanced", seed = 1L)
        val en = LyricsGenerator.generate("p1", "Night", "English", "neon rain", "Nocturnal", "Synthwave", "ABAB", 110, "Balanced", seed = 2L)
        val ar = LyricsGenerator.generate("p1", "Layl", "العربية", "النجوم", "Hopeful", "Afro House", "Free", 120, "Balanced", seed = 3L)

        assertTrue(fr.sections.size >= 4)
        assertTrue(fr.toPlainText().contains("[Chorus]"))
        assertTrue(en.toMarkdown().contains("## Verse 1"))
        assertTrue(ar.sections.any { it.lines.any { l -> l.contains("النجوم") } })
        assertTrue(LyricsGenerator.suggestRhymes("nuit", "Français").isNotEmpty())
    }

    @Test
    fun `music script generator builds simple detailed structured and validated json`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val bundle = MusicScriptGenerator.buildBundle(project, subGenre = "Hypnotic Organic", mood = "Hypnotic")

        assertTrue(bundle.simplePrompt.contains("${project.bpm} BPM"))
        assertTrue(bundle.detailedPrompt.contains("NEGATIVE PROMPT"))
        assertTrue(bundle.structuredScript.contains("STRUCTURED MUSIC SCRIPT"))
        assertTrue(bundle.musicalJson.contains("\"schemaVersion\""))
        assertTrue(bundle.musicalJson.contains("\"bpm\""))
    }

    @Test
    fun `svg cover generator produces valid xml and escapes unsafe characters`() {
        val design = CoverDesign(
            id = "c1",
            projectId = "p1",
            title = "Echo & <Pulse>",
            subtitle = "\"Midnight\" Edit",
            artist = "A&B",
            album = "EP 01",
            style = CoverStyle.ORBITAL_VINYL,
        )
        val svg = SvgCoverGenerator.generateSvg(design)
        assertTrue(svg.startsWith("<?xml version=\"1.0\""))
        assertTrue(svg.contains("<svg xmlns=\"http://www.w3.org/2000/svg\""))
        assertTrue(svg.contains("</svg>"))
        assertTrue(svg.contains("Echo &amp; &lt;Pulse&gt;"))
        assertFalse(svg.contains("<Pulse>"))
    }

    @Test
    fun `custom api provider builds url parses openai response and fails over on 500`() = runBlocking {
        val mockInterceptor = Interceptor { chain ->
            val url = chain.request().url.toString()
            val (code, body) = if (url.contains("primary-down")) {
                500 to """{"error":"service unavailable"}"""
            } else {
                200 to """{"choices":[{"message":{"content":"OK"}}]}"""
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code == 200) "OK" else "Error")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val svc = CustomApiProviderService(OkHttpClient.Builder().addInterceptor(mockInterceptor).build())
        assertEquals(
            "https://api.example.com/v1/chat/completions",
            svc.buildEndpointUrl("https://api.example.com/", "v1/chat/completions"),
        )
        val p1 = CustomAiProvider("p1", "PrimaryDown", "https://primary-down.test", "/v1/chat/completions", "m1", priority = 1)
        val p2 = CustomAiProvider("p2", "BackupOk", "https://backup-ok.test", "/v1/chat/completions", "m2", priority = 2, isFallback = true)

        val result = svc.sendWithFailover(
            providers = listOf(p1, p2),
            keyLookup = { "dummy-test-key" },
            systemPrompt = "sys",
            userPrompt = "hi",
        )
        assertTrue("Expected ok but got error: ${result.errorMessage}", result.ok)
        assertEquals("BackupOk", result.providerName)
        assertEquals("OK", result.content)
    }

    @Test
    fun `audio to midi analyzer detects monophonic 440hz A4 as midi 69`() {
        val sr = 16000
        val samples = ShortArray(sr / 2) { i ->
            (sin(2.0 * PI * 440.0 * i / sr) * 26000).toInt().toShort()
        }
        val notes = AudioToMidiAnalyzer.analyzeMonophonicPcm(samples, sr, bpm = 120)
        assertTrue("Expected at least one detected note", notes.isNotEmpty())
        assertEquals(69, notes.first().midiNote)
        assertTrue(notes.first().confidence > 0.7f)
    }
}
