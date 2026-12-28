package com.example.domain.music

import android.content.Context
import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.model.SynthPreset
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

@JsonClass(generateAdapter = true)
data class UserPresetCatalogJson(
    val schemaVersion: Int = 1,
    val userPresets: List<SynthPreset> = emptyList(),
    val favoriteIds: List<String> = emptyList(),
)

/**
 * Persistent local store for user-authored/duplicated synth presets and favorites.
 * Uses atomic temp-file writes and deduplicates imported presets safely.
 */
class UserPresetStore(
    private val storageFile: File,
) {
    constructor(context: Context) : this(File(context.filesDir, "user_synth_presets.json"))

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val catalogAdapter = moshi.adapter(UserPresetCatalogJson::class.java).indent("  ")

    private val _userPresets = MutableStateFlow<List<SynthPreset>>(emptyList())
    val userPresets: StateFlow<List<SynthPreset>> = _userPresets.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    init {
        loadFromDisk()
    }

    private fun loadFromDisk() {
        if (!storageFile.exists()) return
        runCatching {
            val raw = storageFile.readText(Charsets.UTF_8)
            val parsed = catalogAdapter.fromJson(raw)
            if (parsed != null) {
                _userPresets.value = parsed.userPresets.distinctBy { it.id }
                _favoriteIds.value = parsed.favoriteIds.toSet()
            }
        }.onFailure { err ->
            StudioErrorLogger.warn("UserPresetStore", "Impossible de relire les presets utilisateur", err)
        }
    }

    private fun persist() {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val payload = catalogAdapter.toJson(
                UserPresetCatalogJson(
                    schemaVersion = 1,
                    userPresets = _userPresets.value,
                    favoriteIds = _favoriteIds.value.sorted(),
                )
            )
            val tmp = File(storageFile.parentFile, "${storageFile.name}.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (!tmp.renameTo(storageFile)) {
                storageFile.writeText(payload, Charsets.UTF_8)
                tmp.delete()
            }
        }.onFailure { err ->
            StudioErrorLogger.error("UserPresetStore", "Erreur sauvegarde presets utilisateur", err)
        }
    }

    fun saveOrDuplicatePreset(basePreset: SynthPreset, customName: String, overwriteId: String? = null): SynthPreset {
        val cleanName = customName.trim().ifBlank { "${basePreset.name} Custom" }.take(40)
        val saved = if (overwriteId != null && overwriteId.startsWith("user_")) {
            basePreset.copy(id = overwriteId, name = cleanName)
        } else {
            basePreset.copy(
                id = "user_${UUID.randomUUID().toString().take(8)}",
                name = cleanName,
            )
        }
        val next = _userPresets.value.filterNot { it.id == saved.id } + saved
        _userPresets.value = next.distinctBy { it.id }
        persist()
        return saved
    }

    fun deleteUserPreset(presetId: String): Boolean {
        if (!presetId.startsWith("user_")) return false
        val before = _userPresets.value.size
        _userPresets.value = _userPresets.value.filterNot { it.id == presetId }
        _favoriteIds.value = _favoriteIds.value - presetId
        persist()
        return _userPresets.value.size != before
    }

    fun toggleFavorite(presetId: String): Boolean {
        val next = _favoriteIds.value.toMutableSet()
        val isFav = if (presetId in next) {
            next.remove(presetId)
            false
        } else {
            next.add(presetId)
            true
        }
        _favoriteIds.value = next
        persist()
        return isFav
    }

    fun applyImported(presets: List<SynthPreset>, favorites: List<String>): Int {
        val existingIds = (_userPresets.value.map { it.id } + SynthPresetLibrary.allPresets.map { it.id }).toSet()
        val existingNames = _userPresets.value.map { it.name.lowercase() }.toSet()
        val additions = presets.filter { p ->
            p.name.isNotBlank() && p.id !in existingIds && p.name.lowercase() !in existingNames
        }.map { p ->
            val safeId = if (p.id.startsWith("user_")) p.id else "user_${UUID.randomUUID().toString().take(8)}"
            p.copy(id = safeId)
        }
        if (additions.isNotEmpty() || favorites.isNotEmpty()) {
            _userPresets.value = (_userPresets.value + additions).distinctBy { it.id }
            _favoriteIds.value = (_favoriteIds.value + favorites).toSet()
            persist()
        }
        return additions.size
    }

    fun exportJson(): String = catalogAdapter.toJson(
        UserPresetCatalogJson(
            schemaVersion = 1,
            userPresets = _userPresets.value,
            favoriteIds = _favoriteIds.value.sorted(),
        )
    )

    fun importJson(raw: String): Result<Int> = runCatching {
        val parsed = catalogAdapter.fromJson(raw)
            ?: throw IllegalArgumentException("JSON de presets invalide ou vide.")
        applyImported(parsed.userPresets, parsed.favoriteIds)
    }
}
