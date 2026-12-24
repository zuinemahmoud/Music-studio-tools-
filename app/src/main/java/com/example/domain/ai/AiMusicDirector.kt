package com.example.domain.ai

import com.example.data.preferences.PreferredAiProvider
import com.example.domain.model.AiActivityEntry
import com.example.domain.model.AiEngineStatus
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRole
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.AutopilotStep
import com.example.domain.model.CopilotSuggestion
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.MusicProject
import com.example.domain.model.PlanValidationReport
import com.example.domain.music.AlgorithmicMusicEngine
import java.util.UUID

data class PlanningOutcome(
    val project: MusicProject,
    val validationReport: PlanValidationReport,
    val compiledCommands: List<MusicDirectorCommand>,
    val engineStatus: AiEngineStatus,
    val sourceLabel: String,
    val errorBanner: String? = null,
)

/**
 * Central AI Music Director orchestrating:
 * - Music Planner (Local LLM adapter / optional Cloud Gemini AI / Deterministic BriefParser)
 * - Schema Validation Engine (zero-trust JSON + musical constraint + security gate)
 * - Creative Assistant (Copilot suggestions & targeted directives)
 * - Decision Engine (17-step Autopilot pipeline definition & execution coordination)
 *
 * Strictly guarantees that no unvalidated output ever reaches DSP, sequencer, or storage layers.
 */
