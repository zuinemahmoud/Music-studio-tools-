package com.example.domain.profile

import com.example.domain.model.CoverDesign
import com.example.domain.model.LyricsDocument
import com.example.domain.model.MusicProject
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.music.OfflineSoundPresetStore
import com.example.domain.music.SoundPresetBundle
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.MessageDigest
import java.util.UUID

@JsonClass(generateAdapter = true)
data class ProjectBundlePayload(
    val schemaVersion: Int = 1,
    val format: String = "melody_lab_project_bundle",
    val exportedAtMs: Long = System.currentTimeMillis(),
    val project: MusicProject,
    val customSoundPresets: List<SoundPresetBundle> = emptyList(),
    val lyrics: LyricsDocument? = null,
    val cover: CoverDesign? = null,
    val sha256: String = "",
)

data class ImportedBundleResult(
    val project: MusicProject,
    val importedPresetsCount: Int,
    val checksumValid: Boolean,
    val lyrics: LyricsDocument?,
    val cover: CoverDesign?,
)

/**
 * Exports and imports complete offline Melody Lab Studio song bundles (project + custom presets + metadata)
 * with SHA-256 integrity checking, parameter sanitization, and duplicate-safe ID regeneration on import.
 */
object ProjectBundleManager {
    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(ProjectBundlePayload::class.java).indent("  ")

    private fun computeSha256(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun exportBundleJson(
        project: MusicProject,
        customSoundPresets: List<SoundPresetBundle>,
        lyrics: LyricsDocument? = null,
        cover: CoverDesign? = null,
    ): String {
        val userOnlyPresets = customSoundPresets.filter { !it.isFactory }.map { OfflineSoundPresetStore.sanitizeBundle(it) }
        val basePayload = ProjectBundlePayload(
            schemaVersion = 1,
            exportedAtMs = System.currentTimeMillis(),
            project = project,
            customSoundPresets = userOnlyPresets,
            lyrics = lyrics,
            cover = cover,
            sha256 = "",
        )
        val rawForHash = adapter.toJson(basePayload)
        val hash = computeSha256(rawForHash)
        return adapter.toJson(basePayload.copy(sha256 = hash))
    }

    fun formatShareText(
        project: MusicProject,
        customSoundPresets: List<SoundPresetBundle>,
        lyrics: LyricsDocument? = null,
        cover: CoverDesign? = null,
    ): String {
        val json = exportBundleJson(project, customSoundPresets, lyrics, cover)
        return buildString {
            appendLine("Melody Lab Studio — Project Bundle")
            appendLine("${project.title} • ${project.genre} • ${project.bpm} BPM • ${project.rootKey.displayName} ${project.scale.displayName}")
            appendLine("---")
            append(json)
        }
    }

    fun importBundleJsonOrShareText(raw: String): Result<ImportedBundleResult> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Empty bundle payload." }
        val jsonCandidate = if (trimmed.contains("---\n") && trimmed.indexOf('{') > trimmed.indexOf("---")) {
            trimmed.substring(trimmed.indexOf('{')).trim()
        } else if (!trimmed.startsWith("{") && trimmed.contains('{')) {
            trimmed.substring(trimmed.indexOf('{')).trim()
        } else {
            trimmed
        }

        val parsed = adapter.fromJson(jsonCandidate)
            ?: throw IllegalArgumentException("Unrecognized project bundle JSON.")

        val checksumValid = if (parsed.sha256.isNotBlank()) {
            val expected = computeSha256(adapter.toJson(parsed.copy(sha256 = "")))
            expected.equals(parsed.sha256, ignoreCase = true)
        } else true

        val p = parsed.project
        val safeMix = p.mix.copy(
            stereoWidth = p.mix.stereoWidth.coerceIn(0f, 1.2f),
            reverbMix = p.mix.reverbMix.coerceIn(0f, 0.75f),
            delayMix = p.mix.delayMix.coerceIn(0f, 0.75f),
            delayFeedback = p.mix.delayFeedback.coerceIn(0f, 0.80f),
            masterEqLowDb = p.mix.masterEqLowDb.coerceIn(-12f, 12f),
            masterEqMidDb = p.mix.masterEqMidDb.coerceIn(-12f, 12f),
            masterEqHighDb = p.mix.masterEqHighDb.coerceIn(-12f, 12f),
            sidechainAmount = p.mix.sidechainAmount.coerceIn(0f, 0.9f),
            chorusDepth = p.mix.chorusDepth.coerceIn(0f, 1f),
            distortionDrive = p.mix.distortionDrive.coerceIn(0f, 1f),
            bitcrushDepth = p.mix.bitcrushDepth.coerceIn(0f, 1f),
            bitcrushDownsample = p.mix.bitcrushDownsample.coerceIn(1, 16),
            phaserDepth = p.mix.phaserDepth.coerceIn(0f, 1f),
            phaserRateHz = p.mix.phaserRateHz.coerceIn(0.1f, 6f),
            tapeWobbleDepth = p.mix.tapeWobbleDepth.coerceIn(0f, 1f),
        )

        val clonedProject = ProjectSchemaMigrator.migrateToLatest(
            p.copy(
                id = "proj_${UUID.randomUUID().toString().take(8)}",
                bpm = p.bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM),
                masterGain = p.masterGain.coerceIn(0f, 1.5f),
                mix = safeMix,
                updatedAtMs = System.currentTimeMillis(),
                versionNumber = 1,
            )
        )

        ImportedBundleResult(
            project = clonedProject,
            importedPresetsCount = parsed.customSoundPresets.size,
            checksumValid = checksumValid,
            lyrics = parsed.lyrics,
            cover = parsed.cover,
        )
    }

    fun extractPresetsFromBundleJson(raw: String): List<SoundPresetBundle> = runCatching {
        val trimmed = raw.trim()
        val jsonCandidate = if (trimmed.contains("---\n") && trimmed.indexOf('{') > trimmed.indexOf("---")) {
            trimmed.substring(trimmed.indexOf('{')).trim()
        } else if (!trimmed.startsWith("{") && trimmed.contains('{')) {
            trimmed.substring(trimmed.indexOf('{')).trim()
        } else {
            trimmed
        }
        adapter.fromJson(jsonCandidate)?.customSoundPresets.orEmpty().map { OfflineSoundPresetStore.sanitizeBundle(it) }
    }.getOrDefault(emptyList())
}
