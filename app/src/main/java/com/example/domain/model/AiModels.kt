package com.example.domain.model

enum class AiEngineStatus(val badge: String, val detail: String) {
    LOCAL_AI_ACTIVE("LOCAL AI ACTIVE", "On-device small LLM + DSP rules active"),
    CLOUD_AI_ACTIVE("CLOUD AI ACTIVE", "Optional Gemini Cloud AI (Firebase AI Logic)"),
    OFFLINE_MODE("OFFLINE MODE", "Deterministic music engine active (zero network)"),
    AI_UNAVAILABLE("AI UNAVAILABLE", "Cloud unreachable; algorithmic fallback ready"),
}

enum class IntelligenceMode(val label: String, val shortLabel: String, val subtitle: String) {
    MANUAL("Manuel", "Manuel", "100% manuel — contrôle total du studio sans automatisation IA"),
    COPILOT("Assisté", "Assisté", "Co-création IA — idées, propositions & actions rapides validées"),
    AUTOPILOT("Automatique", "Auto", "Pilote auto — composition, presets, durée, mix, master & script"),
    RANDOM_CREATIVE("Surprise", "Surprise", "Aléatoire contrôlé par seed reproductible"),
}

enum class AiRole(val title: String, val responsibility: String) {
    MUSIC_PLANNER("Music Planner", "Parses brief into validated MusicProjectPlan"),
    CREATIVE_ASSISTANT("Creative Assistant", "Proposes chords, melodies, presets & variations"),
    DECISION_ENGINE("Decision Engine", "Orchestrates workflow, constraints & module routing"),
}

enum class AutopilotStepStatus {
    PENDING,
    RUNNING,
    DONE,
    PAUSED,
    SKIPPED,
    FAILED,
}

data class AutopilotStep(
    val index: Int,
    val title: String,
    val module: String,
    val status: AutopilotStepStatus = AutopilotStepStatus.PENDING,
    val detail: String = "",
)

data class AiActivityEntry(
    val id: String,
    val timestampMs: Long,
    val role: AiRole,
    val title: String,
    val detail: String,
    val sourceLabel: String,
    val isWarning: Boolean = false,
)

data class CopilotSuggestion(
    val id: String,
    val title: String,
    val category: String,
    val summary: String,
    val actionKey: String,
    val applied: Boolean = false,
)

data class RandomCreativeConfig(
    val randomnessPercent: Int = 50,
    val seed: Long = 202612L,
    val lockedElements: Set<String> = emptySet(),
) {
    val label: String
        get() = when {
            randomnessPercent <= 10 -> "Coherent & Conventional"
            randomnessPercent <= 35 -> "Moderate Variations"
            randomnessPercent <= 65 -> "Balanced Creativity"
            randomnessPercent <= 85 -> "High Experimentation"
            else -> "Maximum Experimentation"
        }
}

enum class LocalModelDownloadStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    PAUSED,
    VERIFYING,
    INSTALLED,
    ACTIVE,
    ERROR,
    BLOCKED_OVER_LIMIT,
}

data class LocalLlmModelSpec(
    val id: String,
    val name: String,
    val provider: String,
    val version: String,
    val parameterCount: String,
    val sizeBytes: Long,
    val quantization: String,
    val supportedLanguages: List<String>,
    val runtime: String,
    val estimatedRamMb: Int,
    val license: String,
    val officialSource: String,
    val downloadUrl: String,
    val expectedSha256: String,
    val recommendedRole: AiRole,
    val description: String,
    val isVerifiedOverLimit: Boolean = false,
    val hasVerifiedOfficialSha256: Boolean = expectedSha256.matches(Regex("^[a-fA-F0-9]{64}$")),
) {
    val sizeMb: Double get() = sizeBytes / 1_000_000.0
    val withinTarget900Mb: Boolean get() = sizeBytes <= TARGET_PACKAGE_BYTES
    val withinHardCap1Gb: Boolean get() = sizeBytes <= MAX_PACKAGE_BYTES

    companion object {
        const val TARGET_PACKAGE_BYTES: Long = 900_000_000L
        const val MAX_PACKAGE_BYTES: Long = 1_000_000_000L
    }
}

data class LocalModelRuntimeState(
    val spec: LocalLlmModelSpec,
    val status: LocalModelDownloadStatus = LocalModelDownloadStatus.NOT_DOWNLOADED,
    val downloadedBytes: Long = 0L,
    val progressFraction: Float = 0f,
    val speedBytesPerSec: Long = 0L,
    val sha256Verified: Boolean = false,
    val integrityStatusLabel: String = "Not downloaded",
    val nativeRuntimeReady: Boolean = false,
    val actualSha256: String? = null,
    val localFilePath: String? = null,
    val measuredRamMb: Int? = null,
    val errorMessage: String? = null,
    val deviceCompatibility: String = "Compatible",
)

data class DeviceMemoryTelemetry(
    val totalRamMb: Int,
    val availableRamMb: Int,
    val appHeapUsedMb: Int,
    val appHeapMaxMb: Int,
    val isLowRamDevice: Boolean,
    val safeBudgetForLlmMb: Int,
)

data class AiMemoryPreference(
    val id: String,
    val category: String,
    val key: String,
    val value: String,
    val confidence: Float = 0.85f,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

data class PlanValidationReport(
    val isValid: Boolean,
    val schemaVersion: Int,
    val source: String,
    val rawJsonPreview: String,
    val executedCommands: List<String>,
    val warnings: List<String>,
    val errors: List<String>,
    val sanitizedPlan: MusicProjectPlan? = null,
    val validatedAtMs: Long = System.currentTimeMillis(),
)