class AiMusicDirector(
    val validator: PlanSchemaValidator = PlanSchemaValidator(),
    private val cloudAiService: CloudAiService = CloudAiService(),
    private val customApiService: CustomApiProviderService = CustomApiProviderService(),
    private val geminiDirectClient: GeminiDirectClient = GeminiDirectClient(),
    private val localLlmEngine: LocalLlmInferenceEngine = LocalLlmInferenceEngine(),
) {

    fun defaultAutopilotSteps(): List<AutopilotStep> = listOf(
        AutopilotStep(1, "Understand musical brief", "Music Planner"),
        AutopilotStep(2, "Select musical style & mood", "Decision Engine"),
        AutopilotStep(3, "Configure BPM, key & scale", "Transport & Harmony"),
        AutopilotStep(4, "Build chord progression", "Harmony Generator"),
        AutopilotStep(5, "Generate evolving melody", "Melody Generator"),
        AutopilotStep(6, "Synthesize sub & main basslines", "Bassline Generator"),
        AutopilotStep(7, "Assign oscillator synth presets", "Oscillator Synth"),
        AutopilotStep(8, "Program kick, snare, hat & perc", "Drum Machine"),
        AutopilotStep(9, "Match internal sample packs", "Sample Library"),
        AutopilotStep(10, "Build 8-section arrangement", "Arrangement Studio"),
        AutopilotStep(11, "Inject rhythmic & melodic variations", "Creative Assistant"),
        AutopilotStep(12, "Route reverb, delay & sidechain FX", "FX Bus"),
        AutopilotStep(13, "Balance stereo mix & headroom", "Mixing Console"),
        AutopilotStep(14, "Calibrate LUFS mastering chain", "Mastering"),
        AutopilotStep(15, "Generate AI Music Script", "Script Generator"),
        AutopilotStep(16, "Create safety snapshot & save", "Version History"),
        AutopilotStep(17, "Ready for audio/MIDI rendering", "Audio Renderer"),
    )

    suspend fun orchestrateFromBrief(
        brief: String,
        preferredProvider: PreferredAiProvider,
        routingMode: AiRoutingMode = AiRoutingMode.HYBRID,
        activeLocalModelName: String?,
        nativeLocalRuntimeActive: Boolean = false,
        customProviders: List<CustomAiProvider> = emptyList(),
        keyLookup: (String) -> String? = { null },
        geminiApiKey: String? = null,
        geminiModelId: String = GeminiDirectClient.DEFAULT_MODEL,
        memories: List<AiMemoryPreference>,
        seed: Long,
        randomnessPercent: Int,
        existingProject: MusicProject?,
        lockedElements: Set<String>,
        onActivity: (AiActivityEntry) -> Unit,
    ): PlanningOutcome {
        val memorySummary = memories.take(6).joinToString("; ") { "${it.key}=${it.value}" }
        val enabledCustom = customProviders.filter { it.enabled }.sortedWith(
            compareBy({ it.isFallback }, { it.priority })
        )
        val bestLatencyCustom = if (routingMode == AiRoutingMode.BEST_AVAILABLE) {
            enabledCustom.sortedWith(
                compareBy(
                    { if (it.lastLatencyMs > 0L) 0 else 1 },
                    { if (it.lastLatencyMs > 0L) it.lastLatencyMs else Long.MAX_VALUE },
                    { it.priority },
                )
            )
        } else {
            enabledCustom
        }
        val hasGeminiDirect = !geminiApiKey.isNullOrBlank()
        var engineStatus: AiEngineStatus = AiEngineStatus.OFFLINE_MODE
        var sourceLabel = "Offline BriefParser + DSP Rules"
        var errorBanner: String? = null

        suspend fun tryCustomApis(chain: List<CustomAiProvider>): ProviderCallResult? {
            if (chain.isEmpty()) return null
            onActivity(
                activity(
                    AiRole.MUSIC_PLANNER,
                    "Calling Custom API (${chain.first().name})",
                    "Mode: ${routingMode.label} • Failover chain: ${chain.size}",
                    "Custom API",
                )
            )
            val res = customApiService.generatePlanJsonWithFailover(
                providers = chain,
                keyLookup = keyLookup,
                brief = brief,
                memorySummary = memorySummary,
            )
            if (res.ok) {
                engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                sourceLabel = "Custom API (${res.providerName})"
                onActivity(
                    activity(
                        AiRole.MUSIC_PLANNER,
                        "Received plan from ${res.providerName} (${res.latencyMs}ms)",
                        "Passing raw output to zero-trust schema validator",
                        sourceLabel,
                    )
                )
            } else {
                onActivity(
                    activity(
                        AiRole.DECISION_ENGINE,
                        "Custom API failed — checking fallback",
                        res.errorMessage ?: "Custom API error",
                        "Failover",
                        isWarning = true,
                    )
                )
            }
            return res
        }

        suspend fun tryGeminiDirect(): ProviderCallResult? {
            val key = geminiApiKey?.trim().orEmpty()
            if (key.isBlank()) return null
            val sys = """
                You are the AI Music Director planner for Melody Lab Studio.
                Output ONLY raw valid JSON matching MusicProjectPlan (no markdown fences).
                schemaVersion: 1, title, genre, bpm (60..200), key, scale (MINOR/MAJOR/DORIAN/PHRYGIAN/LYDIAN/MIXOLYDIAN/HARMONIC_MINOR/MELODIC_MINOR),
                swing (0..0.35), mood, chordProgression, activeTracks, drumPatternKick, drumPatternSnare, drumPatternHiHat, drumPatternPerc,
                arrangementOrder, mixSidechain, mixReverb, masteringTargetLufs, allowedCommands.
                User preferences: $memorySummary
            """.trimIndent()
            onActivity(
                activity(
                    AiRole.MUSIC_PLANNER,
                    "Calling Gemini Direct REST ($geminiModelId)",
                    "Direct API key (no Firebase required) • Mode: ${routingMode.label}",
                    "Gemini Direct",
                )
            )
            val res = geminiDirectClient.generateContent(
                apiKey = key,
                modelId = geminiModelId,
                systemPrompt = sys,
                userPrompt = brief,
                expectJson = true,
                temperature = 0.65f,
            )
            if (res.ok) {
                engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                sourceLabel = res.providerName
                onActivity(
                    activity(
                        AiRole.MUSIC_PLANNER,
                        "Received plan from ${res.providerName} (${res.latencyMs}ms)",
                        "Passing raw output to zero-trust schema validator",
                        sourceLabel,
                    )
                )
            } else {
                onActivity(
                    activity(
                        AiRole.DECISION_ENGINE,
                        "Gemini Direct unavailable — checking fallback",
                        res.errorMessage ?: "Gemini Direct error",
                        "Failover",
                        isWarning = true,
                    )
                )
            }
            return res
        }

        fun offlineFallback(reason: String? = null, markUnavailable: Boolean = false): String {
            engineStatus = when {
                markUnavailable -> AiEngineStatus.AI_UNAVAILABLE
                nativeLocalRuntimeActive && activeLocalModelName != null -> AiEngineStatus.LOCAL_AI_ACTIVE
                else -> AiEngineStatus.OFFLINE_MODE
            }
            sourceLabel = when {
                markUnavailable -> "Offline Fallback"
                nativeLocalRuntimeActive && activeLocalModelName != null -> "Local On-Device Engine ($activeLocalModelName)"
                else -> "Deterministic Offline Engine"
            }
            if (!reason.isNullOrBlank()) {
                errorBanner = reason
            }
            onActivity(
                activity(
                    AiRole.MUSIC_PLANNER,
                    if (markUnavailable) "Engaging offline fallback" else if (nativeLocalRuntimeActive && activeLocalModelName != null) "Executing On-Device Inference ($activeLocalModelName)" else "Analyzing musical brief offline",
                    reason ?: if (nativeLocalRuntimeActive && activeLocalModelName != null) "On-device local neural engine active" else "Zero network required; deterministic rules active",
                    sourceLabel,
                    isWarning = markUnavailable,
                )
            )
            return if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                localLlmEngine.generatePlanJson(brief = brief, activeModelName = activeLocalModelName, memorySummary = memorySummary)
            } else {
                validator.serializePlan(BriefParser.parseToPlan(brief))
            }
        }

        val rawPlanJson: String = when {
            routingMode == AiRoutingMode.OFFLINE ||
                routingMode == AiRoutingMode.LOCAL_FIRST ||
                preferredProvider == PreferredAiProvider.ALGORITHMIC_ONLY -> {
                if (routingMode == AiRoutingMode.LOCAL_FIRST && !nativeLocalRuntimeActive && (bestLatencyCustom.isNotEmpty() || hasGeminiDirect)) {
                    // Local native LLM runtime isn't bundled in this APK — fallback cleanly if cloud is ready
                    val custom = tryCustomApis(bestLatencyCustom)
                    if (custom != null && custom.ok) custom.content
                    else {
                        val gemini = tryGeminiDirect()
                        if (gemini != null && gemini.ok) gemini.content
                        else offlineFallback(
                            reason = listOfNotNull(custom?.errorMessage, gemini?.errorMessage)
                                .joinToString(" | ")
                                .takeIf { it.isNotBlank() }
                                ?.let { "Cloud fallback unavailable ($it). Used deterministic offline engine." },
                            markUnavailable = custom != null || gemini != null,
                        )
                    }
                } else {
                    offlineFallback()
                }
            }

            routingMode == AiRoutingMode.MANUAL -> {
                when (preferredProvider) {
                    PreferredAiProvider.CLOUD_GEMINI -> {
                        val gemini = tryGeminiDirect()
                        if (gemini != null && gemini.ok) gemini.content
                        else {
                            val cloudResult = cloudAiService.generatePlanJson(brief, memorySummary)
                            if (cloudResult.isSuccess) {
                                engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                                sourceLabel = "Cloud AI (Gemini Firebase)"
                                cloudResult.getOrThrow()
                            } else {
                                offlineFallback(
                                    reason = gemini?.errorMessage
                                        ?: cloudResult.exceptionOrNull()?.localizedMessage
                                        ?: "Gemini provider unavailable; used offline engine.",
                                    markUnavailable = true,
                                )
                            }
                        }
                    }
                    else -> {
                        val custom = tryCustomApis(enabledCustom.take(1))
                        if (custom != null && custom.ok) custom.content
                        else offlineFallback(
                            reason = custom?.errorMessage?.let { "Manual provider failed: $it. Used offline engine." },
                            markUnavailable = custom != null,
                        )
                    }
                }
            }

            routingMode == AiRoutingMode.ONLINE ||
                routingMode == AiRoutingMode.CLOUD_FIRST ||
                routingMode == AiRoutingMode.BEST_AVAILABLE ||
                routingMode == AiRoutingMode.HYBRID -> {
                val customRes = tryCustomApis(bestLatencyCustom)
                if (customRes != null && customRes.ok) {
                    customRes.content
                } else {
                    val geminiRes = tryGeminiDirect()
                    if (geminiRes != null && geminiRes.ok) {
                        geminiRes.content
                    } else if (preferredProvider == PreferredAiProvider.CLOUD_GEMINI) {
                        onActivity(
                            activity(
                                AiRole.MUSIC_PLANNER,
                                "Calling optional Cloud AI (Firebase Gemini)",
                                "Fallback via Firebase AI Logic",
                                "Cloud AI",
                            )
                        )
                        val cloudResult = cloudAiService.generatePlanJson(brief, memorySummary)
                        if (cloudResult.isSuccess) {
                            engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                            sourceLabel = "Cloud AI (Gemini Firebase)"
                            cloudResult.getOrThrow()
                        } else {
                            val reason = listOfNotNull(
                                customRes?.errorMessage,
                                geminiRes?.errorMessage,
                                cloudResult.exceptionOrNull()?.localizedMessage,
                            ).joinToString(" | ").ifBlank { "All cloud providers unavailable" }
                            offlineFallback(
                                reason = "$reason. Falling back to deterministic offline engine.",
                                markUnavailable = true,
                            )
                        }
                    } else {
                        val err = listOfNotNull(customRes?.errorMessage, geminiRes?.errorMessage)
                            .joinToString(" | ")
                            .takeIf { it.isNotBlank() }
                        offlineFallback(
                            reason = err?.let { "Cloud APIs unavailable ($it). Used deterministic offline engine." },
                            markUnavailable = err != null,
                        )
                    }
                }
            }

            else -> offlineFallback()
        }

        // Strict zero-trust schema validation & security check
        val report = validator.validateJson(rawPlanJson, sourceLabel)
        val safePlan = if (report.isValid && report.sanitizedPlan != null) {
            report.sanitizedPlan
        } else {
            onActivity(
                activity(
                    AiRole.DECISION_ENGINE,
                    "Schema validator rejected plan — applying safe defaults",
                    report.errors.joinToString("; "),
                    "Schema Validator",
                    isWarning = true,
                )
            )
            BriefParser.parseToPlan(brief)
        }

        val commands = MusicDirectorCommand.compileFromValidatedPlan(safePlan)
        onActivity(
            activity(
                AiRole.DECISION_ENGINE,
                "Schema validated (${commands.size} safe commands)",
                "${safePlan.genre} • ${safePlan.bpm} BPM • ${safePlan.key} ${safePlan.scale}",
                "Schema Validator",
            )
        )

        val materialized = AlgorithmicMusicEngine.materializeFromPlan(
            plan = safePlan,
            promptBrief = brief,
            seed = seed,
            randomnessPercent = randomnessPercent,
            existingProject = existingProject,
            lockedElements = lockedElements,
        )

        return PlanningOutcome(
            project = materialized,
            validationReport = report,
            compiledCommands = commands,
            engineStatus = engineStatus,
            sourceLabel = sourceLabel,
            errorBanner = errorBanner,
        )
    }

    /**
     * Validates raw user-edited or external LLM JSON directly through [PlanSchemaValidator]
     * and applies it safely to the current project if valid.
     */
    fun validateAndApplyRawJson(
        rawJson: String,
        source: String,
        existingProject: MusicProject,
        seed: Long,
        randomnessPercent: Int,
        lockedElements: Set<String>,
    ): Pair<PlanValidationReport, MusicProject?> {
        val report = validator.validateJson(rawJson, source)
        val safePlan = report.sanitizedPlan ?: return report to null
        val updated = AlgorithmicMusicEngine.materializeFromPlan(
            plan = safePlan,
            promptBrief = existingProject.promptBrief,
            seed = seed,
            randomnessPercent = randomnessPercent,
            existingProject = existingProject,
            lockedElements = lockedElements,
        )
        return report to updated
    }

    fun generateCopilotSuggestions(project: MusicProject): List<CopilotSuggestion> = listOf(
        CopilotSuggestion(
            id = "sug_melodic",
            title = "Evolve ${project.rootKey.displayName} ${project.scale.displayName} Hook",
            category = "Melody",
            summary = "Raise lead velocity curve and layer a brighter arpeggiator octave for the Drop.",
            actionKey = "MORE_MELODIC",
        ),
        CopilotSuggestion(
            id = "sug_rhythmic",
            title = "Tighten Organic Groove",
            category = "Drums",
            summary = "Add syncopated off-beat percussion accents and subtle +5% swing to Kick/Hat pocket.",
            actionKey = "MORE_RHYTHMIC",
        ),
        CopilotSuggestion(
            id = "sug_chords",
            title = "Reharmonize 7th Progression",
            category = "Harmony",
            summary = "Swap current progression with a fresh diatonic modal cadence staying strictly in ${project.rootKey.displayName} ${project.scale.displayName}.",
            actionKey = "RANDOM_CHORDS",
        ),
        CopilotSuggestion(
            id = "sug_minimal",
            title = "Strip Back for Hypnotic Space",
            category = "Arrangement",
            summary = "Thin out melody notes, mute arp layer, and deepen stereo reverb send for club headroom.",
            actionKey = "MORE_MINIMAL",
        ),
        CopilotSuggestion(
            id = "sug_preset",
            title = "Audition Analog Synth Presets",
            category = "Sound Design",
            summary = "Swap oscillator waveforms and filter cutoffs on unlocked synth tracks.",
            actionKey = "RANDOM_PRESET",
        ),
    )

    private fun activity(
        role: AiRole,
        title: String,
        detail: String,
        source: String,
        isWarning: Boolean = false,
    ) = AiActivityEntry(
        id = "act_${UUID.randomUUID().toString().take(8)}",
        timestampMs = System.currentTimeMillis(),
        role = role,
        title = title,
        detail = detail,
        sourceLabel = source,
        isWarning = isWarning,
    )
}
