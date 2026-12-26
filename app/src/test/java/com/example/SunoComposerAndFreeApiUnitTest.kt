package com.example

import com.example.domain.ai.AiCriteriaSpec
import com.example.domain.ai.AiMusicDirector
import com.example.domain.ai.BriefParser
import com.example.domain.ai.CustomApiProviderService
import com.example.domain.ai.PlanSchemaValidator
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.MusicProjectPlan
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetSocketAddress
import kotlin.math.abs

class SunoComposerAndFreeApiUnitTest {

    private val apiService = CustomApiProviderService()
    private val validator = PlanSchemaValidator()
    private val director = AiMusicDirector()

    @Test
    fun `model discovery detects free OpenRouter and paid models and sorts free first`() {
        val openRouterJson = """
            {
              "data": [
                {
                  "id": "openai/gpt-4o",
                  "name": "GPT-4o",
                  "pricing": {"prompt": "0.000005", "completion": "0.000015"}
                },
                {
                  "id": "meta-llama/llama-3.3-70b-instruct:free",
                  "name": "Llama 3.3 70B Free",
                  "pricing": {"prompt": "0", "completion": "0"}
                },
                {
                  "id": "google/gemma-3-27b-it:free",
                  "name": "Gemma 3 Free",
                  "pricing": {"prompt": "0.0", "completion": "0.0"}
                }
              ]
            }
        """.trimIndent()

        val parsed = apiService.parseDiscoveredModelsDetailed(openRouterJson, "https://openrouter.ai/api/v1")
        assertEquals(3, parsed.size)
        assertTrue(parsed[0].isFree)
        assertTrue(parsed[1].isFree)
        assertFalse(parsed[2].isFree)
        assertEquals("openai/gpt-4o", parsed.last().id)
    }

    @Test
    fun `ollama lan tags discovery flags all local models as free`() {
        val ollamaJson = """
            {
              "models": [
                {"name": "qwen2.5:7b", "model": "qwen2.5:7b"},
                {"name": "llama3.2:3b", "model": "llama3.2:3b"}
              ]
            }
        """.trimIndent()

        val parsed = apiService.parseDiscoveredModelsDetailed(ollamaJson, "http://192.168.1.50:11434")
        assertEquals(2, parsed.size)
        assertTrue(parsed.all { it.isFree })
        assertTrue(parsed.any { it.id == "qwen2.5:7b" })
    }

    @Test
    fun `http discovery populates freeModels and failover falls back from failing primary to healthy fallback`() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        val port = server.address.port
        try {
            server.createContext("/v1/models") { exchange ->
                val payload = """
                    {
                      "data": [
                        {"id": "paid/pro-model", "pricing": {"prompt": "0.01", "completion": "0.02"}},
                        {"id": "deepseek/deepseek-chat:free", "pricing": {"prompt": "0", "completion": "0"}}
                      ]
                    }
                """.trimIndent().toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, payload.size.toLong())
                exchange.responseBody.use { it.write(payload) }
            }
            server.createContext("/fail/chat/completions") { exchange ->
                val err = """{"error":"rate limit"}""".toByteArray()
                exchange.sendResponseHeaders(429, err.size.toLong())
                exchange.responseBody.use { it.write(err) }
            }
            server.createContext("/ok/chat/completions") { exchange ->
                val ok = """{"choices":[{"message":{"role":"assistant","content":"OK_FROM_FALLBACK"}}]}""".toByteArray()
                exchange.responseHeaders.add("Content-Type", "application/json")
                exchange.sendResponseHeaders(200, ok.size.toLong())
                exchange.responseBody.use { it.write(ok) }
            }
            server.start()

            val base = "http://127.0.0.1:$port"
            val primary = CustomAiProvider(
                id = "p1",
                name = "Primary Failing",
                baseUrl = "$base/fail",
                endpoint = "/chat/completions",
                modelId = "paid/pro-model",
                priority = 1,
                isFallback = false,
                enabled = true,
            )
            val fallback = CustomAiProvider(
                id = "p2",
                name = "Free Fallback",
                baseUrl = "$base/ok",
                endpoint = "/chat/completions",
                modelId = "deepseek/deepseek-chat:free",
                priority = 2,
                isFallback = true,
                enabled = true,
            )

