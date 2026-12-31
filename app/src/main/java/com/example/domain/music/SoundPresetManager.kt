package com.example.domain.music

import android.content.Context
import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.model.FilterType
import com.example.domain.model.MixSettings
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.SynthPreset
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

enum class SoundPresetKind(val labelFr: String, val labelEn: String) {
    SYNTH("Synthé", "Synth"),
    DSP_FX("Effets DSP", "DSP FX"),
    COMBINED("Synth + DSP", "Synth + DSP"),
}

@JsonClass(generateAdapter = true)
data class SoundPresetBundle(
    val id: String,
    val name: String,
    val category: String = "Custom",
    val kind: SoundPresetKind = SoundPresetKind.COMBINED,
    val description: String = "",
    val synthPreset: SynthPreset? = null,
    val mixSettings: MixSettings? = null,
    val masterGain: Float? = null,
    val targetLufs: Float? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isFactory: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class SoundPresetCatalogJson(
    val schemaVersion: Int = 1,
    val format: String = "melody_lab_sound_presets",
    val presets: List<SoundPresetBundle> = emptyList(),
    val favoriteIds: List<String> = emptyList(),
)

/**
 * Offline-first persistent store for custom Synthesizer, DSP FX, and Combined sound preset bundles.
 * Uses atomic temp-file writes and supports single-preset / catalog / legacy synth-preset JSON import & export.
 */
class OfflineSoundPresetStore(
    private val storageFile: File,
) {
    constructor(context: Context) : this(File(context.filesDir, "user_sound_presets.json"))

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val catalogAdapter = moshi.adapter(SoundPresetCatalogJson::class.java).indent("  ")
    private val bundleAdapter = moshi.adapter(SoundPresetBundle::class.java).indent("  ")
    private val legacySynthAdapter = moshi.adapter(UserPresetCatalogJson::class.java)

    private val _userPresets = MutableStateFlow<List<SoundPresetBundle>>(emptyList())
    private val _presets = MutableStateFlow<List<SoundPresetBundle>>(factoryPresets)
    val presets: StateFlow<List<SoundPresetBundle>> = _presets.asStateFlow()

    private val _favoriteIds = MutableStateFlow<Set<String>>(emptySet())
    val favoriteIds: StateFlow<Set<String>> = _favoriteIds.asStateFlow()

    init {
        loadFromDisk()
    }

    private fun refreshCombined() {
        _presets.value = _userPresets.value + factoryPresets
    }

    private fun loadFromDisk() {
        if (!storageFile.exists()) {
            refreshCombined()
            return
        }
        runCatching {
            val raw = storageFile.readText(Charsets.UTF_8)
            val parsed = catalogAdapter.fromJson(raw)
            if (parsed != null) {
                _userPresets.value = parsed.presets
                    .filter { it.name.isNotBlank() }
                    .map { sanitizeBundle(it.copy(isFactory = false)) }
                    .distinctBy { it.id }
                _favoriteIds.value = parsed.favoriteIds.toSet()
            }
        }.onFailure { err ->
            StudioErrorLogger.warn("OfflineSoundPresetStore", "Impossible de relire user_sound_presets.json", err)
        }
        refreshCombined()
    }

    private fun persist() {
        runCatching {
            storageFile.parentFile?.mkdirs()
            val payload = catalogAdapter.toJson(
                SoundPresetCatalogJson(
                    schemaVersion = 1,
                    presets = _userPresets.value,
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
            StudioErrorLogger.error("OfflineSoundPresetStore", "Erreur sauvegarde presets audio", err)
        }
    }

    fun saveOrDuplicate(
        name: String,
        category: String,
        kind: SoundPresetKind,
        description: String,
        synthPreset: SynthPreset?,
        mixSettings: MixSettings?,
        masterGain: Float?,
        targetLufs: Float?,
        overwriteId: String? = null,
    ): SoundPresetBundle {
        val cleanName = name.trim().ifBlank { "Preset ${kind.labelEn}" }.take(44)
        val cleanCat = category.trim().ifBlank { "Custom" }.take(24)
        val safeSynth = if (kind == SoundPresetKind.DSP_FX) null else synthPreset
        val safeMix = if (kind == SoundPresetKind.SYNTH) null else mixSettings
        val id = if (overwriteId != null && overwriteId.startsWith("snd_user_")) {
            overwriteId
        } else {
            "snd_user_${UUID.randomUUID().toString().take(8)}"
        }
        val bundle = sanitizeBundle(
            SoundPresetBundle(
                id = id,
                name = cleanName,
                category = cleanCat,
                kind = kind,
                description = description.trim().take(160),
                synthPreset = safeSynth?.copy(id = "user_${id.removePrefix("snd_user_")}", name = cleanName),
                mixSettings = safeMix,
                masterGain = if (kind == SoundPresetKind.SYNTH) null else masterGain?.coerceIn(0f, 1.5f),
                targetLufs = if (kind == SoundPresetKind.SYNTH) null else targetLufs?.coerceIn(-18f, -7f),
                createdAtMs = System.currentTimeMillis(),
                isFactory = false,
            )
        )
        _userPresets.value = (listOf(bundle) + _userPresets.value.filterNot { it.id == bundle.id }).distinctBy { it.id }
        refreshCombined()
        persist()
        return bundle
    }

    fun duplicate(source: SoundPresetBundle, newName: String = "${source.name} Copy"): SoundPresetBundle {
        return saveOrDuplicate(
            name = newName,
            category = source.category,
            kind = source.kind,
            description = source.description,
            synthPreset = source.synthPreset,
            mixSettings = source.mixSettings,
            masterGain = source.masterGain,
            targetLufs = source.targetLufs,
            overwriteId = null,
        )
    }

    fun delete(presetId: String): Boolean {
        if (!presetId.startsWith("snd_user_")) return false
        val before = _userPresets.value.size
        _userPresets.value = _userPresets.value.filterNot { it.id == presetId }
        _favoriteIds.value = _favoriteIds.value - presetId
        val deleted = _userPresets.value.size != before
        if (deleted) {
            refreshCombined()
            persist()
        }
        return deleted
    }

    fun toggleFavorite(presetId: String): Boolean {
        val next = _favoriteIds.value.toMutableSet()
        val added = if (presetId in next) {
            next.remove(presetId)
            false
        } else {
            next.add(presetId)
            true
        }
        _favoriteIds.value = next
        persist()
        return added
    }

    fun exportSingleJson(bundle: SoundPresetBundle): String {
        return catalogAdapter.toJson(
            SoundPresetCatalogJson(
                schemaVersion = 1,
                presets = listOf(bundle.copy(isFactory = false)),
                favoriteIds = emptyList(),
            )
        )
    }

    fun exportAllUserJson(): String {
        return catalogAdapter.toJson(
            SoundPresetCatalogJson(
                schemaVersion = 1,
                presets = _userPresets.value,
                favoriteIds = _favoriteIds.value.sorted(),
            )
        )
    }

    fun formatShareText(bundle: SoundPresetBundle): String {
        val header = buildString {
            appendLine("Melody Lab Studio — Sound Preset")
            appendLine("${bundle.name} [${bundle.kind.labelEn} • ${bundle.category}]")
            if (bundle.description.isNotBlank()) appendLine(bundle.description)
            bundle.synthPreset?.let { s ->
                appendLine("Synth: ${s.waveform.label} | ${s.filterType.label} ${s.filterCutoffHz.toInt()}Hz | ADSR ${s.attackMs}/${s.decayMs}/${(s.sustain * 100).toInt()}%/${s.releaseMs}ms")
            }
            bundle.mixSettings?.let { m ->
                appendLine("DSP FX: Rev ${(m.reverbMix * 100).toInt()}% | Delay ${m.delayDivision} ${(m.delayMix * 100).toInt()}% (fb ${(m.delayFeedback * 100).toInt()}%) | Width ${(m.stereoWidth * 100).toInt()}% | EQ ${m.masterEqLowDb.toInt()}/${m.masterEqMidDb.toInt()}/${m.masterEqHighDb.toInt()} dB")
            }
            appendLine("---")
        }
        return header + exportSingleJson(bundle)
    }

    /**
     * Extracts JSON payload from either raw JSON or shared text containing a `---` header separator.
     */
    fun importFromJsonOrShareText(raw: String): Result<Int> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Le contenu JSON est vide." }
        val jsonCandidate = if (trimmed.contains("---\n") && trimmed.indexOf('{') > trimmed.indexOf("---")) {
            trimmed.substring(trimmed.indexOf('{')).trim()
        } else if (!trimmed.startsWith("{") && trimmed.contains('{')) {
            trimmed.substring(trimmed.indexOf('{')).trim()
        } else {
            trimmed
        }

        // 1. Try catalog format
        val catalogParsed = runCatching { catalogAdapter.fromJson(jsonCandidate) }.getOrNull()
        if (catalogParsed != null && catalogParsed.presets.isNotEmpty()) {
            return@runCatching applyImportedBundles(catalogParsed.presets, catalogParsed.favoriteIds)
        }

        // 2. Try single preset bundle format
        val singleParsed = runCatching { bundleAdapter.fromJson(jsonCandidate) }.getOrNull()
        if (singleParsed != null && singleParsed.name.isNotBlank() && (singleParsed.synthPreset != null || singleParsed.mixSettings != null)) {
            return@runCatching applyImportedBundles(listOf(singleParsed), emptyList())
        }

        // 3. Try legacy synth-only catalog format
        val legacyParsed = runCatching { legacySynthAdapter.fromJson(jsonCandidate) }.getOrNull()
        if (legacyParsed != null && legacyParsed.userPresets.isNotEmpty()) {
            val converted = legacyParsed.userPresets.map { sp ->
                SoundPresetBundle(
                    id = "snd_user_${UUID.randomUUID().toString().take(8)}",
                    name = sp.name,
                    category = SynthPresetLibrary.presetCategory(sp),
                    kind = SoundPresetKind.SYNTH,
                    synthPreset = sp,
                )
            }
            return@runCatching applyImportedBundles(converted, emptyList())
        }

        throw IllegalArgumentException("Format JSON de preset non reconnu.")
    }

    private fun applyImportedBundles(incoming: List<SoundPresetBundle>, favorites: List<String>): Int {
        val existingIds = _userPresets.value.map { it.id }.toSet()
        val existingSignatures = _userPresets.value.map { "${it.name.lowercase()}|${it.kind.name}" }.toSet()

        val additions = incoming.filter { b ->
            b.name.isNotBlank() &&
                (b.synthPreset != null || b.mixSettings != null) &&
                b.id !in existingIds &&
                "${b.name.lowercase()}|${b.kind.name}" !in existingSignatures
        }.map { b ->
            val safeId = if (b.id.startsWith("snd_user_")) b.id else "snd_user_${UUID.randomUUID().toString().take(8)}"
            sanitizeBundle(b.copy(id = safeId, isFactory = false, createdAtMs = System.currentTimeMillis()))
        }

        if (additions.isNotEmpty() || favorites.isNotEmpty()) {
            _userPresets.value = (additions + _userPresets.value).distinctBy { it.id }
            _favoriteIds.value = (_favoriteIds.value + favorites).toSet()
            refreshCombined()
            persist()
        }
        return additions.size
    }

    companion object {
        val categories: List<String> = listOf(
            "Bass", "Lead", "Pad", "Chords", "Club FX", "Space FX", "Warm Tape", "Mastering", "Custom",
        )

        fun sanitizeBundle(bundle: SoundPresetBundle): SoundPresetBundle {
            val safeSynth = bundle.synthPreset?.let { s ->
                s.copy(
                    attackMs = s.attackMs.coerceIn(4, 2000),
                    decayMs = s.decayMs.coerceIn(10, 4000),
                    sustain = s.sustain.coerceIn(0.05f, 1.0f),
                    releaseMs = s.releaseMs.coerceIn(25, 4000),
                    filterCutoffHz = s.filterCutoffHz.coerceIn(80f, 12000f),
                    resonance = s.resonance.coerceIn(0f, 0.86f),
                    detuneCents = s.detuneCents.coerceIn(-100f, 100f),
                    lfoRateHz = s.lfoRateHz.coerceIn(0f, 16f),
                    lfoDepth = s.lfoDepth.coerceIn(0f, 1f),
                    unisonVoices = s.unisonVoices.coerceIn(1, 2),
                    wavetablePos = s.wavetablePos.coerceIn(0f, 1f),
                    fmRatio = s.fmRatio.coerceIn(0.25f, 8.0f),
                    fmIndex = s.fmIndex.coerceIn(0f, 6.0f),
                    modMatrix = s.modMatrix.take(4).map { r ->
                        r.copy(amount = r.amount.coerceIn(-1f, 1f))
                    },
                )
            }
            val safeMix = bundle.mixSettings?.let { m ->
                val safeDiv = when (m.delayDivision.trim().uppercase()) {
                    "1/4", "1/8", "1/8D", "1/16" -> m.delayDivision.trim().uppercase()
                    else -> "1/8D"
                }
                m.copy(
                    stereoWidth = m.stereoWidth.coerceIn(0f, 1.2f),
                    lowCutHz = m.lowCutHz.coerceIn(16f, 250f),
                    reverbMix = m.reverbMix.coerceIn(0f, 0.75f),
                    delayMix = m.delayMix.coerceIn(0f, 0.75f),
                    delayFeedback = m.delayFeedback.coerceIn(0f, 0.80f),
                    delayDivision = safeDiv,
                    masterEqLowDb = m.masterEqLowDb.coerceIn(-12f, 12f),
                    masterEqMidDb = m.masterEqMidDb.coerceIn(-12f, 12f),
                    masterEqHighDb = m.masterEqHighDb.coerceIn(-12f, 12f),
                    sidechainAmount = m.sidechainAmount.coerceIn(0f, 0.9f),
                    chorusDepth = m.chorusDepth.coerceIn(0f, 1f),
                    distortionDrive = m.distortionDrive.coerceIn(0f, 1f),
                    bitcrushDepth = m.bitcrushDepth.coerceIn(0f, 1f),
                    bitcrushDownsample = m.bitcrushDownsample.coerceIn(1, 16),
                    phaserDepth = m.phaserDepth.coerceIn(0f, 1f),
                    phaserRateHz = m.phaserRateHz.coerceIn(0.1f, 6f),
                    tapeWobbleDepth = m.tapeWobbleDepth.coerceIn(0f, 1f),
                )
            }
            return bundle.copy(
                synthPreset = safeSynth,
                mixSettings = safeMix,
                masterGain = bundle.masterGain?.coerceIn(0f, 1.5f),
                targetLufs = bundle.targetLufs?.coerceIn(-18f, -7f),
            )
        }

        val factoryPresets: List<SoundPresetBundle> = listOf(
            SoundPresetBundle(
                id = "snd_factory_club_punch",
                name = "Club Punch Master",
                category = "Club FX",
                kind = SoundPresetKind.DSP_FX,
                description = "Tight sidechain pump, subtle 1/8D bounce, punchy low/high master EQ.",
                mixSettings = MixSettings(
                    stereoWidth = 0.78f,
                    reverbMix = 0.18f,
                    delayMix = 0.16f,
                    delayFeedback = 0.34f,
                    delayDivision = "1/8D",
                    masterEqLowDb = 1.8f,
                    masterEqMidDb = -0.5f,
                    masterEqHighDb = 1.2f,
                    sidechainAmount = 0.58f,
                    chorusDepth = 0.10f,
                    distortionDrive = 0.08f,
                ),
                masterGain = 0.95f,
                targetLufs = -9.5f,
                isFactory = true,
            ),
            SoundPresetBundle(
                id = "snd_factory_dub_space",
                name = "Dub Ping-Pong Space",
                category = "Space FX",
                kind = SoundPresetKind.DSP_FX,
                description = "Wide stereo room with hypnotic BPM-synced 1/8D ping-pong echoes.",
                mixSettings = MixSettings(
                    stereoWidth = 1.05f,
                    reverbMix = 0.46f,
                    delayMix = 0.42f,
                    delayFeedback = 0.56f,
                    delayDivision = "1/8D",
                    masterEqLowDb = -1.0f,
                    masterEqMidDb = 0.5f,
                    masterEqHighDb = 1.8f,
                    sidechainAmount = 0.25f,
                    chorusDepth = 0.26f,
                    distortionDrive = 0.04f,
                ),
                masterGain = 0.90f,
                targetLufs = -12.0f,
                isFactory = true,
            ),
            SoundPresetBundle(
                id = "snd_factory_warm_tape",
                name = "Warm Analog Tape",
                category = "Warm Tape",
                kind = SoundPresetKind.DSP_FX,
                description = "Gentle harmonic saturation, silky top roll-off, lo-fi stereo chorus.",
                mixSettings = MixSettings(
                    stereoWidth = 0.62f,
                    reverbMix = 0.30f,
                    delayMix = 0.14f,
                    delayFeedback = 0.28f,
                    delayDivision = "1/4",
                    masterEqLowDb = 2.2f,
                    masterEqMidDb = 0.8f,
                    masterEqHighDb = -1.8f,
                    sidechainAmount = 0.32f,
                    chorusDepth = 0.34f,
                    distortionDrive = 0.24f,
                ),
                masterGain = 0.90f,
                targetLufs = -12.5f,
                isFactory = true,
            ),
            SoundPresetBundle(
                id = "snd_factory_midnight_sub",
                name = "Midnight Sub & Pump",
                category = "Bass",
                kind = SoundPresetKind.COMBINED,
                description = "Deep analog sine/triangle bass paired with clean club sidechain.",
                synthPreset = SynthPreset(
                    id = "factory_midnight_sub",
                    name = "Midnight Sub",
                    waveform = OscillatorWaveform.TRIANGLE,
                    attackMs = 10,
                    decayMs = 260,
                    sustain = 0.72f,
                    releaseMs = 180,
                    filterCutoffHz = 520f,
                    resonance = 0.24f,
                    detuneCents = 6f,
                    lfoRateHz = 0.5f,
                    lfoDepth = 0.06f,
                    filterType = FilterType.LOW_PASS,
                    unisonVoices = 1,
                ),
                mixSettings = MixSettings(
                    stereoWidth = 0.58f,
                    reverbMix = 0.14f,
                    delayMix = 0.08f,
                    delayFeedback = 0.22f,
                    delayDivision = "1/8",
                    masterEqLowDb = 2.8f,
                    masterEqMidDb = -0.8f,
                    masterEqHighDb = 0.6f,
                    sidechainAmount = 0.62f,
                    chorusDepth = 0.05f,
                    distortionDrive = 0.12f,
                ),
                masterGain = 0.94f,
                targetLufs = -10.5f,
                isFactory = true,
            ),
            SoundPresetBundle(
                id = "snd_factory_aurora_pad",
                name = "Aurora Shimmer Pad",
                category = "Pad",
                kind = SoundPresetKind.COMBINED,
                description = "Lush detuned saw pad wrapped in wide chorus, reverb, and 1/16 air.",
                synthPreset = SynthPreset(
                    id = "factory_aurora_pad",
                    name = "Aurora Pad",
                    waveform = OscillatorWaveform.SAW,
                    attackMs = 340,
                    decayMs = 620,
                    sustain = 0.80f,
                    releaseMs = 950,
                    filterCutoffHz = 1850f,
                    resonance = 0.18f,
                    detuneCents = 16f,
                    lfoRateHz = 0.9f,
                    lfoDepth = 0.24f,
                    filterType = FilterType.LOW_PASS,
                    unisonVoices = 2,
                ),
                mixSettings = MixSettings(
                    stereoWidth = 1.12f,
                    reverbMix = 0.52f,
                    delayMix = 0.28f,
                    delayFeedback = 0.48f,
                    delayDivision = "1/16",
                    masterEqLowDb = -1.2f,
                    masterEqMidDb = 0.6f,
                    masterEqHighDb = 2.4f,
                    sidechainAmount = 0.22f,
                    chorusDepth = 0.42f,
                    distortionDrive = 0.03f,
                ),
                masterGain = 0.88f,
                targetLufs = -13.0f,
                isFactory = true,
            ),
        )
    }
}
