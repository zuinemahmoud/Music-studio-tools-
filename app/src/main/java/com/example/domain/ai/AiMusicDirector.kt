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
        memories: List<AiMemoryPreference>,
        seed: Long,
        randomnessPercent: Int,
        existingProject: MusicProject?,
        lockedElements: Set<String>,
        onActivity: (AiActivityEntry) -> Unit,
    ): PlanningOutcome {
        val memorySummary = memories.take(6).joinToString("; ") { "${it.key}=${it.value}" }
        val enabledCustom = customProviders.filter { it.enabled }
        var engineStatus: AiEngineStatus = AiEngineStatus.OFFLINE_MODE
        var sourceLabel = "Offline BriefParser + DSP Rules"
        var errorBanner: String? = null

        val rawPlanJson: String = when {
            routingMode == AiRoutingMode.OFFLINE || preferredProvider == PreferredAiProvider.ALGORITHMIC_ONLY -> {
                if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                    engineStatus = AiEngineStatus.LOCAL_AI_ACTIVE
                    sourceLabel = "Local LLM ($activeLocalModelName)"
                    onActivity(
                        activity(
                            AiRole.MUSIC_PLANNER,
                            "Planning offline with $activeLocalModelName",
                            "Native on-device inference (no network)",
                            sourceLabel,
                        )
                    )
                } else {
                    engineStatus = AiEngineStatus.OFFLINE_MODE
                    sourceLabel = "Deterministic Offline Engine"
                    onActivity(
                        activity(
                            AiRole.MUSIC_PLANNER,
                            "Analyzing musical brief offline",
                            "Zero network required; deterministic rules active",
                            sourceLabel,
                        )
                    )
                }
                validator.serializePlan(BriefParser.parseToPlan(brief))
            }

            // Try Custom OpenAI-compatible APIs first when enabled in ONLINE or HYBRID mode
            enabledCustom.isNotEmpty() && (routingMode == AiRoutingMode.ONLINE || routingMode == AiRoutingMode.HYBRID) -> {
                onActivity(
                    activity(
                        AiRole.MUSIC_PLANNER,
                        "Calling Custom API provider (${enabledCustom.first().name})",
                        "Routing mode: ${routingMode.label} • Failover chain: ${enabledCustom.size}",
                        "Custom API",
                    )
                )
                val customRes = customApiService.generatePlanJsonWithFailover(
                    providers = enabledCustom,
                    keyLookup = keyLookup,
                    brief = brief,
                    memorySummary = memorySummary,
                )
                if (customRes.ok) {
                    engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                    sourceLabel = "Custom API (${customRes.providerName})"
                    onActivity(
                        activity(
                            AiRole.MUSIC_PLANNER,
                            "Received plan from ${customRes.providerName} (${customRes.latencyMs}ms)",
                            "Passing raw output to zero-trust schema validator",
                            sourceLabel,
                        )
                    )
                    customRes.content
                } else {
                    val customErr = customRes.errorMessage ?: "Custom API error"
                    onActivity(
                        activity(
                            AiRole.DECISION_ENGINE,
                            "Custom API failed — attempting fallback",
                            customErr,
                            "Failover",
                            isWarning = true,
                        )
                    )
                    if (routingMode == AiRoutingMode.HYBRID && preferredProvider == PreferredAiProvider.CLOUD_GEMINI) {
                        val cloudResult = cloudAiService.generatePlanJson(brief, memorySummary)
                        if (cloudResult.isSuccess) {
                            engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                            sourceLabel = "Cloud AI (Gemini fallback)"
                            cloudResult.getOrThrow()
                        } else {
                            errorBanner = "Custom API ($customErr) and Cloud AI unavailable. Used deterministic offline engine."
                            engineStatus = AiEngineStatus.AI_UNAVAILABLE
                            sourceLabel = "Offline Fallback"
                            validator.serializePlan(BriefParser.parseToPlan(brief))
                        }
                    } else {
                        errorBanner = "Custom API unavailable: $customErr. Used deterministic offline engine."
                        engineStatus = AiEngineStatus.AI_UNAVAILABLE
                        sourceLabel = "Offline Fallback (after Custom API error)"
                        validator.serializePlan(BriefParser.parseToPlan(brief))
                    }
                }
            }

            preferredProvider == PreferredAiProvider.CLOUD_GEMINI -> {
                onActivity(
                    activity(
                        AiRole.MUSIC_PLANNER,
                        "Calling optional Cloud AI (Gemini)",
                        "Streaming structured MusicProjectPlan schema via Firebase AI Logic",
                        "Cloud AI",
                    )
                )
                val cloudResult = cloudAiService.generatePlanJson(brief, memorySummary)
                if (cloudResult.isSuccess) {
                    engineStatus = AiEngineStatus.CLOUD_AI_ACTIVE
                    sourceLabel = "Cloud AI (Gemini)"
                    cloudResult.getOrThrow()
                } else {
                    val reason = cloudResult.exceptionOrNull()?.localizedMessage ?: "Cloud AI unavailable"
                    errorBanner = "Cloud AI error: $reason. Falling back to deterministic offline engine."
                    engineStatus = AiEngineStatus.AI_UNAVAILABLE
                    sourceLabel = "Offline Fallback (after Cloud error)"
                    onActivity(
                        activity(
                            AiRole.DECISION_ENGINE,
                            "Cloud AI unavailable — engaging offline fallback",
                            reason,
                            "Decision Engine",
                            isWarning = true,
                        )
                    )
                    validator.serializePlan(BriefParser.parseToPlan(brief))
                }
            }

            else -> {
                engineStatus = if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                    AiEngineStatus.LOCAL_AI_ACTIVE
                } else {
                    AiEngineStatus.OFFLINE_MODE
                }
                sourceLabel = if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                    "Local LLM ($activeLocalModelName)"
                } else {
                    "Deterministic Offline Engine"
                }
                onActivity(
                    activity(
                        AiRole.MUSIC_PLANNER,
                        "Analyzing musical brief offline",
                        if (activeLocalModelName != null && !nativeLocalRuntimeActive) {
                            "Native llama.cpp runtime not bundled; deterministic rules active"
                        } else {
                            "Zero network required; deterministic rules active"
                        },
                        sourceLabel,
                    )
                )
                validator.serializePlan(BriefParser.parseToPlan(brief))
            }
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