            val discovery = apiService.discoverModels(
                provider = primary.copy(baseUrl = base),
                apiKey = null,
            )
            assertTrue(discovery.ok)
            assertEquals(listOf("deepseek/deepseek-chat:free"), discovery.freeModels)
            assertEquals("deepseek/deepseek-chat:free", discovery.models.first())

            val failoverRes = apiService.sendWithFailover(
                providers = listOf(fallback, primary), // out of order on purpose
                keyLookup = { null },
                systemPrompt = "test",
                userPrompt = "ping",
            )
            assertTrue(failoverRes.ok)
            assertEquals("Free Fallback", failoverRes.providerName)
            assertEquals("OK_FROM_FALLBACK", failoverRes.content)
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `brief parser extracts duration mastering presets and quick ideas`() {
        val brief = "Deep House 124 BPM F#m 2 min mastering warm tape avec 303 bass et rhodes"
        val plan = BriefParser.parseToPlan(brief)
        assertEquals(120, plan.targetDurationSec)
        assertEquals("Warm Tape", plan.masteringPreset)
        assertEquals("inst_303", plan.presetAssignments["MAIN_BASS"])
        assertEquals("inst_vinyl_rhodes", plan.presetAssignments["CHORDS"])
        assertTrue(plan.suggestedQuickActions.isNotEmpty())
        assertTrue(plan.creativeIdeas.isNotEmpty())
    }

    @Test
    fun `schema validator filters invalid preset ids while keeping valid presets and clamping duration`() {
        val raw = MusicProjectPlan(
            title = "Preset Filter Test",
            genre = "Techno",
            bpm = 130,
            key = "A",
            scale = "MINOR",
            targetDurationSec = 9999,
            chordProgression = listOf("Am7", "Fmaj7"),
            activeTracks = listOf("DRUMS", "MAIN_BASS", "MAIN_MELODY"),
            drumPatternKick = listOf(0, 4, 8, 12),
            drumPatternSnare = listOf(4, 12),
            drumPatternHiHat = listOf(2, 6, 10, 14),
            arrangementOrder = listOf("INTRO", "MAIN", "DROP", "OUTRO"),
            presetAssignments = mapOf(
                "MAIN_BASS" to "inst_303",
                "MAIN_MELODY" to "nonexistent_preset_hack",
                "INVALID_TRACK" to "inst_piano",
            ),
            stereoWidth = 2.5f,
        )
        val report = validator.validatePlanObject(raw, "Test")
        assertTrue(report.isValid)
        val safe = report.sanitizedPlan!!
        assertEquals(480, safe.targetDurationSec)
        assertEquals(mapOf("MAIN_BASS" to "inst_303"), safe.presetAssignments)
        assertEquals(0.98f, safe.stereoWidth, 0.001f)
        assertTrue(report.warnings.isNotEmpty())
    }

