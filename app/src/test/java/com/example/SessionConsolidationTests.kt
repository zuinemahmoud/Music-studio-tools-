package com.example

import com.example.data.preferences.PreferredAiProvider
import com.example.data.preferences.StudioPrefsState
import com.example.domain.ai.AiSystemPromptTemplate
import com.example.domain.ai.ChatMessageDto
import com.example.domain.ai.CustomApiProviderService
import com.example.domain.ai.LocalServerScanner
import com.example.domain.ai.UnifiedAiService
import com.example.domain.audio.DspAudioEngine
import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.OscillatorWaveform
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.SynthPresetLibrary
import com.example.domain.music.UserPresetStore
import com.example.domain.profile.PortableProfileManager
import com.example.domain.wiki.StudioWikiRepository
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

class SessionConsolidationTests {

    @Test
    fun `custom api service retries transient 429 and succeeds then delivers sse stream deltas`() = runBlocking {
        val attempts = AtomicInteger(0)
        val retryClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val n = attempts.incrementAndGet()
                if (n == 1) {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Too Many Requests")
                        .body("rate limit".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    Response.Builder()
                        .request(chain.request())
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"choices":[{"message":{"content":"Mix balanced OK"}}]}""".toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val svc = CustomApiProviderService(baseClient = retryClient, retryBackoffMs = 5L)
        val prov = CustomAiProvider(
            id = "prov_retry",
            name = "RetryAPI",
            baseUrl = "https://openrouter.ai/api",
            endpoint = "/v1/chat/completions",
            modelId = "meta-llama/llama-3.2-3b-instruct:free",
            enabled = true,
            maxTokens = 256,
        )
        val res = svc.sendChatCompletionMessages(
            provider = prov,
            apiKey = "sk-test-token",
            messages = listOf(ChatMessageDto("user", "Bonjour")),
            maxRetries = 2,
        )
        assertTrue("Expected retry recovery on 429", res.ok)
        assertEquals(2, attempts.get())
        assertEquals("Mix balanced OK", res.content)

        // Now test SSE streaming response
        val ssePayload = """
            data: {"choices":[{"delta":{"content":"Bonjour "}}]}

            data: {"choices":[{"delta":{"content":"studio!"}}]}

            data: [DONE]
        """.trimIndent()
        val sseClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(ssePayload.toResponseBody("text/event-stream".toMediaType()))
                    .build()
            })
            .build()
        val sseSvc = CustomApiProviderService(baseClient = sseClient, retryBackoffMs = 5L)
        val chunks = mutableListOf<String>()
        val sseRes = sseSvc.streamChatCompletionMessages(
            provider = prov,
            apiKey = "sk-test",
            messages = listOf(ChatMessageDto("user", "Test stream")),
            onDelta = { chunks.add(it) },
        )
        assertTrue(sseRes.ok)
        assertEquals("Bonjour studio!", sseRes.content)
        assertEquals(listOf("Bonjour ", "studio!"), chunks)
    }

    @Test
    fun `unified ai service switches from failing Mode A to Mode B fallback and caps history`() = runBlocking {
        val failClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(401)
                    .message("Unauthorized")
                    .body("invalid key".toResponseBody("text/plain".toMediaType()))
                    .build()
            })
            .build()
        val ai = UnifiedAiService(customApiService = CustomApiProviderService(failClient, retryBackoffMs = 5L))
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val badProv = CustomAiProvider(
            id = "prov_bad",
            name = "BrokenCloud",
            baseUrl = "https://api.groq.com/openai",
            endpoint = "/v1/chat/completions",
            modelId = "llama-3.1-8b-instant",
            enabled = true,
        )

        val fallbackRes = ai.askAssistant(
            userMessage = "Mon mix sature avec du clip, aide-moi",
            project = project,
            customSystemPrompt = AiSystemPromptTemplate.MIX_ENGINEER.prompt,
            routingMode = AiRoutingMode.HYBRID,
            preferredProvider = PreferredAiProvider.AUTO,
            autoFallbackBidirectional = true,
            customProviders = listOf(badProv),
            keyLookup = { "bad-key" },
            geminiApiKey = null,
            geminiModelId = "gemini-2.5-flash",
            activeLocalModelName = null,
            nativeLocalRuntimeActive = false,
            historyLimit = 4,
        )
        assertTrue("Expected Mode B offline fallback to succeed", fallbackRes.ok)
        assertTrue(fallbackRes.usedFallback)
        assertTrue(fallbackRes.sourceLabel.contains("Mode B"))

        // Repeat questions to verify history limit enforcement
        repeat(4) { i ->
            ai.askAssistant(
                userMessage = "Question $i sur la gamme",
                project = project,
                customSystemPrompt = "",
                routingMode = AiRoutingMode.OFFLINE,
                preferredProvider = PreferredAiProvider.ALGORITHMIC_ONLY,
                autoFallbackBidirectional = true,
                customProviders = emptyList(),
                keyLookup = { null },
                geminiApiKey = null,
                geminiModelId = "gemini-2.5-flash",
                activeLocalModelName = null,
                nativeLocalRuntimeActive = false,
                historyLimit = 4,
            )
        }
        assertEquals(4, ai.history.value.size)

        // When Mode A fails and fallback disabled under ONLINE mode, clear error returned
        val strictFail = ai.askAssistant(
            userMessage = "Test strict cloud",
            project = project,
            customSystemPrompt = "",
            routingMode = AiRoutingMode.ONLINE,
            preferredProvider = PreferredAiProvider.CLOUD_GEMINI,
            autoFallbackBidirectional = false,
            customProviders = listOf(badProv),
            keyLookup = { "bad-key" },
            geminiApiKey = null,
            geminiModelId = "gemini-2.5-flash",
            activeLocalModelName = null,
            nativeLocalRuntimeActive = false,
            historyLimit = 4,
        )
        assertFalse(strictFail.ok)
        assertTrue(!strictFail.errorMessage.isNullOrBlank())

        ai.clearHistory()
        assertTrue(ai.history.value.isEmpty())
    }

    @Test
    fun `local server scanner generates valid targets and rejects external spoofed hosts`() {
        val scanner = LocalServerScanner()
        val withValidLan = scanner.defaultTargets("http://192.168.1.42:11434")
        assertTrue(withValidLan.any { it.baseUrl == "http://127.0.0.1:11434" })
        assertTrue(withValidLan.any { it.baseUrl == "http://10.0.2.2:1234" })
        assertTrue(withValidLan.any { it.baseUrl == "http://192.168.1.42:8080" })

        val withExternalHost = scanner.defaultTargets("https://evil.example.com")
        assertFalse(withExternalHost.any { it.baseUrl.contains("evil.example.com") })
    }

    @Test
    fun `user preset store saves duplicates favorites deletes and imports cleanly`() {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "mlab_presets_${System.nanoTime()}").apply { mkdirs() }
        try {
            val file = File(tempDir, "user_synth_presets.json")
            val store = UserPresetStore(file)
            val base = SynthPresetLibrary.allPresets.first()

            val custom = store.saveOrDuplicatePreset(base, "Mon Super Pad", null)
            assertTrue(custom.id.startsWith("user_"))
            assertEquals("Mon Super Pad", custom.name)
            assertEquals(1, store.userPresets.value.size)

            val updated = store.saveOrDuplicatePreset(custom.copy(filterCutoffHz = 990f), "Mon Super Pad v2", overwriteId = custom.id)
            assertEquals(custom.id, updated.id)
            assertEquals(990f, updated.filterCutoffHz, 0.01f)

            assertTrue(store.toggleFavorite(custom.id))
            assertTrue(custom.id in store.favoriteIds.value)

            val exported = store.exportJson()
            val reloaded = UserPresetStore(file)
            assertEquals(1, reloaded.userPresets.value.size)
            assertTrue(custom.id in reloaded.favoriteIds.value)

            // Re-importing same presets does not create duplicates
            val dedupCount = reloaded.importJson(exported).getOrThrow()
            assertEquals(0, dedupCount)

            assertTrue(reloaded.deleteUserPreset(custom.id))
            assertTrue(reloaded.userPresets.value.isEmpty())
            assertTrue(SynthPresetLibrary.allCategories.size >= 4)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `portable profile exports without leaking keys and validates round-trip schema`() {
        val prefs = StudioPrefsState(
            themeMode = ThemeMode.AMOLED,
            accentPalette = AccentPalette.CRIMSON,
            textScale = 1.2f,
            economyMode = true,
            autoFallbackLocalToCloud = true,
            aiSystemPrompt = "Coach Test",
            aiHistoryLimit = 18,
            quickActionsOrder = listOf("MASTER_CLUB", "BALANCE_MIX"),
        )
        val prov = CustomAiProvider(
            id = "prov_1",
            name = "OpenRouter Free",
            baseUrl = "https://openrouter.ai/api",
            modelId = "meta-llama/llama-3.2-3b-instruct:free",
            hasApiKeyStored = true,
            lastError = "old error",
        )
        val json = PortableProfileManager.exportJson(
            prefs = prefs,
            customProviders = listOf(prov),
            userPresets = listOf(SynthPresetLibrary.allPresets.last().copy(id = "user_test1")),
            favoritePresetIds = setOf("user_test1"),
            memories = listOf(AiMemoryPreference("m1", "Mix", "LUFS", "-12")),
        )
        assertFalse("Export must never leak hasApiKeyStored=true", json.contains("\"hasApiKeyStored\": true"))

        val parsed = PortableProfileManager.validateAndParse(json).getOrThrow()
        assertEquals(ThemeMode.AMOLED, PortableProfileManager.parseThemeMode(parsed.preferences.themeMode))
        assertEquals(AccentPalette.CRIMSON, PortableProfileManager.parseAccentPalette(parsed.preferences.accentPalette))
        assertEquals(1.2f, parsed.preferences.textScale, 0.01f)
        assertTrue(parsed.preferences.economyMode)
        assertFalse(parsed.customProviders.first().hasApiKeyStored)

        val badResult = PortableProfileManager.validateAndParse("""{"schemaFormat":"other_app","schemaVersion":99}""")
        assertTrue(badResult.isFailure)
    }

    @Test
    fun `wiki repository finds relevant studio screens and error logger redacts secrets`() {
        val mixResults = StudioWikiRepository.searchArticles("sidechain clip")
        assertTrue(mixResults.isNotEmpty())
        assertEquals("workspace", mixResults.first().targetRoute)

        val aiResults = StudioWikiRepository.searchArticles("ollama mode b")
        assertTrue(aiResults.isNotEmpty())
        assertEquals("settings", aiResults.first().targetRoute)

        StudioErrorLogger.clear()
        StudioErrorLogger.error(
            "TestNet",
            "Auth failed with Bearer sk-secret1234567890abcdef and ?key=AIzaSyDummySecretValue1234567",
            IllegalStateException("Boom"),
        )
        val report = StudioErrorLogger.formatExportReport("2.3.0")
        assertFalse("Secret bearer must be redacted", report.contains("sk-secret1234567890abcdef"))
        assertFalse("Secret query key must be redacted", report.contains("AIzaSyDummySecretValue1234567"))
        assertTrue(report.contains("[REDACTED]"))
        assertNotEquals(0, StudioErrorLogger.entries.value.size)
        StudioErrorLogger.clear()
    }

    @Test
    fun `dsp audio engine economy mode toggles cleanly and rapid renders keep finite audio`() {
        val engine = DspAudioEngine()
        engine.economyMode = true
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val rendered = engine.renderStepStereoPcm(project, step = 0, sampleCount = 2048)
        assertEquals(2048 * 2, rendered.size)
        assertTrue(rendered.any { s -> s.toInt() != 0 })
        engine.auditionNote(60, OscillatorWaveform.SAW)
        engine.economyMode = false
        engine.release()
    }

    @Test
    fun `dsp cutoff automation and section filter sweep audibly modulate rendered audio`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val closedTracks = base.tracks.map { t ->
            if (t.type == com.example.domain.model.TrackType.MAIN_BASS || t.type == com.example.domain.model.TrackType.MAIN_MELODY) {
                t.copy(
                    preset = t.preset.copy(waveform = OscillatorWaveform.SAW, filterCutoffHz = 1200f),
                    cutoffAutomation = List(16) { 0.25f },
                )
            } else t
        }
        val openTracks = closedTracks.map { t ->
            if (t.cutoffAutomation.isNotEmpty()) t.copy(cutoffAutomation = List(16) { 2.0f }) else t
        }
        val engineA = DspAudioEngine()
        val engineB = DspAudioEngine()
        val pcmClosed = engineA.renderStepStereoPcm(base.copy(tracks = closedTracks), step = 0, sampleCount = 2048)
        val pcmOpen = engineB.renderStepStereoPcm(base.copy(tracks = openTracks), step = 0, sampleCount = 2048)
        assertFalse("Cutoff automation closed vs open must differ in rendered PCM", pcmClosed.contentEquals(pcmOpen))

        val secFlat = base.arrangement.first().copy(filterSweep = false, activeTracks = com.example.domain.model.TrackType.entries.toList())
        val secSweep = secFlat.copy(filterSweep = true)
        val engineC = DspAudioEngine()
        val engineD = DspAudioEngine()
        val pcmNoSweep = engineC.renderStepStereoPcm(base, step = 1, sampleCount = 2048, sectionOverride = secFlat)
        val pcmSweep = engineD.renderStepStereoPcm(base, step = 1, sampleCount = 2048, sectionOverride = secSweep)
        assertFalse("Section filterSweep=true must modulate rendered PCM", pcmNoSweep.contentEquals(pcmSweep))
        engineA.release(); engineB.release(); engineC.release(); engineD.release()
    }

    @Test
    fun `dsp mid-side stereo width and target lufs trim measurably shape master bus`() {
        val base = AlgorithmicMusicEngine.buildDefaultProject()
        val pannedTracks = base.tracks.mapIndexed { idx, t ->
            t.copy(pan = if (idx % 2 == 0) -0.75f else 0.75f)
        }
        val monoProject = base.copy(
            tracks = pannedTracks,
            mix = base.mix.copy(stereoWidth = 0f, reverbMix = 0.25f, chorusDepth = 0.4f),
        )
        val wideProject = monoProject.copy(
            mix = monoProject.mix.copy(stereoWidth = 1.1f),
        )
        val engineMono = DspAudioEngine()
        val engineWide = DspAudioEngine()
        val pcmMono = engineMono.renderStepStereoPcm(monoProject, step = 0, sampleCount = 2048)
        val pcmWide = engineWide.renderStepStereoPcm(wideProject, step = 0, sampleCount = 2048)

        var monoSideEnergy = 0.0
        var wideSideEnergy = 0.0
        for (i in 0 until 2048) {
            val lM = pcmMono[i * 2].toDouble()
            val rM = pcmMono[i * 2 + 1].toDouble()
            monoSideEnergy += kotlin.math.abs(lM - rM)

            val lW = pcmWide[i * 2].toDouble()
            val rW = pcmWide[i * 2 + 1].toDouble()
            wideSideEnergy += kotlin.math.abs(lW - rW)
        }
        assertEquals("stereoWidth=0f must produce pure mono (L == R)", 0.0, monoSideEnergy, 1e-4)
        assertTrue("stereoWidth=1.1f must produce measurable stereo width ($wideSideEnergy)", wideSideEnergy > 1.0)

        val quietProj = base.copy(mastering = base.mastering.copy(targetLufs = -16f))
        val loudProj = base.copy(mastering = base.mastering.copy(targetLufs = -8f))
        val engineQuiet = DspAudioEngine()
        val engineLoud = DspAudioEngine()
        val pcmQuiet = engineQuiet.renderStepStereoPcm(quietProj, step = 0, sampleCount = 2048)
        val pcmLoud = engineLoud.renderStepStereoPcm(loudProj, step = 0, sampleCount = 2048)

        val rmsQuiet = kotlin.math.sqrt(pcmQuiet.map { it.toDouble() * it.toDouble() }.average())
        val rmsLoud = kotlin.math.sqrt(pcmLoud.map { it.toDouble() * it.toDouble() }.average())
        assertTrue("targetLufs=-8 must render louder RMS than -16 ($rmsLoud vs $rmsQuiet)", rmsLoud > rmsQuiet * 1.1)

        engineMono.release(); engineWide.release(); engineQuiet.release(); engineLoud.release()
    }

    @Test
    fun `dsp focusDuckGain attenuates master output cleanly and smart advisor reflects real counts`() {
        val project = AlgorithmicMusicEngine.buildDefaultProject()
        val engNormal = DspAudioEngine().apply { focusDuckGain = 1.0f }
        val engDucked = DspAudioEngine().apply { focusDuckGain = 0.28f }
        val pcmNormal = engNormal.renderStepStereoPcm(project, step = 0, sampleCount = 2048)
        val pcmDucked = engDucked.renderStepStereoPcm(project, step = 0, sampleCount = 2048)

        val rmsNormal = kotlin.math.sqrt(pcmNormal.map { it.toDouble() * it.toDouble() }.average())
        val rmsDucked = kotlin.math.sqrt(pcmDucked.map { it.toDouble() * it.toDouble() }.average())
        assertTrue("Ducked audio must be noticeably quieter ($rmsDucked vs $rmsNormal)", rmsDucked < rmsNormal * 0.5)
        engDucked.stop()
        assertEquals("stop() must reset focusDuckGain to 1.0f", 1.0f, engDucked.focusDuckGain, 0.001f)
        engNormal.release(); engDucked.release()

        val homeSnap = com.example.domain.ai.SmartContextAdvisor.analyze(
            currentRoute = "home",
            project = project,
            harmonicReport = null,
            isClipping = false,
            hasSnapshots = true,
            hasConfiguredApi = true,
            hasActiveLocalModel = false,
            promptBriefBlank = false,
            variantsCount = 1,
        )
        assertTrue(homeSnap.recommendations.any { it.title.contains("${com.example.ui.components.curatedGenreBriefs.size}") })

        val settingsSnap = com.example.domain.ai.SmartContextAdvisor.analyze(
            currentRoute = "settings",
            project = project,
            harmonicReport = null,
            isClipping = false,
            hasSnapshots = true,
            hasConfiguredApi = true,
            hasActiveLocalModel = false,
            promptBriefBlank = false,
            variantsCount = 1,
        )
        assertTrue(settingsSnap.recommendations.any { it.reason.contains("${AccentPalette.entries.size}") })
    }
}
