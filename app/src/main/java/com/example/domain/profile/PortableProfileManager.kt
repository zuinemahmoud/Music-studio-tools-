package com.example.domain.profile

import com.example.data.preferences.StudioPrefsState
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.SynthPreset
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class PortablePreferencesDto(
    val themeMode: String = ThemeMode.DARK.name,
    val accentPalette: String = AccentPalette.CYAN.name,
    val textScale: Float = 1.0f,
    val economyMode: Boolean = false,
    val lowRamMode: Boolean = true,
    val aiMemoryEnabled: Boolean = true,
    val routingMode: String = AiRoutingMode.HYBRID.name,
    val intelligenceMode: String = IntelligenceMode.AUTOPILOT.name,
    val autoFallbackLocalToCloud: Boolean = true,
    val aiSystemPrompt: String = "",
    val aiHistoryLimit: Int = 12,
    val quickActionsOrder: List<String> = StudioPrefsState.DEFAULT_QUICK_ACTIONS_ORDER,
)

@JsonClass(generateAdapter = true)
data class PortableProfileDto(
    val schemaFormat: String = PortableProfileManager.SCHEMA_FORMAT,
    val schemaVersion: Int = PortableProfileManager.SCHEMA_VERSION,
    val appName: String = "Melody Lab Studio",
    val studioBrand: String = "MFTH Studio",
    val exportedAtMs: Long = System.currentTimeMillis(),
    val preferences: PortablePreferencesDto = PortablePreferencesDto(),
    val customProviders: List<CustomAiProvider> = emptyList(),
    val userPresets: List<SynthPreset> = emptyList(),
    val favoritePresetIds: List<String> = emptyList(),
    val memories: List<AiMemoryPreference> = emptyList(),
)

/**
 * Cross-app MFTH Studio Portable Profile exporter & validator.
 * Explicitly strips any sensitive API key storage flags so private credentials
 * are never leaked into shared JSON profile backups.
 */
object PortableProfileManager {
    const val SCHEMA_FORMAT = "mfth_studio_profile_v1"
    const val SCHEMA_VERSION = 1

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(PortableProfileDto::class.java).indent("  ")

    fun exportJson(
        prefs: StudioPrefsState,
        customProviders: List<CustomAiProvider>,
        userPresets: List<SynthPreset>,
        favoritePresetIds: Set<String>,
        memories: List<AiMemoryPreference>,
    ): String {
        val sanitizedProviders = customProviders.map { p ->
            p.copy(hasApiKeyStored = false, lastError = null)
        }
        val dto = PortableProfileDto(
            schemaFormat = SCHEMA_FORMAT,
            schemaVersion = SCHEMA_VERSION,
            exportedAtMs = System.currentTimeMillis(),
            preferences = PortablePreferencesDto(
                themeMode = prefs.themeMode.name,
                accentPalette = prefs.accentPalette.name,
                textScale = prefs.textScale,
                economyMode = prefs.economyMode,
                lowRamMode = prefs.lowRamMode,
                aiMemoryEnabled = prefs.aiMemoryEnabled,
                routingMode = prefs.routingMode.name,
                intelligenceMode = prefs.intelligenceMode.name,
                autoFallbackLocalToCloud = prefs.autoFallbackLocalToCloud,
                aiSystemPrompt = prefs.aiSystemPrompt,
                aiHistoryLimit = prefs.aiHistoryLimit,
                quickActionsOrder = prefs.quickActionsOrder,
            ),
            customProviders = sanitizedProviders,
            userPresets = userPresets,
            favoritePresetIds = favoritePresetIds.sorted(),
            memories = memories,
        )
        return adapter.toJson(dto)
    }

    fun validateAndParse(rawJson: String): Result<PortableProfileDto> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Le fichier de profil est vide." }
        val parsed = adapter.fromJson(trimmed)
            ?: throw IllegalArgumentException("Format JSON de profil non reconnu.")
        require(parsed.schemaFormat == SCHEMA_FORMAT) {
            "Schéma invalide (${parsed.schemaFormat}). Attendu: $SCHEMA_FORMAT."
        }
        require(parsed.schemaVersion in 1..SCHEMA_VERSION) {
            "Version de schéma non supportée (v${parsed.schemaVersion})."
        }
        parsed
    }

    fun parseThemeMode(raw: String): ThemeMode =
        runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.DARK)

    fun parseAccentPalette(raw: String): AccentPalette =
        runCatching { AccentPalette.valueOf(raw) }.getOrDefault(AccentPalette.CYAN)

    fun parseRoutingMode(raw: String): AiRoutingMode =
        runCatching { AiRoutingMode.valueOf(raw) }.getOrDefault(AiRoutingMode.HYBRID)

    fun parseIntelligenceMode(raw: String): IntelligenceMode =
        runCatching { IntelligenceMode.valueOf(raw) }.getOrDefault(IntelligenceMode.AUTOPILOT)
}