    @Test
    fun `engine scales arrangement to target duration and applies synth presets and directives`() {
        val plan = MusicProjectPlan(
            title = "Duration & Preset Test",
            genre = "Melodic Techno",
            bpm = 120,
            key = "C",
            scale = "MINOR",
            targetDurationSec = 120,
            chordProgression = listOf("Cm7", "Abmaj7", "Fm7", "G7"),
            activeTracks = TrackType.entries.map { it.name },
            drumPatternKick = listOf(0, 4, 8, 12),
            drumPatternSnare = listOf(4, 12),
            drumPatternHiHat = listOf(2, 6, 10, 14),
            arrangementOrder = listOf("INTRO", "GROOVE_INTRO", "MAIN", "BUILD_UP", "DROP", "BREAKDOWN", "SECOND_DROP", "OUTRO"),
            presetAssignments = mapOf(
                "MAIN_BASS" to "inst_303",
                "MAIN_MELODY" to "inst_supersaw",
            ),
            masteringPreset = "Peak Punch",
            masteringTargetLufs = -9.5f,
        )
        val project = AlgorithmicMusicEngine.materializeFromPlan(plan, "test", seed = 42L)
        assertEquals("inst_303", project.tracks.first { it.type == TrackType.MAIN_BASS }.preset.id)
        assertEquals("inst_supersaw", project.tracks.first { it.type == TrackType.MAIN_MELODY }.preset.id)
        assertEquals("Peak Punch", project.mastering.presetName)
        // At 120 BPM (2 beats/sec, 4 beats/bar => 2s per bar), 120s == 60 bars
        assertTrue("Expected ~60 bars, got ${project.totalBars}", abs(project.totalBars - 60) <= 2)

        val adapted60 = AlgorithmicMusicEngine.applyDirective(project, "ADAPT_DURATION_60", seed = 42L)
        assertTrue("Expected ~30 bars for 60s @ 120BPM, got ${adapted60.totalBars}", abs(adapted60.totalBars - 30) <= 2)

        val clubMaster = AlgorithmicMusicEngine.applyDirective(project, "MASTER_CLUB", seed = 42L)
        assertEquals(-9.5f, clubMaster.mastering.targetLufs, 0.01f)
        assertTrue(clubMaster.script.contains("DURATION ~"))
    }

    @Test
    fun `criteria spec includes user sample library and studio modes include manual`() {
        assertTrue(IntelligenceMode.entries.contains(IntelligenceMode.MANUAL))
        val sample = AudioSampleItem(
            id = "s1",
            name = "Analog Kick 909",
            uriString = "content://test/kick.wav",
            mimeType = "audio/wav",
            bpm = 124,
            tags = listOf("kick", "analog"),
        )
        val criteria = AiCriteriaSpec(
            genre = "Tech House",
            mood = "Dark",
            bpm = 126,
            targetDurationSec = 90,
            masteringProfile = "Peak Punch",
            preferredPresets = mapOf("MAIN_BASS" to "inst_303"),
            useUserSamples = true,
        )
        val augmented = criteria.buildAugmentedBrief("Groove lourd", listOf(sample))
        assertTrue(augmented.contains("Analog Kick 909"))
        assertTrue(augmented.contains("Target Duration: 90s"))
        assertTrue(augmented.contains("MAIN_BASS=inst_303"))

        val catalog = director.buildStudioCatalogContext(listOf(sample))
        assertTrue(catalog.contains("inst_vinyl_rhodes"))
        assertTrue(catalog.contains("Analog Kick 909"))
    }

    @Test
    fun `studio themes include 10 accent palettes and AMOLED mode and compact mode labels`() {
        assertEquals(10, com.example.ui.theme.AccentPalette.entries.size)
        assertTrue(com.example.ui.theme.ThemeMode.entries.contains(com.example.ui.theme.ThemeMode.AMOLED))
        assertEquals(4, com.example.ui.theme.ThemeMode.entries.size)
        IntelligenceMode.entries.forEach { mode ->
            assertTrue("Expected shortLabel for $mode", mode.shortLabel.isNotBlank())
            assertTrue("shortLabel too long for compact phone: ${mode.shortLabel}", mode.shortLabel.length <= 8)
        }
    }

    @Test
    fun `smart context advisor flags clipping and out-of-key alerts and adapts to active screen`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject(seed = 77L)
        val outOfKeyReport = com.example.domain.music.MusicTheory.HarmonicCoherenceReport(
            scorePercent = 72,
            totalNotes = 25,
            outOfKeyNotes = 4,
            summary = "4 out-of-key notes",
        )
        val alertSnap = com.example.domain.ai.SmartContextAdvisor.analyze(
            currentRoute = "workspace",
            project = project,
            harmonicReport = outOfKeyReport,
            isClipping = true,
            hasSnapshots = false,
            hasConfiguredApi = false,
            hasActiveLocalModel = false,
            promptBriefBlank = false,
            variantsCount = 0,
        )
        assertEquals(2, alertSnap.alertCount)
        assertTrue(alertSnap.healthScore < 65)
        assertTrue(alertSnap.recommendations.any { it.id == "fix_clipping" })
        assertTrue(alertSnap.recommendations.any { it.id == "fix_key" })

