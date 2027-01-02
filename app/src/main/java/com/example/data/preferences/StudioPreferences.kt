package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.IntelligenceMode
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "melody_lab_prefs")

enum class PreferredAiProvider(val label: String) {
    AUTO("Auto (Local → Offline)"),
    LOCAL_LLM("Local LLM"),
    CLOUD_GEMINI("Cloud AI (Gemini)"),
    ALGORITHMIC_ONLY("Offline Engine Only"),
}

enum class AppLanguage(val code: String, val label: String) {
    FR("fr", "Français"),
    EN("en", "English"),
}

data class StudioPrefsState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.CYAN,
    val appLanguage: AppLanguage = AppLanguage.FR,
    val preferredProvider: PreferredAiProvider = PreferredAiProvider.AUTO,
    val activeLocalModelId: String? = null,
    val lowRamMode: Boolean = true,
    val aiMemoryEnabled: Boolean = true,
    val lastProjectId: String? = null,
    val routingMode: com.example.domain.model.AiRoutingMode = com.example.domain.model.AiRoutingMode.HYBRID,
    val intelligenceMode: IntelligenceMode = IntelligenceMode.AUTOPILOT,
    // Phase 3 & Phase 6 persistent studio settings
    val textScale: Float = 1.0f,
    val economyMode: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val autoFallbackLocalToCloud: Boolean = true,
    val aiSystemPrompt: String = "",
    val aiHistoryLimit: Int = 12,
    val quickActionsOrder: List<String> = DEFAULT_QUICK_ACTIONS_ORDER,
    val compactStudioMode: Boolean = false,
) {
    companion object {
        val DEFAULT_QUICK_ACTIONS_ORDER = listOf(
            "BALANCE_MIX",
            "MASTER_CLUB",
            "INCREASE_ENERGY",
            "ADAPT_DURATION_120",
            "MORE_MELODIC",
            "MORE_RHYTHMIC",
        )
    }
}

class StudioPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val PREFERRED_PROVIDER = stringPreferencesKey("preferred_ai_provider")
        val ACTIVE_LOCAL_MODEL_ID = stringPreferencesKey("active_local_model_id")
        val LOW_RAM_MODE = booleanPreferencesKey("low_ram_mode")
        val AI_MEMORY_ENABLED = booleanPreferencesKey("ai_memory_enabled")
        val LAST_PROJECT_ID = stringPreferencesKey("last_project_id")
        val ROUTING_MODE = stringPreferencesKey("ai_routing_mode")
        val INTELLIGENCE_MODE = stringPreferencesKey("intelligence_mode")
        val TEXT_SCALE = floatPreferencesKey("text_scale")
        val ECONOMY_MODE = booleanPreferencesKey("economy_mode")
        val ONBOARDING_DONE = booleanPreferencesKey("has_completed_onboarding")
        val AUTO_FALLBACK_BIDIR = booleanPreferencesKey("auto_fallback_local_cloud")
        val AI_SYSTEM_PROMPT = stringPreferencesKey("ai_system_prompt")
        val AI_HISTORY_LIMIT = intPreferencesKey("ai_history_limit")
        val QUICK_ACTIONS_ORDER = stringPreferencesKey("quick_actions_order")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val COMPACT_STUDIO_MODE = booleanPreferencesKey("compact_studio_mode")
    }

    val prefsFlow: Flow<StudioPrefsState> = context.studioDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { p ->
            val rawOrder = p[Keys.QUICK_ACTIONS_ORDER]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: StudioPrefsState.DEFAULT_QUICK_ACTIONS_ORDER
            StudioPrefsState(
                themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK,
                accentPalette = p[Keys.ACCENT_PALETTE]?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() }
                    ?: AccentPalette.CYAN,
                appLanguage = p[Keys.APP_LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                    ?: AppLanguage.FR,
                preferredProvider = p[Keys.PREFERRED_PROVIDER]?.let {
                    runCatching { PreferredAiProvider.valueOf(it) }.getOrNull()
                } ?: PreferredAiProvider.AUTO,
                activeLocalModelId = p[Keys.ACTIVE_LOCAL_MODEL_ID],
                lowRamMode = p[Keys.LOW_RAM_MODE] ?: true,
                aiMemoryEnabled = p[Keys.AI_MEMORY_ENABLED] ?: true,
                lastProjectId = p[Keys.LAST_PROJECT_ID],
                routingMode = p[Keys.ROUTING_MODE]?.let {
                    runCatching { com.example.domain.model.AiRoutingMode.valueOf(it) }.getOrNull()
                } ?: com.example.domain.model.AiRoutingMode.HYBRID,
                intelligenceMode = p[Keys.INTELLIGENCE_MODE]?.let {
                    runCatching { IntelligenceMode.valueOf(it) }.getOrNull()
                } ?: IntelligenceMode.AUTOPILOT,
                textScale = (p[Keys.TEXT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.35f),
                economyMode = p[Keys.ECONOMY_MODE] ?: false,
                hasCompletedOnboarding = p[Keys.ONBOARDING_DONE] ?: false,
                autoFallbackLocalToCloud = p[Keys.AUTO_FALLBACK_BIDIR] ?: true,
                aiSystemPrompt = p[Keys.AI_SYSTEM_PROMPT].orEmpty(),
                aiHistoryLimit = (p[Keys.AI_HISTORY_LIMIT] ?: 12).coerceIn(4, 30),
                quickActionsOrder = rawOrder,
                compactStudioMode = p[Keys.COMPACT_STUDIO_MODE] ?: false,
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(accent: AccentPalette) {
        context.studioDataStore.edit { it[Keys.ACCENT_PALETTE] = accent.name }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.studioDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setPreferredProvider(provider: PreferredAiProvider) {
        context.studioDataStore.edit { it[Keys.PREFERRED_PROVIDER] = provider.name }
    }

    suspend fun setActiveLocalModelId(modelId: String?) {
        context.studioDataStore.edit { prefs ->
            if (modelId == null) prefs.remove(Keys.ACTIVE_LOCAL_MODEL_ID)
            else prefs[Keys.ACTIVE_LOCAL_MODEL_ID] = modelId
        }
    }

    suspend fun setLowRamMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.LOW_RAM_MODE] = enabled }
    }

    suspend fun setAiMemoryEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AI_MEMORY_ENABLED] = enabled }
    }

    suspend fun setLastProjectId(projectId: String) {
        context.studioDataStore.edit { it[Keys.LAST_PROJECT_ID] = projectId }
    }

    suspend fun setRoutingMode(mode: com.example.domain.model.AiRoutingMode) {
        context.studioDataStore.edit { it[Keys.ROUTING_MODE] = mode.name }
    }

    suspend fun setIntelligenceMode(mode: IntelligenceMode) {
        context.studioDataStore.edit { it[Keys.INTELLIGENCE_MODE] = mode.name }
    }

    suspend fun setTextScale(scale: Float) {
        context.studioDataStore.edit { it[Keys.TEXT_SCALE] = scale.coerceIn(0.85f, 1.35f) }
    }

    suspend fun setEconomyMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.ECONOMY_MODE] = enabled }
    }

    suspend fun setHasCompletedOnboarding(done: Boolean) {
        context.studioDataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setAutoFallbackLocalToCloud(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_FALLBACK_BIDIR] = enabled }
    }

    suspend fun setAiSystemPrompt(prompt: String) {
        context.studioDataStore.edit { it[Keys.AI_SYSTEM_PROMPT] = prompt.trim() }
    }

    suspend fun setAiHistoryLimit(limit: Int) {
        context.studioDataStore.edit { it[Keys.AI_HISTORY_LIMIT] = limit.coerceIn(4, 30) }
    }

    suspend fun setQuickActionsOrder(order: List<String>) {
        val sanitized = order.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            .ifEmpty { StudioPrefsState.DEFAULT_QUICK_ACTIONS_ORDER }
        context.studioDataStore.edit { it[Keys.QUICK_ACTIONS_ORDER] = sanitized.joinToString(",") }
    }

    suspend fun setCompactStudioMode(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.COMPACT_STUDIO_MODE] = enabled }
    }

    suspend fun applyPortableSettings(
        themeMode: ThemeMode,
        accentPalette: AccentPalette,
        textScale: Float,
        economyMode: Boolean,
        lowRamMode: Boolean,
        aiMemoryEnabled: Boolean,
        routingMode: com.example.domain.model.AiRoutingMode,
        intelligenceMode: IntelligenceMode,
        autoFallbackLocalToCloud: Boolean,
        aiSystemPrompt: String,
        aiHistoryLimit: Int,
        quickActionsOrder: List<String>,
    ) {
        context.studioDataStore.edit { p ->
            p[Keys.THEME_MODE] = themeMode.name
            p[Keys.ACCENT_PALETTE] = accentPalette.name
            p[Keys.TEXT_SCALE] = textScale.coerceIn(0.85f, 1.35f)
            p[Keys.ECONOMY_MODE] = economyMode
            p[Keys.LOW_RAM_MODE] = lowRamMode
            p[Keys.AI_MEMORY_ENABLED] = aiMemoryEnabled
            p[Keys.ROUTING_MODE] = routingMode.name
            p[Keys.INTELLIGENCE_MODE] = intelligenceMode.name
            p[Keys.AUTO_FALLBACK_BIDIR] = autoFallbackLocalToCloud
            p[Keys.AI_SYSTEM_PROMPT] = aiSystemPrompt.trim()
            p[Keys.AI_HISTORY_LIMIT] = aiHistoryLimit.coerceIn(4, 30)
            if (quickActionsOrder.isNotEmpty()) {
                p[Keys.QUICK_ACTIONS_ORDER] = quickActionsOrder.distinct().joinToString(",")
            }
        }
    }
}
