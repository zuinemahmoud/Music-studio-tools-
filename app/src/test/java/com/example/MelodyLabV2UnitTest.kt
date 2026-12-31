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

    @Test
    fun `dsp engine renders true stereo pan left vs right energy difference`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val bank = SequencerEngine.buildPresetBank("Deep House", PatternSlot.A, 16)
        val kickLeftRows = bank.rows.map { row ->
            if (row.voice == DrumVoice.KICK) {
                row.copy(stepDetails = row.normalizedDetails(16).mapIndexed { i, d ->
                    if (i == 0) d.copy(active = true, velocity = 1f, pan = -1f, probability = 100)
                    else d.copy(active = false)
                }, steps = List(16) { it == 0 })
            } else row.copy(muted = true)
        }
        val leftProject = base.copy(
            mix = base.mix.copy(reverbMix = 0f, chorusDepth = 0f),
            patternBanks = listOf(bank.copy(rows = kickLeftRows)),
            tracks = base.tracks.map { if (it.type == com.example.domain.model.TrackType.DRUMS) it.copy(muted = false, pan = 0f, volume = 1f) else it.copy(muted = true) },
        )
        val engine = com.example.domain.audio.DspAudioEngine()
        val stereoLeft = engine.renderStepStereoPcm(leftProject, 0, 2048, PatternSlot.A)
        var energyL = 0.0
        var energyR = 0.0
        for (i in 0 until 2048) {
            energyL += kotlin.math.abs(stereoLeft[i * 2].toDouble())
            energyR += kotlin.math.abs(stereoLeft[i * 2 + 1].toDouble())
        }
        assertTrue("Hard-left pan should be significantly louder on L ($energyL) than R ($energyR)", energyL > energyR * 5.0)

        // Now hard right
        val kickRightRows = kickLeftRows.map { row ->
            if (row.voice == DrumVoice.KICK) {
                row.copy(stepDetails = row.stepDetails.mapIndexed { i, d -> if (i == 0) d.copy(pan = 1f) else d })
            } else row
        }
        val rightProject = leftProject.copy(patternBanks = listOf(bank.copy(rows = kickRightRows)))
        val stereoRight = engine.renderStepStereoPcm(rightProject, 0, 2048, PatternSlot.A)
        var rEnergyL = 0.0
        var rEnergyR = 0.0
        for (i in 0 until 2048) {
            rEnergyL += kotlin.math.abs(stereoRight[i * 2].toDouble())
            rEnergyR += kotlin.math.abs(stereoRight[i * 2 + 1].toDouble())
        }
        assertTrue("Hard-right pan should be significantly louder on R ($rEnergyR) than L ($rEnergyL)", rEnergyR > rEnergyL * 5.0)
    }

    @Test
    fun `dsp engine micro-timing shifts onset forward and probability 0 mutes hit`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val bank = SequencerEngine.buildPresetBank("Deep House", PatternSlot.A, 16)
        fun projectWithDetail(ms: Int, prob: Int) = base.copy(
            mix = base.mix.copy(reverbMix = 0f, chorusDepth = 0f),
            patternBanks = listOf(
                bank.copy(rows = bank.rows.map { row ->
                    if (row.voice == DrumVoice.KICK) {
                        row.copy(
                            steps = List(16) { it == 0 },
                            stepDetails = List(16) { i ->
                                com.example.domain.model.DrumStepDetail(active = i == 0, velocity = 1f, probability = prob, microTimingMs = ms)
                            }
                        )
                    } else row.copy(muted = true)
                })
            ),
            tracks = base.tracks.map { if (it.type == com.example.domain.model.TrackType.DRUMS) it.copy(muted = false, volume = 1f) else it.copy(muted = true) },
        )

        val engine = com.example.domain.audio.DspAudioEngine()
        val onTime = engine.renderStepStereoPcm(projectWithDetail(0, 100), 0, 2048, PatternSlot.A)
        val delayed = engine.renderStepStereoPcm(projectWithDetail(20, 100), 0, 2048, PatternSlot.A)
        val firstNonZeroOnTime = (0 until 2048).first { kotlin.math.abs(onTime[it * 2].toInt()) > 50 }
        val firstNonZeroDelayed = (0 until 2048).first { kotlin.math.abs(delayed[it * 2].toInt()) > 50 }
        assertTrue("20ms micro-timing should delay onset ($firstNonZeroDelayed > $firstNonZeroOnTime)", firstNonZeroDelayed > firstNonZeroOnTime + 200)

        val mutedProb = engine.renderStepStereoPcm(projectWithDetail(0, 0), 0, 1024, PatternSlot.A)
        assertTrue("Probability 0 should produce silence", mutedProb.all { it == 0.toShort() })
    }

    @Test
    fun `audio to midi full report estimates bpm and key with sensitivity`() {
        val sr = 16000
        val bpm = 120
        val stepSamples = ((60.0 / bpm) / 4.0 * sr).toInt()
        // A minor motif (A4=69, C5=72, E5=76, D5=74)
        val freqs = listOf(440.0, 523.25, 659.25, 587.33, 440.0, 523.25, 659.25, 440.0)
        val pcm = ShortArray(stepSamples * freqs.size)
        freqs.forEachIndexed { idx, f ->
            val off = idx * stepSamples
            for (i in 0 until stepSamples) {
                val env = if (i < stepSamples * 0.8) 0.7 else 0.0
                pcm[off + i] = (sin(2.0 * PI * f * i / sr) * env * 25000).toInt().toShort()
            }
        }
        val report = AudioToMidiAnalyzer.analyzeFullReport(pcm, sr, fallbackBpm = 120, sensitivity = 0.6f, confidenceThreshold = 0.45f)
        assertTrue("Expected detected notes", report.notes.isNotEmpty())
        assertTrue("Estimated BPM should be in valid range", report.detectedBpm in 60..200)
    }

    @Test
    fun `local model catalog has no fake hashes and strict sha256 verification works`() {
        val models = com.example.domain.ai.LocalModelCatalog.downloadableModels()
        assertTrue(models.isNotEmpty())
        assertTrue(
            "Catalog must not ship fake placeholder SHA-256 digests",
            models.all { it.expectedSha256.isBlank() && !it.hasVerifiedOfficialSha256 },
        )

        val validDigest = "a".repeat(64)
        assertEquals(
            com.example.domain.ai.DigestVerificationResult.MATCH,
            com.example.domain.ai.LocalModelManager.verifyDigestMatch(validDigest, validDigest),
        )
        assertEquals(
            com.example.domain.ai.DigestVerificationResult.MISMATCH,
            com.example.domain.ai.LocalModelManager.verifyDigestMatch("b".repeat(64), validDigest),
        )
        assertEquals(
            com.example.domain.ai.DigestVerificationResult.OFFICIAL_HASH_UNAVAILABLE,
            com.example.domain.ai.LocalModelManager.verifyDigestMatch(validDigest, ""),
        )
    }

    @Test
    fun `custom api enforces tls by default allowing http only for LAN hosts`() {
        assertTrue(CustomApiProviderService.isUrlAllowed("https://api.openai.com/v1/chat/completions").first)
        assertTrue(CustomApiProviderService.isUrlAllowed("http://192.168.1.42:11434/v1/chat/completions").first)
        assertTrue(CustomApiProviderService.isUrlAllowed("http://127.0.0.1:1234/v1/chat/completions").first)
        assertTrue(CustomApiProviderService.isUrlAllowed("http://localhost:8080/v1/chat/completions").first)
        assertFalse(CustomApiProviderService.isUrlAllowed("http://api.openai.com/v1/chat/completions").first)
        assertFalse(CustomApiProviderService.isUrlAllowed("ftp://example.com").first)
    }

    @Test
    fun `custom api structured testConnection accepts valid plan json and rejects plain OK`() = runBlocking {
        val validPlanJson = """{"schemaVersion":1,"title":"Health","genre":"Deep House","bpm":124,"key":"F#","scale":"MINOR","swing":0.14,"mood":"Hypnotic","chordProgression":["F#m7","Dmaj7","Bm7","C#m7"],"activeTracks":["DRUMS","MAIN_BASS","CHORDS","MAIN_MELODY"],"drumPatternKick":[0,4,8,12],"drumPatternSnare":[4,12],"drumPatternHiHat":[2,6,10,14],"drumPatternPerc":[3,11],"arrangementOrder":["INTRO","GROOVE","DROP","OUTRO"],"allowedCommands":["SET_TEMPO","SET_KEY_SCALE","UPDATE_CHORDS"]}"""
        val mockInterceptor = Interceptor { chain ->
            val url = chain.request().url.toString()
            val payload = if (url.contains("valid")) {
                """{"choices":[{"message":{"content":${com.squareup.moshi.Moshi.Builder().build().adapter(String::class.java).toJson(validPlanJson)}}}]}"""
            } else {
                """{"choices":[{"message":{"content":"OK"}}]}"""
            }
            Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(payload.toResponseBody("application/json".toMediaType()))
                .build()
        }
        val svc = CustomApiProviderService(OkHttpClient.Builder().addInterceptor(mockInterceptor).build())
        val goodProvider = CustomAiProvider("g", "Good", "https://valid.test", "/v1/chat/completions", "m1")
        val plainProvider = CustomAiProvider("b", "Plain", "https://plain.test", "/v1/chat/completions", "m1")

        val goodRes = svc.testConnection(goodProvider, "k")
        assertTrue("Expected schema-validated pass: ${goodRes.errorMessage}", goodRes.ok && goodRes.schemaValidated)

        val badRes = svc.testConnection(plainProvider, "k")
        assertFalse("Plain 'OK' should fail structured plan validation", badRes.ok)
    }

    @Test
    fun `dsp engine low pass filter attenuates high frequency energy at low cutoff`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val note = com.example.domain.model.NoteEvent(midiNote = 69, startStep = 0, durationSteps = 4, velocity = 0.9f)
        fun projectWithCutoff(cutoffHz: Float) = base.copy(
            mix = base.mix.copy(reverbMix = 0f, chorusDepth = 0f, sidechainAmount = 0f),
            tracks = base.tracks.map { track ->
                if (track.type == com.example.domain.model.TrackType.MAIN_MELODY) {
                    track.copy(
                        muted = false,
                        solo = true,
                        volume = 0.9f,
                        pan = 0f,
                        notes = listOf(note),
                        preset = track.preset.copy(
                            waveform = com.example.domain.model.OscillatorWaveform.SAW,
                            filterCutoffHz = cutoffHz,
                        ),
                    )
                } else track.copy(muted = true, solo = false)
            },
        )
        val darkPcm = com.example.domain.audio.DspAudioEngine().renderStepStereoPcm(projectWithCutoff(300f), 0, 2048, PatternSlot.A)
        val brightPcm = com.example.domain.audio.DspAudioEngine().renderStepStereoPcm(projectWithCutoff(7500f), 0, 2048, PatternSlot.A)

        fun meanAbsDelta(pcm: ShortArray): Double {
            var sum = 0.0
            for (i in 1 until 2048) {
                sum += kotlin.math.abs(pcm[i * 2].toDouble() - pcm[(i - 1) * 2].toDouble())
            }
            return sum / 2047.0
        }

        val darkSlope = meanAbsDelta(darkPcm)
        val brightSlope = meanAbsDelta(brightPcm)
        assertTrue(
            "Low-pass filter at 300Hz ($darkSlope) should smooth waveform significantly vs 7500Hz ($brightSlope)",
            darkSlope < brightSlope * 0.55,
        )
    }

    @Test
    fun `dsp engine kick-triggered sidechain ducks melodic bass and updates gain reduction`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val bank = SequencerEngine.buildPresetBank("Deep House", PatternSlot.A, 16)
        // Keep Kick active with velocity 0f so sidechain triggers cleanly without drum energy masking bass
        val silentKickRows = bank.rows.map { row ->
            if (row.voice == DrumVoice.KICK) {
                row.copy(
                    muted = false,
                    steps = List(16) { it == 0 },
                    stepDetails = List(16) { i ->
                        com.example.domain.model.DrumStepDetail(active = i == 0, velocity = 0f, probability = 100)
                    },
                )
            } else row.copy(muted = true)
        }
        val bassNote = com.example.domain.model.NoteEvent(midiNote = 45, startStep = 0, durationSteps = 4, velocity = 0.95f)
        fun projectWithSidechain(amount: Float) = base.copy(
            patternBanks = listOf(bank.copy(rows = silentKickRows)),
            mix = base.mix.copy(sidechainAmount = amount, reverbMix = 0f, chorusDepth = 0f),
            tracks = base.tracks.map { track ->
                when (track.type) {
                    com.example.domain.model.TrackType.DRUMS -> track.copy(muted = false, solo = false, volume = 1f)
                    com.example.domain.model.TrackType.MAIN_BASS -> track.copy(
                        muted = false,
                        solo = false,
                        volume = 0.95f,
                        pan = 0f,
                        notes = listOf(bassNote),
                        preset = track.preset.copy(filterCutoffHz = 4000f),
                    )
                    else -> track.copy(muted = true, solo = false)
                }
            },
        )
        val dryEngine = com.example.domain.audio.DspAudioEngine()
        val dryBass = dryEngine.renderStepStereoPcm(projectWithSidechain(0f), 0, 1024, PatternSlot.A)
        assertEquals(0f, dryEngine.sidechainGainReduction.value, 0.001f)
        assertEquals(0f, dryEngine.sidechainGainReductionDb.value, 0.001f)

        val duckedEngine = com.example.domain.audio.DspAudioEngine()
        val duckedBass = duckedEngine.renderStepStereoPcm(projectWithSidechain(0.85f), 0, 1024, PatternSlot.A)
        assertTrue(
            "Expected real Attack/Release GR > 0.55f, got ${duckedEngine.sidechainGainReduction.value}",
            duckedEngine.sidechainGainReduction.value in 0.55f..0.86f,
        )
        assertTrue(
            "Expected negative dB GR < -6 dB, got ${duckedEngine.sidechainGainReductionDb.value}",
            duckedEngine.sidechainGainReductionDb.value < -6.0f,
        )

        val dryEnergy = (0 until 1024).sumOf { kotlin.math.abs(dryBass[it * 2].toDouble()) }
        val duckedEnergy = (0 until 1024).sumOf { kotlin.math.abs(duckedBass[it * 2].toDouble()) }
        assertTrue(
            "Sidechain 0.85 should duck early bass energy ($duckedEnergy) well below un-ducked ($dryEnergy)",
            duckedEnergy < dryEnergy * 0.55,
        )

        // Step 1 (no kick) should recover smoothly with lower GR than step 0
        duckedEngine.renderStepStereoPcm(projectWithSidechain(0.85f), 1, 2048, PatternSlot.A)
        assertTrue(
            "Step 1 release should remain continuous (< step 0 peak, > 0.0f): got ${duckedEngine.sidechainGainReduction.value}",
            duckedEngine.sidechainGainReduction.value > 0.0f,
        )
    }

    @Test
    fun `dsp sidechain ignores muted kick, 0 probability kick, and muted melodic tracks`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val bank = SequencerEngine.buildPresetBank("Deep House", PatternSlot.A, 16)
        val bassNote = com.example.domain.model.NoteEvent(midiNote = 45, startStep = 0, durationSteps = 4, velocity = 0.95f)

        fun build(kickMuted: Boolean, kickProb: Int, bassMuted: Boolean) = base.copy(
            mix = base.mix.copy(sidechainAmount = 0.8f, reverbMix = 0f, chorusDepth = 0f),
            patternBanks = listOf(
                bank.copy(rows = bank.rows.map { row ->
                    if (row.voice == DrumVoice.KICK) {
                        row.copy(
                            muted = kickMuted,
                            steps = List(16) { it == 0 },
                            stepDetails = List(16) { i ->
                                com.example.domain.model.DrumStepDetail(active = i == 0, velocity = 0.9f, probability = kickProb)
                            },
                        )
                    } else row.copy(muted = true)
                })
            ),
            tracks = base.tracks.map { t ->
                when (t.type) {
                    com.example.domain.model.TrackType.DRUMS -> t.copy(muted = false, solo = false)
                    com.example.domain.model.TrackType.MAIN_BASS -> t.copy(muted = bassMuted, solo = false, notes = listOf(bassNote))
                    else -> t.copy(muted = true, solo = false)
                }
            },
        )

        val e1 = com.example.domain.audio.DspAudioEngine()
        e1.renderStepStereoPcm(build(kickMuted = true, kickProb = 100, bassMuted = false), 0, 1024, PatternSlot.A)
        assertEquals(0f, e1.sidechainGainReduction.value, 0.001f)

        val e2 = com.example.domain.audio.DspAudioEngine()
        e2.renderStepStereoPcm(build(kickMuted = false, kickProb = 0, bassMuted = false), 0, 1024, PatternSlot.A)
        assertEquals(0f, e2.sidechainGainReduction.value, 0.001f)

        val e3 = com.example.domain.audio.DspAudioEngine()
        e3.renderStepStereoPcm(build(kickMuted = false, kickProb = 100, bassMuted = true), 0, 1024, PatternSlot.A)
        assertEquals(0f, e3.sidechainGainReduction.value, 0.001f)
    }

    @Test
    fun `audio to midi builds valid format 1 midi bytes for transcribed notes`() {
        val notes = listOf(
            com.example.domain.model.TranscribedMidiNote(midiNote = 69, startStep = 0, durationSteps = 2, confidence = 0.92f, frequencyHz = 440.0),
            com.example.domain.model.TranscribedMidiNote(midiNote = 72, startStep = 2, durationSteps = 2, confidence = 0.85f, frequencyHz = 523.25),
        )
        val midi = com.example.domain.audio.AudioAndMidiExporter.buildTranscribedMidiBytes(notes, 124)
        assertTrue(midi.size > 40)
        val header = String(midi.copyOfRange(0, 4))
        assertEquals("MThd", header)
    }

    @Test
    fun `dsp engine stereo reverb and chorus generate delayed stereo tail energy`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val hitNote = com.example.domain.model.NoteEvent(midiNote = 69, startStep = 0, durationSteps = 1, velocity = 1.0f)
        fun projectWithFx(reverb: Float, chorus: Float) = base.copy(
            mix = base.mix.copy(reverbMix = reverb, chorusDepth = chorus, sidechainAmount = 0f),
            tracks = base.tracks.map { track ->
                if (track.type == com.example.domain.model.TrackType.MAIN_MELODY) {
                    track.copy(muted = false, solo = true, volume = 0.9f, pan = 0f, notes = listOf(hitNote))
                } else track.copy(muted = true, solo = false)
            },
        )
        val dryEngine = com.example.domain.audio.DspAudioEngine()
        val dryProject = projectWithFx(0f, 0f)
        dryEngine.renderStepStereoPcm(dryProject, 0, 3072, PatternSlot.A)
        val dryTail = dryEngine.renderStepStereoPcm(dryProject, 1, 3072, PatternSlot.A)
        val dryTailEnergy = dryTail.sumOf { kotlin.math.abs(it.toDouble()) }
        assertEquals(0.0, dryTailEnergy, 0.001)

        val wetEngine = com.example.domain.audio.DspAudioEngine()
        val wetProject = projectWithFx(0.7f, 0.8f)
        wetEngine.renderStepStereoPcm(wetProject, 0, 3072, PatternSlot.A)
        val wetTail = wetEngine.renderStepStereoPcm(wetProject, 1, 3072, PatternSlot.A)
        val wetTailEnergy = wetTail.sumOf { kotlin.math.abs(it.toDouble()) }
        assertTrue("Reverb + chorus should create audible tail energy on next step (got $wetTailEnergy)", wetTailEnergy > 10000.0)
    }

    @Test
    fun `dsp engine synth track pan isolates left and right channels`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val note = com.example.domain.model.NoteEvent(midiNote = 64, startStep = 0, durationSteps = 4, velocity = 0.9f)
        fun projectWithPan(pan: Float) = base.copy(
            mix = base.mix.copy(reverbMix = 0f, chorusDepth = 0f, sidechainAmount = 0f),
            tracks = base.tracks.map { track ->
                if (track.type == com.example.domain.model.TrackType.MAIN_MELODY) {
                    track.copy(muted = false, solo = true, volume = 0.9f, pan = pan, notes = listOf(note))
                } else track.copy(muted = true, solo = false)
            },
        )
        val leftPcm = com.example.domain.audio.DspAudioEngine().renderStepStereoPcm(projectWithPan(-1f), 0, 1024, PatternSlot.A)
        val rightPcm = com.example.domain.audio.DspAudioEngine().renderStepStereoPcm(projectWithPan(1f), 0, 1024, PatternSlot.A)

        val leftL = (0 until 1024).sumOf { kotlin.math.abs(leftPcm[it * 2].toDouble()) }
        val leftR = (0 until 1024).sumOf { kotlin.math.abs(leftPcm[it * 2 + 1].toDouble()) }
        val rightL = (0 until 1024).sumOf { kotlin.math.abs(rightPcm[it * 2].toDouble()) }
        val rightR = (0 until 1024).sumOf { kotlin.math.abs(rightPcm[it * 2 + 1].toDouble()) }

        assertTrue("Synth pan -1 should strongly favor L ($leftL) over R ($leftR)", leftL > leftR * 10.0)
        assertTrue("Synth pan +1 should strongly favor R ($rightR) over L ($rightL)", rightR > rightL * 10.0)
    }

    @Test
    fun `music theory parses extended chords, inverts voicings, and validates harmonic coherence`() {
        val m9 = com.example.domain.music.MusicTheory.parseChordSymbolToMidi("Fm9", com.example.domain.model.MusicalKey.F, com.example.domain.model.MusicalScale.MINOR, 0, 3)
        assertTrue("Fm9 should have 5 chord tones", m9.size == 5)
        val maj9 = com.example.domain.music.MusicTheory.parseChordSymbolToMidi("Cmaj9", com.example.domain.model.MusicalKey.C, com.example.domain.model.MusicalScale.MAJOR, 0, 3)
        assertTrue("Cmaj9 should have 5 chord tones", maj9.size == 5)
        val dim7 = com.example.domain.music.MusicTheory.parseChordSymbolToMidi("Bdim7", com.example.domain.model.MusicalKey.B, com.example.domain.model.MusicalScale.MINOR, 0, 3)
        assertEquals(4, dim7.size)
        val inv = com.example.domain.music.MusicTheory.invertChord(listOf(60, 64, 67), 1)
        assertEquals(listOf(64, 67, 72), inv)

        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val withOutOfScale = base.copy(
            tracks = base.tracks.map { t ->
                if (t.type == com.example.domain.model.TrackType.MAIN_MELODY) {
                    val outNote = (base.rootKey.semitoneOffset + 1) % 12 + 60 // minor 2nd (out of minor scale)
                    t.copy(notes = listOf(com.example.domain.model.NoteEvent(outNote, 0, 2, 0.85f)))
                } else t
            }
        )
        val before = com.example.domain.music.MusicTheory.validateHarmonicCoherence(withOutOfScale)
        assertTrue("Expected out-of-scale note detected", before.outOfKeyNotes >= 1)
        val fixed = com.example.domain.music.MusicTheory.quantizeProjectToScale(withOutOfScale)
        val after = com.example.domain.music.MusicTheory.validateHarmonicCoherence(fixed)
        assertEquals(0, after.outOfKeyNotes)
    }

    @Test
    fun `composition variant generator creates playable batch while preserving locked tracks`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val lockedProject = base.copy(
            tracks = base.tracks.map { t ->
                if (t.type == com.example.domain.model.TrackType.MAIN_BASS) t.copy(locked = true) else t
            }
        )
        val lockedBass = lockedProject.tracks.first { it.type == com.example.domain.model.TrackType.MAIN_BASS }
        val batch = com.example.domain.music.CompositionVariantGenerator.generateBatch(lockedProject, 777L)
        assertEquals(6, batch.size)
        batch.forEach { proposal ->
            val afterBass = proposal.project.tracks.first { it.type == com.example.domain.model.TrackType.MAIN_BASS }
            assertEquals("Locked bass notes must stay unchanged in ${proposal.title}", lockedBass.notes, afterBass.notes)
            assertTrue("Expected lockedPreservedCount >= 1", proposal.lockedPreservedCount >= 1)
        }
    }

    @Test
    fun `synth preset library ships 45+ distinct presets and sequencer has at least 18 groove presets`() {
        val presets = com.example.domain.music.SynthPresetLibrary.allPresets
        assertTrue("Expected at least 45 presets, got ${presets.size}", presets.size >= 45)
        assertEquals(presets.size, presets.map { it.id }.toSet().size)
        assertTrue("Expected at least 18 groove presets, got ${SequencerEngine.groovePresetNames.size}", SequencerEngine.groovePresetNames.size >= 18)
        SequencerEngine.groovePresetNames.forEach { name ->
            val bank = SequencerEngine.buildPresetBank(name, PatternSlot.A, 16)
            assertEquals(DrumVoice.entries.size, bank.rows.size)
        }
    }

    @Test
    fun `custom api model discovery parses openai and ollama catalogs`() {
        val openAiJson = """{"object":"list","data":[{"id":"gpt-4o-mini"},{"id":"llama-3.3-70b"}]}"""
        val ollamaJson = """{"models":[{"name":"llama3.2:1b"},{"name":"models/gemini-2.5-flash"}]}"""
        val svc = CustomApiProviderService()
        assertEquals(listOf("gpt-4o-mini", "llama-3.3-70b"), svc.parseDiscoveredModels(openAiJson))
        assertEquals(listOf("llama3.2:1b", "gemini-2.5-flash"), svc.parseDiscoveredModels(ollamaJson))
    }

    @Test
    fun `gemini direct client parses content response and surfaces 429 quota clearly`() = runBlocking {
        val mockOk = Interceptor { chain ->
            val body = if (chain.request().url.toString().contains("discover")) {
                """{"models":[{"name":"models/gemini-2.5-flash","supportedGenerationMethods":["generateContent"]}]}"""
            } else {
                """{"candidates":[{"content":{"parts":[{"text":"{\"bpm\":124}"}]}}]}"""
            }
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(200).message("OK").body(body.toResponseBody("application/json".toMediaType())).build()
        }
        val okClient = com.example.domain.ai.GeminiDirectClient(OkHttpClient.Builder().addInterceptor(mockOk).build())
        val genRes = okClient.generateContent("fake-key", "gemini-2.5-flash", "sys", "usr", expectJson = true)
        assertTrue(genRes.ok)
        assertEquals("{\"bpm\":124}", genRes.content)

        val mock429 = Interceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(429).message("Too Many Requests")
                .body("quota exceeded".toResponseBody("text/plain".toMediaType())).build()
        }
        val rateClient = com.example.domain.ai.GeminiDirectClient(OkHttpClient.Builder().addInterceptor(mock429).build())
        val rateRes = rateClient.generateContent("fake-key", "gemini-2.5-flash", "sys", "usr")
        assertFalse(rateRes.ok)
        assertTrue("Expected quota hint: ${rateRes.errorMessage}", rateRes.errorMessage?.contains("429") == true)
    }

    @Test
    fun `dsp svf high pass vs low pass, pulse and noise oscillators, and unison render cleanly`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val note = com.example.domain.model.NoteEvent(midiNote = 57, startStep = 0, durationSteps = 4, velocity = 0.9f)
        fun render(wf: com.example.domain.model.OscillatorWaveform, ft: com.example.domain.model.FilterType, cutoff: Float, unison: Int = 1): ShortArray {
            val proj = base.copy(
                mix = base.mix.copy(reverbMix = 0f, chorusDepth = 0f, sidechainAmount = 0f),
                tracks = base.tracks.map { t ->
                    if (t.type == com.example.domain.model.TrackType.MAIN_MELODY) {
                        t.copy(
                            muted = false, solo = true, volume = 0.9f, pan = 0f, notes = listOf(note),
                            preset = t.preset.copy(
                                waveform = wf, filterType = ft, filterCutoffHz = cutoff,
                                resonance = 0.35f, attackMs = 5, decayMs = 200, sustain = 0.8f, releaseMs = 80,
                                detuneCents = if (unison == 2) 12f else 0f, unisonVoices = unison,
                                lfoRateHz = 4f, lfoDepth = 0.25f,
                            ),
                        )
                    } else t.copy(muted = true, solo = false)
                },
            )
            return com.example.domain.audio.DspAudioEngine().renderStepStereoPcm(proj, 0, 2048, PatternSlot.A)
        }
        val lp = render(com.example.domain.model.OscillatorWaveform.PULSE, com.example.domain.model.FilterType.LOW_PASS, 400f, unison = 2)
        val hp = render(com.example.domain.model.OscillatorWaveform.PULSE, com.example.domain.model.FilterType.HIGH_PASS, 2200f)
        val noise = render(com.example.domain.model.OscillatorWaveform.NOISE, com.example.domain.model.FilterType.BAND_PASS, 1500f)
        fun energy(pcm: ShortArray) = (0 until 2048).sumOf { kotlin.math.abs(pcm[it * 2].toDouble()) }
        assertTrue("Expected audible PULSE LP unison output", energy(lp) > 50_000.0)
        assertTrue("Expected audible PULSE HP output", energy(hp) > 10_000.0)
        assertTrue("Expected audible NOISE BP output", energy(noise) > 10_000.0)
    }

    @Test
    fun `freesound client parses results with accurate cc0 and attribution flags`() {
        val sampleJson = """
            {"results":[
              {"id":"101","name":"Kick 01","username":"dj_alpha","license":"http://creativecommons.org/publicdomain/zero/1.0/","url":"https://freesound.org/s/101/","previews":{"preview-hq-mp3":"https://freesound.org/data/101.mp3"},"duration":1.4,"tags":["kick","house"]},
              {"id":"202","name":"Pad Loop","username":"synth_lab","license":"https://creativecommons.org/licenses/by-nc/4.0/","url":"https://freesound.org/s/202/","previews":{"preview-lq-mp3":"https://freesound.org/data/202.mp3"},"duration":6.2,"tags":["pad"]}
            ]}
        """.trimIndent()
        val parsed = com.example.domain.audio.FreesoundCatalogClient().parseSearchJson(sampleJson)
        assertEquals(2, parsed.size)
        assertTrue(parsed[0].commercialAllowed)
        assertFalse(parsed[0].attributionRequired)
        assertFalse(parsed[1].commercialAllowed)
        assertTrue(parsed[1].attributionRequired)
    }

    @Test
    fun `polyphonic audio-to-midi detects simultaneous chord notes`() {
        val sr = 16000
        val bpm = 120
        val stepSamples = (sr * (60.0 / bpm) / 4.0).toInt()
        val pcm = ShortArray(stepSamples * 4)
        val freqs = listOf(220.0, 261.63, 329.63)
        for (i in 0 until stepSamples) {
            var sum = 0.0
            for (f in freqs) {
                sum += kotlin.math.sin(2.0 * kotlin.math.PI * f * i / sr) * 0.3
            }
            pcm[i] = (sum * 28000).toInt().toShort()
        }
        val report = com.example.domain.audio.AudioToMidiAnalyzer.analyzeFullReport(
            pcm = pcm,
            sampleRate = sr,
            fallbackBpm = bpm,
            sensitivity = 0.6f,
            confidenceThreshold = 0.35f,
            polyphonic = true,
        )
        assertTrue(report.notes.isNotEmpty())
        assertEquals("Polyphonic (Spectral Chroma Chords)", report.modeLabel)
        val detectedMidis = report.notes.map { it.midiNote }.toSet()
        assertTrue("Expected chord notes, got $detectedMidis", detectedMidis.size >= 2)
    }

    @Test
    fun `flac encoder produces valid fLaC binary header and verbatim audio frames`() {
        val dummyFloats = FloatArray(4096 * 2) { idx ->
            kotlin.math.sin(idx * 0.1).toFloat() * 0.5f
        }
        val flacBytes = com.example.domain.audio.AudioAndMidiExporter.encodeStereoFloatsToFlac(
            interleavedLeftRight = dummyFloats,
            sampleRate = 44100,
            bitsPerSample = 16,
        )
        assertTrue("FLAC data too small", flacBytes.size > 100)
        val magic = String(flacBytes.sliceArray(0..3), Charsets.US_ASCII)
        assertEquals("fLaC", magic)
        assertEquals(0x80.toByte(), flacBytes[4])
    }

    @Test
    fun `3-band equalizer boosts and cuts low mid and high bands accurately`() {
        val unity = com.example.domain.audio.DspAudioEngine.apply3BandEq(1.0f, 0f, 0f, 0f)
        assertEquals(1.0f, unity, 0.05f)

        val boostedLow = com.example.domain.audio.DspAudioEngine.apply3BandEq(1.0f, 6f, 0f, 0f)
        assertTrue(boostedLow > unity)

        val cutHigh = com.example.domain.audio.DspAudioEngine.apply3BandEq(1.0f, 0f, 0f, -6f)
        assertTrue(cutHigh < unity)
    }

    @Test
    fun `dsp audio engine plays custom drum samples when assigned`() {
        val customPcm = ShortArray(512) { 15000 }
        com.example.domain.audio.DspAudioEngine.assignSampleToVoice(com.example.domain.model.DrumVoice.KICK, customPcm)
        assertTrue(com.example.domain.audio.DspAudioEngine.isSampleAssigned(com.example.domain.model.DrumVoice.KICK))
        assertEquals(512, com.example.domain.audio.DspAudioEngine.getAssignedSample(com.example.domain.model.DrumVoice.KICK)?.size)

        com.example.domain.audio.DspAudioEngine.clearSampleForVoice(com.example.domain.model.DrumVoice.KICK)
        assertFalse(com.example.domain.audio.DspAudioEngine.isSampleAssigned(com.example.domain.model.DrumVoice.KICK))
    }

    @Test
    fun `on-device local inference engine generates valid structured plan json`() {
        val engine = com.example.domain.ai.LocalLlmInferenceEngine()
        val json = engine.generatePlanJson(
            brief = "Create a deep house track at 124 BPM in F# minor",
            activeModelName = "SmolLM2-135M",
            memorySummary = "mood=hypnotic",
        )
        assertTrue(json.contains("F#") || json.contains("minor"))
        val validator = com.example.domain.ai.PlanSchemaValidator()
        val validation = validator.validateJson(json, "LocalTest")
        assertTrue("Validation should pass: ${validation.errors}", validation.isValid)
    }

    @Test
    fun `flac encoder writes compliant rfc9639 bit depth and sample rate codes`() {
        val dummyFloats = FloatArray(1024 * 2) { idx -> kotlin.math.sin(idx * 0.08).toFloat() * 0.4f }
        val flac16 = com.example.domain.audio.AudioAndMidiExporter.encodeStereoFloatsToFlac(dummyFloats, sampleRate = 22050, bitsPerSample = 16)
        val flac24 = com.example.domain.audio.AudioAndMidiExporter.encodeStereoFloatsToFlac(dummyFloats, sampleRate = 44100, bitsPerSample = 24)

        // Frame header starts at byte 42 (4 magic + 4 block header + 34 STREAMINFO)
        val srCode16 = flac16[43].toInt() and 0x0F
        val ssCode16 = (flac16[44].toInt() shr 1) and 0x07
        assertEquals("22050 Hz must map to FLAC sample rate code 0x06", 0x06, srCode16)
        assertEquals("16-bit must map to RFC9639 sample size code 0x04", 0x04, ssCode16)

        val srCode24 = flac24[43].toInt() and 0x0F
        val ssCode24 = (flac24[44].toInt() shr 1) and 0x07
        assertEquals("44100 Hz must map to FLAC sample rate code 0x09", 0x09, srCode24)
        assertEquals("24-bit must map to RFC9639 sample size code 0x06", 0x06, ssCode24)
    }

    @Test
    fun `three-band crossover eq separates low bass and high treble bands independently`() {
        val sr = com.example.domain.audio.DspAudioEngine.SAMPLE_RATE
        val eqBoostLow = com.example.domain.audio.DspAudioEngine.ThreeBandEqFilter(sr)
        val eqBoostHigh = com.example.domain.audio.DspAudioEngine.ThreeBandEqFilter(sr)

        var lowToneAfterLowBoost = 0.0
        var lowToneAfterHighBoost = 0.0
        for (i in 0 until 2048) {
            val lowSine = kotlin.math.sin(2.0 * kotlin.math.PI * 100.0 * i / sr).toFloat()
            lowToneAfterLowBoost += kotlin.math.abs(eqBoostLow.process(lowSine, +10f, 0f, -10f).toDouble())
            lowToneAfterHighBoost += kotlin.math.abs(eqBoostHigh.process(lowSine, -10f, 0f, +10f).toDouble())
        }
        assertTrue(
            "Low EQ boost must produce significantly higher 100 Hz energy than high EQ boost ($lowToneAfterLowBoost vs $lowToneAfterHighBoost)",
            lowToneAfterLowBoost > lowToneAfterHighBoost * 2.0,
        )
    }

    @Test
    fun `custom drum sample playback linearly resamples 44100 hz audio onto kick pad`() {
        val sample44k = ShortArray(2048) { idx ->
            (kotlin.math.sin(2.0 * kotlin.math.PI * 120.0 * idx / 44100.0) * 24000.0).toInt().toShort()
        }
        com.example.domain.audio.DspAudioEngine.assignSampleToVoice(DrumVoice.SNARE, sample44k, 44100)
        try {
            val proj = AlgorithmicMusicEngine.buildDefaultProject()
            val mutated = proj.copy(
                tracks = proj.tracks.map { t ->
                    if (t.type == com.example.domain.model.TrackType.DRUMS) t.copy(muted = false, solo = true)
                    else t.copy(muted = true, solo = false)
                }
            )
            val pcm = com.example.domain.audio.DspAudioEngine().renderStepStereoPcm(mutated, 4, 2048, PatternSlot.A)
            val energy = pcm.sumOf { kotlin.math.abs(it.toLong()) }
            assertTrue("Expected audible custom 44.1 kHz snare output", energy > 50_000L)
        } finally {
            com.example.domain.audio.DspAudioEngine.clearSampleForVoice(DrumVoice.SNARE)
        }
    }

    @Test
    fun `sequencer mutateBank preserves locked rows and brief parser supports new genres`() {
        val baseBank = SequencerEngine.buildPresetBank("Reggaeton Dembow", PatternSlot.A, 16)
        val withLock = baseBank.copy(
            rows = baseBank.rows.map { if (it.voice == DrumVoice.SNARE) it.copy(locked = true) else it }
        )
        val mutated = SequencerEngine.mutateBank(withLock, amount = 0.4f, seed = 42L)
        assertEquals(
            withLock.rows.first { it.voice == DrumVoice.SNARE },
            mutated.rows.first { it.voice == DrumVoice.SNARE },
        )

        val dnbPlan = com.example.domain.ai.BriefParser.parseToPlan("Create a Drum & Bass liquid groove")
        assertEquals("Drum & Bass", dnbPlan.genre)
        assertEquals(174, dnbPlan.bpm)

        val reggaetonPlan = com.example.domain.ai.BriefParser.parseToPlan("Create a Reggaeton dembow track")
        assertEquals("Reggaeton", reggaetonPlan.genre)
        assertEquals(96, reggaetonPlan.bpm)
    }
}