        val homeSnap = com.example.domain.ai.SmartContextAdvisor.analyze(
            currentRoute = "home",
            project = project,
            harmonicReport = com.example.domain.music.MusicTheory.HarmonicCoherenceReport(100, 20, 0, "ok"),
            isClipping = false,
            hasSnapshots = true,
            hasConfiguredApi = false,
            hasActiveLocalModel = false,
            promptBriefBlank = false,
            variantsCount = 0,
        )
        assertEquals(0, homeSnap.alertCount)
        assertTrue(homeSnap.recommendations.any { it.id == "setup_free_api" })
    }

    @Test
    fun `new directives balance mix, apply wide cinema master, and decrease energy respecting locked tracks`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject(seed = 99L)
        val lockedBase = base.copy(
            tracks = base.tracks.map { t ->
                if (t.type == TrackType.DRUMS) t.copy(locked = true, volume = 0.91f) else t
            }
        )
        val balanced = AlgorithmicMusicEngine.applyDirective(lockedBase, "BALANCE_MIX", seed = 100L)
        assertEquals("Balanced Studio", balanced.mastering.presetName)
        assertEquals(0.91f, balanced.tracks.first { it.type == TrackType.DRUMS }.volume, 0.001f)

        val cinema = AlgorithmicMusicEngine.applyDirective(balanced, "MASTER_CINEMA", seed = 101L)
        assertEquals("Wide Cinema", cinema.mastering.presetName)
        assertEquals(-14.0f, cinema.mastering.targetLufs, 0.01f)
        assertEquals(0.88f, cinema.mix.stereoWidth, 0.001f)

        val calm = AlgorithmicMusicEngine.applyDirective(lockedBase, "DECREASE_ENERGY", seed = 102L)
        assertEquals("Warm Tape", calm.mastering.presetName)
        assertEquals(0.91f, calm.tracks.first { it.type == TrackType.DRUMS }.volume, 0.001f)
    }

    @Test
    fun `all curated genre brief templates validate cleanly through zero-trust schema validator`() {
        val templates = com.example.ui.components.curatedGenreBriefs
        assertTrue(templates.size >= 8)
        templates.forEach { tpl ->
            val plan = BriefParser.parseToPlan(tpl.brief)
            val json = validator.serializePlan(plan)
            val report = validator.validateJson(json, "Template:${tpl.label}")
            assertTrue("Template ${tpl.label} failed validation: ${report.errors}", report.isValid)
        }
    }

    @Test
    fun `orchestrateFromBrief returns revalidated report matching criteriaSpec overrides`() = runBlocking {
        val criteria = AiCriteriaSpec(
            genre = "Melodic Techno",
            mood = "Dark",
            bpm = 132,
            rootKey = "A",
            scale = "MINOR",
            targetDurationSec = 120,
            masteringProfile = "Peak Punch",
            preferredPresets = mapOf("MAIN_BASS" to "inst_303"),
        )
        val outcome = director.orchestrateFromBrief(
            brief = "Track sombre hypnotique",
            preferredProvider = com.example.data.preferences.PreferredAiProvider.ALGORITHMIC_ONLY,
            activeLocalModelName = null,
            memories = emptyList(),
            criteriaSpec = criteria,
            seed = 12345L,
            randomnessPercent = 50,
            existingProject = null,
            lockedElements = emptySet(),
            onActivity = {},
        )
        assertTrue(outcome.validationReport.isValid)
        assertEquals(132, outcome.validationReport.sanitizedPlan?.bpm)
        assertEquals(120, outcome.validationReport.sanitizedPlan?.targetDurationSec)
        assertEquals("inst_303", outcome.project.tracks.first { it.type == TrackType.MAIN_BASS }.preset.id)
        assertEquals("Peak Punch", outcome.project.mastering.presetName)
    }
}
