package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class LyricsSection(
    val id: String,
    val label: String, // Verse 1, Chorus, Bridge, Outro
    val lines: List<String>,
)

@JsonClass(generateAdapter = true)
data class LyricsDocument(
    val id: String,
    val projectId: String,
    val title: String,
    val language: String, // Français, English, العربية, Español
    val topic: String,
    val emotion: String,
    val genre: String,
    val rhymeScheme: String, // AABB, ABAB, Free
    val bpmTarget: Int,
    val complexity: String, // Simple, Balanced, Poetic
    val sections: List<LyricsSection>,
    val updatedAtMs: Long = System.currentTimeMillis(),
) {
    fun toPlainText(): String = buildString {
        appendLine(title.uppercase())
        appendLine("[$language • $genre • $bpmTarget BPM • $emotion • $rhymeScheme]")
        appendLine()
        sections.forEach { sec ->
            appendLine("[${sec.label}]")
            sec.lines.forEach { appendLine(it) }
            appendLine()
        }
    }

    fun toMarkdown(): String = buildString {
        appendLine("# $title")
        appendLine("*$language · $genre · $bpmTarget BPM · $emotion · $rhymeScheme*")
        appendLine()
        sections.forEach { sec ->
            appendLine("## ${sec.label}")
            sec.lines.forEach { appendLine(it) }
            appendLine()
        }
    }
}

enum class CoverStyle(val label: String) {
    HARMONIC_WAVES("Harmonic Waves"),
    GEOMETRIC_PRISM("Geometric Prism"),
    ORBITAL_VINYL("Orbital Vinyl"),
    MINIMAL_GRID("Minimal Grid"),
    AURORA_RINGS("Aurora Rings"),
}

@JsonClass(generateAdapter = true)
data class CoverDesign(
    val id: String,
    val projectId: String,
    val title: String,
    val subtitle: String,
    val artist: String,
    val album: String,
    val style: CoverStyle = CoverStyle.HARMONIC_WAVES,
    val bgStartHex: String = "#0B1020",
    val bgEndHex: String = "#14273E",
    val accentHex: String = "#00E5FF",
    val secondaryHex: String = "#FFB300",
    val textHex: String = "#F4F7FC",
    val marginPercent: Int = 8,
    val seed: Long = 2026L,
    val svgMarkup: String = "",
    val backgroundPhotoUri: String? = null,
    val isFavorite: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

enum class AiRoutingMode(val label: String, val subtitle: String) {
    OFFLINE("Offline", "Local deterministic engines & verified local LLM"),
    LOCAL_FIRST("Local First", "Prefer local engine, fallback to cloud API"),
    CLOUD_FIRST("Cloud First", "Prefer configured cloud APIs, fallback offline"),
    BEST_AVAILABLE("Best Available", "Choose best healthy endpoint by latency & RAM"),
    ONLINE("Online", "Selected custom API or Gemini direct only"),
    HYBRID("Hybrid", "Balanced cloud failover + offline fallback"),
    MANUAL("Manual", "Use only the explicitly selected provider"),
}

@JsonClass(generateAdapter = true)
data class DiscoveredModelInfo(
    val id: String,
    val name: String = id,
    val isFree: Boolean = false,
    val priceSummary: String = "",
)

data class FreeProviderTemplate(
    val id: String,
    val name: String,
    val baseUrl: String,
    val endpoint: String,
    val defaultFreeModel: String,
    val requiresKey: Boolean,
    val freeTierNote: String,
)

@JsonClass(generateAdapter = true)
data class CustomAiProvider(
    val id: String,
    val name: String,
    val baseUrl: String,
    val endpoint: String = "/v1/chat/completions",
    val modelId: String,
    val timeoutSec: Int = 30,
    val temperature: Float = 0.7f,
    val maxTokens: Int = 1024,
    val enabled: Boolean = true,
    val priority: Int = 1,
    val isFallback: Boolean = false,
    val hasApiKeyStored: Boolean = false, // Key stored encrypted in Android Keystore vault
    val lastTestStatus: String = "Untested",
    val lastLatencyMs: Long = 0L,
    val lastError: String? = null,
    val discoveredModels: List<String> = emptyList(),
    val freeModels: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class MusicScriptBundle(
    val simplePrompt: String,
    val detailedPrompt: String,
    val structuredScript: String,
    val musicalJson: String,
    val negativePrompt: String,
    val genrePreset: String,
)

@JsonClass(generateAdapter = true)
data class TranscribedMidiNote(
    val midiNote: Int,
    val startStep: Int,
    val durationSteps: Int,
    val confidence: Float,
    val frequencyHz: Double,
)

@JsonClass(generateAdapter = true)
data class AudioSampleItem(
    val id: String,
    val name: String,
    val uriString: String,
    val mimeType: String,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val bpm: Int? = null,
    val musicalKey: String? = null,
    val tags: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val trimStartFraction: Float = 0f,
    val trimEndFraction: Float = 1f,
    val waveformPeaks: List<Float> = emptyList(),
    val addedAtMs: Long = System.currentTimeMillis(),
    // Provenance & licensing (Freesound / external catalogs)
    val author: String? = null,
    val source: String = "Local Device (SAF)",
    val sourceUrl: String? = null,
    val license: String = "User local file",
    val commercialAllowed: Boolean = true,
    val attributionRequired: Boolean = false,
    val isCachedOffline: Boolean = false,
)

