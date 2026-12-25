package com.example.domain.ai

import com.example.domain.model.MusicProject
import com.example.domain.model.MusicProjectPlan
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.PlanValidationReport
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

/**
 * Zero-trust Schema Validation Engine for the AI Music Director.
 *
 * Every plan emitted by a local small LLM, optional cloud Gemini AI, or imported script
 * MUST pass through this validator before executing on Melody Lab Studio's DSP,
 * piano roll, drum machine, mixer, or arrangement engines.
 *
 * Security invariants:
 * - Rejects arbitrary code execution signatures / injection tokens.
 * - Rejects unsupported schema versions.
 * - Validates & sanitizes BPM, Key, Scale, Chords, Drum Steps, Tracks, Arrangement, Mix & Master ranges.
 * - Filters commands strictly against [ALLOWED_COMMANDS].
 */
class PlanSchemaValidator(
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    private val planAdapter = moshi.adapter(MusicProjectPlan::class.java)

    companion object {
        val ALLOWED_COMMANDS: Set<String> = setOf(
            "SET_TEMPO",
            "SET_KEY_SCALE",
            "UPDATE_CHORDS",
            "REPLACE_TRACK_NOTES",
            "REPLACE_DRUM_PATTERN",
            "APPLY_SYNTH_PRESET",
            "SET_ARRANGEMENT",
            "APPLY_MIX",
            "APPLY_MASTERING",
            "GENERATE_SCRIPT",
            "SAVE_SNAPSHOT",
        )

        private val FORBIDDEN_CODE_PATTERNS = listOf(
            Regex("""\beval\s*\(""", RegexOption.IGNORE_CASE),
            Regex("""\bexec\s*\(""", RegexOption.IGNORE_CASE),
            Regex("""runtime\.getruntime""", RegexOption.IGNORE_CASE),
            Regex("""processbuilder""", RegexOption.IGNORE_CASE),
            Regex("""<script\b""", RegexOption.IGNORE_CASE),
            Regex("""javascript:""", RegexOption.IGNORE_CASE),
            Regex("""\brm\s+-rf\b""", RegexOption.IGNORE_CASE),
            Regex("""\bsystem\s*\(""", RegexOption.IGNORE_CASE),
        )

        private val CHORD_TOKEN_REGEX = Regex("""^[A-G][#b]?(m|maj|min|dim|aug|sus|add)?(2|4|6|7|9|11|13|mMaj7|maj7|m7|dim7)?(/[A-G][#b]?)?$""")

        private const val MAX_JSON_BYTES = 32_000
        private const val MAX_CHORDS = 8
        private const val MAX_ARRANGEMENT_SECTIONS = 12
    }

    fun validateJson(rawJson: String, source: String): PlanValidationReport {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return PlanValidationReport(
                isValid = false,
                schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
                source = source,
                rawJsonPreview = "",
                executedCommands = emptyList(),
                warnings = emptyList(),
                errors = listOf("Empty plan payload received from $source."),
            )
        }
        if (trimmed.toByteArray().size > MAX_JSON_BYTES) {
            return PlanValidationReport(
                isValid = false,
                schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
                source = source,
                rawJsonPreview = trimmed.take(240),
                executedCommands = emptyList(),
                warnings = emptyList(),
                errors = listOf("Payload exceeds ${MAX_JSON_BYTES} byte security limit."),
            )
        }

        // Security scan: block arbitrary code / script injection attempts
        val matchedPattern = FORBIDDEN_CODE_PATTERNS.firstOrNull { it.containsMatchIn(trimmed) }
        if (matchedPattern != null) {
            return PlanValidationReport(
                isValid = false,
                schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
                source = source,
                rawJsonPreview = trimmed.take(240),
                executedCommands = emptyList(),
                warnings = emptyList(),
                errors = listOf("Blocked unsafe instruction payload matching forbidden execution pattern."),
            )
        }

        val parsedPlan = try {
            planAdapter.fromJson(trimmed)
        } catch (e: Exception) {
            errors.add("Malformed JSON schema: ${e.localizedMessage ?: "parse error"}")
            null
        }

        if (parsedPlan == null) {
            return PlanValidationReport(
                isValid = false,
                schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
                source = source,
                rawJsonPreview = trimmed.take(400),
                executedCommands = emptyList(),
                warnings = warnings,
                errors = errors.ifEmpty { listOf("Plan deserialized to null.") },
            )
        }

        return validatePlanObject(parsedPlan, source, trimmed)
    }

    fun validatePlanObject(
        plan: MusicProjectPlan,
        source: String,
        rawJsonOverride: String? = null,
    ): PlanValidationReport {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()

        val jsonText = rawJsonOverride ?: runCatching { planAdapter.toJson(plan) }.getOrDefault("{}")

        // Double-check string fields against code injection
        val serializedCheck = jsonText
        if (FORBIDDEN_CODE_PATTERNS.any { it.containsMatchIn(serializedCheck) }) {
            return PlanValidationReport(
                isValid = false,
                schemaVersion = plan.schemaVersion,
                source = source,
                rawJsonPreview = jsonText.take(240),
                executedCommands = emptyList(),
                warnings = emptyList(),
                errors = listOf("Rejected plan containing unsafe executable token."),
            )
        }

        if (plan.schemaVersion !in 1..MusicProject.CURRENT_SCHEMA_VERSION) {
            errors.add("Unsupported schemaVersion=${plan.schemaVersion}; expected 1..${MusicProject.CURRENT_SCHEMA_VERSION}.")
        }

        val safeTitle = plan.title.trim().take(48).ifBlank {
            warnings.add("Blank title replaced with 'AI Studio Sketch'.")
            "AI Studio Sketch"
        }
        val safeGenre = plan.genre.trim().take(32).ifBlank {
            warnings.add("Blank genre defaulted to 'Electronic'.")
            "Electronic"
        }

        val safeBpm = when {
            plan.bpm < MusicProject.MIN_BPM -> {
                warnings.add("BPM ${plan.bpm} below minimum; clamped to ${MusicProject.MIN_BPM}.")
                MusicProject.MIN_BPM
            }
            plan.bpm > MusicProject.MAX_BPM -> {
                warnings.add("BPM ${plan.bpm} above maximum; clamped to ${MusicProject.MAX_BPM}.")
                MusicProject.MAX_BPM
            }
            else -> plan.bpm
        }

        val parsedKey = MusicalKey.parse(plan.key)
        val safeKey = if (parsedKey != null) {
            parsedKey.displayName
        } else {
            warnings.add("Unknown key '${plan.key}'; defaulted to F#.")
            MusicalKey.F_SHARP.displayName
        }

        val parsedScale = MusicalScale.parse(plan.scale)
        val safeScale = if (parsedScale != null) {
            parsedScale.name
        } else {
            warnings.add("Unknown scale '${plan.scale}'; defaulted to MINOR.")
            MusicalScale.MINOR.name
        }

        val validChords = plan.chordProgression
            .map { it.trim() }
            .filter { token ->
                val ok = CHORD_TOKEN_REGEX.matches(token)
                if (!ok) warnings.add("Ignored invalid chord symbol '$token'.")
                ok
            }
            .take(MAX_CHORDS)
            .ifEmpty {
                errors.add("At least one valid chord symbol is required in chordProgression.")
                emptyList()
            }

        val validTracks = plan.activeTracks
            .mapNotNull { raw ->
                val parsed = TrackType.parse(raw)
                if (parsed == null) warnings.add("Ignored unknown track type '$raw'.")
                parsed?.name
            }
            .distinct()
            .ifEmpty {
                warnings.add("No valid activeTracks provided; enabling full studio rack.")
                TrackType.entries.map { it.name }
            }

        fun sanitizeSteps(name: String, raw: List<Int>, fallback: List<Int>): List<Int> {
            val cleaned = raw.filter { it in 0..15 }.distinct().sorted()
            if (cleaned.size != raw.distinct().size) {
                warnings.add("$name contained out-of-range steps outside 0..15; filtered.")
            }
            return cleaned.ifEmpty { fallback }
        }

        val kick = sanitizeSteps("drumPatternKick", plan.drumPatternKick, listOf(0, 4, 8, 12))
        val snare = sanitizeSteps("drumPatternSnare", plan.drumPatternSnare, listOf(4, 12))
        val hihat = sanitizeSteps("drumPatternHiHat", plan.drumPatternHiHat, listOf(2, 6, 10, 14))
        val perc = sanitizeSteps("drumPatternPerc", plan.drumPatternPerc, listOf(3, 7, 11, 15))

        val validArrangement = plan.arrangementOrder
            .mapNotNull { raw ->
                val norm = raw.trim().uppercase().replace(" ", "_").replace("-", "_")
                val parsed = runCatching { SectionType.valueOf(norm) }.getOrNull()
                if (parsed == null) warnings.add("Ignored unknown arrangement section '$raw'.")
                parsed?.name
            }
            .take(MAX_ARRANGEMENT_SECTIONS)
            .ifEmpty {
                warnings.add("Arrangement empty; applied standard 8-section structure.")
                SectionType.entries.map { it.name }
            }

        val filteredCommands = (if (plan.allowedCommands.isEmpty()) ALLOWED_COMMANDS.toList() else plan.allowedCommands)
            .map { it.trim().uppercase() }
            .filter { cmd ->
                val allowed = cmd in ALLOWED_COMMANDS
                if (!allowed) warnings.add("Blocked non-allowlisted command '$cmd'.")
                allowed
            }
            .distinct()

        val validPresetIds = (com.example.domain.music.SynthPresetLibrary.allPresets +
            com.example.domain.music.AlgorithmicMusicEngine.factoryPresets)
            .map { it.id }
            .toSet()

        val validPresetAssignments = plan.presetAssignments.entries
            .mapNotNull { (rawTrack, rawPreset) ->
                val track = TrackType.parse(rawTrack)
                val presetId = rawPreset.trim()
                when {
                    track == null -> {
                        warnings.add("Ignored preset assignment for unknown track '$rawTrack'.")
                        null
                    }
                    presetId !in validPresetIds -> {
                        warnings.add("Ignored unknown preset ID '$presetId' for ${track.name}.")
                        null
                    }
                    else -> track.name to presetId
                }
            }
            .toMap()

        val safeDurationSec = if (plan.targetDurationSec <= 0) 0 else plan.targetDurationSec.coerceIn(24, 480)
        val safeMasteringPreset = plan.masteringPreset.trim().take(36).ifBlank { "Club Transparent" }
        val safeQuickActions = plan.suggestedQuickActions.map { it.trim().take(60) }.filter { it.isNotBlank() }.take(6)
        val safeIdeas = plan.creativeIdeas.map { it.trim().take(120) }.filter { it.isNotBlank() }.take(6)

        val sanitized = plan.copy(
            schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
            title = safeTitle,
            genre = safeGenre,
            bpm = safeBpm,
            key = safeKey,
            scale = safeScale,
            swing = plan.swing.coerceIn(0f, 0.45f),
            chordProgression = validChords,
            activeTracks = validTracks,
            drumPatternKick = kick,
            drumPatternSnare = snare,
            drumPatternHiHat = hihat,
            drumPatternPerc = perc,
            bassDensity = plan.bassDensity.coerceIn(0.1f, 1.0f),
            melodyDensity = plan.melodyDensity.coerceIn(0.1f, 1.0f),
            arrangementOrder = validArrangement,
            mixSidechain = plan.mixSidechain.coerceIn(0f, 0.9f),
            mixReverb = plan.mixReverb.coerceIn(0.05f, 0.75f),
            masteringTargetLufs = plan.masteringTargetLufs.coerceIn(-18f, -7f),
            allowedCommands = filteredCommands,
            targetDurationSec = safeDurationSec,
            presetAssignments = validPresetAssignments,
            stereoWidth = plan.stereoWidth.coerceIn(0.25f, 0.98f),
            masteringPreset = safeMasteringPreset,
            suggestedQuickActions = safeQuickActions,
            creativeIdeas = safeIdeas,
        )

        return PlanValidationReport(
            isValid = errors.isEmpty(),
            schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
            source = source,
            rawJsonPreview = serializePlan(sanitized),
            executedCommands = filteredCommands,
            warnings = warnings,
            errors = errors,
            sanitizedPlan = if (errors.isEmpty()) sanitized else null,
        )
    }

    fun serializePlan(plan: MusicProjectPlan): String {
        return runCatching { planAdapter.indent("  ").toJson(plan) }.getOrDefault("{}")
    }
}
