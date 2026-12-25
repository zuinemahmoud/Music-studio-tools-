package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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

data class StudioPrefsState(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentPalette: AccentPalette = AccentPalette.CYAN,
    val preferredProvider: PreferredAiProvider = PreferredAiProvider.AUTO,
    val activeLocalModelId: String? = null,
    val lowRamMode: Boolean = true,
    val aiMemoryEnabled: Boolean = true,
    val lastProjectId: String? = null,
    val routingMode: com.example.domain.model.AiRoutingMode = com.example.domain.model.AiRoutingMode.HYBRID,
    val intelligenceMode: IntelligenceMode = IntelligenceMode.AUTOPILOT,
)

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
    }

    val prefsFlow: Flow<StudioPrefsState> = context.studioDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { p ->
            StudioPrefsState(
                themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK,
                accentPalette = p[Keys.ACCENT_PALETTE]?.let { runCatching { AccentPalette.valueOf(it) }.getOrNull() }
                    ?: AccentPalette.CYAN,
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
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.studioDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(accent: AccentPalette) {
        context.studioDataStore.edit { it[Keys.ACCENT_PALETTE] = accent.name }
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
}
