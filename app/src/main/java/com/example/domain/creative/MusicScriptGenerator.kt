package com.example.domain.creative

import com.example.domain.ai.BriefParser
import com.example.domain.ai.PlanSchemaValidator
import com.example.domain.model.MusicProject
import com.example.domain.model.MusicScriptBundle

/**
 * Complete Multi-Format AI Music Script Generator.
 * Clearly distinguishes:
 * - External AI generation prompts (Simple / Detailed / Negative Prompt)
 * - Structured human-readable studio sheet
 * - Validated executable Musical JSON (`PlanSchemaValidator`)
 */
object MusicScriptGenerator {

    val genrePresets = listOf(
        "Deep House",
        "Progressive House",
        "Tech House",
        "UK Garage",
        "Afro House",
        "Melodic Techno",
        "Drum & Bass",
        "Synthwave",
        "Synthpop",
        "Lo-Fi Chill",
        "Jazz Hop",
        "Reggaeton",
        "Ambient",
        "Acoustic Indie",
    )

    fun buildBundle(
        project: MusicProject,
        subGenre: String = "",
        mood: String = "Hypnotic",
        textures: String = "Warm tape saturation, subtle vinyl room air, analog stereo width",
        negativePrompt: String = "harsh clipping, muddy sub frequencies, off-key leads, robotic flat velocities, excessive compression",
        validator: PlanSchemaValidator = PlanSchemaValidator(),
    ): MusicScriptBundle {
        val fullGenre = if (subGenre.isNotBlank()) "${project.genre} ($subGenre)" else project.genre
        val chordsText = project.chords.joinToString(" | ") { it.symbol }
        val arrangeText = project.arrangement.joinToString(" → ") { "${it.label} (${it.bars}b)" }

        val simplePrompt = "$mood $fullGenre track at ${project.bpm} BPM in ${project.rootKey.displayName} ${project.scale.displayName}, " +
            "chords $chordsText, deep analog bass, organic drums, evolving melody."

        val detailedPrompt = buildString {
            appendLine("STYLE: $fullGenre — $mood")
            appendLine("TEMPO & KEY: ${project.bpm} BPM | ${project.rootKey.displayName} ${project.scale.displayName} | Swing ${(project.swing * 100).toInt()}%")
            appendLine("HARMONY: $chordsText")
            appendLine("ARRANGEMENT: $arrangeText")
            appendLine("INSTRUMENTATION:")
            project.tracks.forEach { t ->
                appendLine("  - ${t.name}: ${t.preset.name} (${t.preset.waveform.label}, cutoff ${t.preset.filterCutoffHz.toInt()} Hz)")
            }
            appendLine("TEXTURES & SOUND DESIGN: $textures")
            appendLine("MIX & MASTER: sidechain ${(project.mix.sidechainAmount * 100).toInt()}%, reverb ${(project.mix.reverbMix * 100).toInt()}%, target ${project.mastering.targetLufs} LUFS, ceiling ${project.mastering.limiterCeilingDb} dB")
            appendLine("NEGATIVE PROMPT: $negativePrompt")
        }

        val structuredScript = buildString {
            appendLine("# MELODY LAB STUDIO — STRUCTURED MUSIC SCRIPT v${project.schemaVersion}")
            appendLine("# NOTE: Descriptive prose is for external AI tools; JSON block below is validated for internal DSP.")
            appendLine()
            appendLine("TITLE: ${project.title}")
            appendLine("GENRE: $fullGenre")
            appendLine("TEMPO: ${project.bpm} BPM | SIG: ${project.timeSignatureNumerator}/4")
            appendLine("KEY: ${project.rootKey.displayName} ${project.scale.displayName}")
            appendLine("SEED: ${project.randomSeed}")
            appendLine("SEQUENCER: ${project.sequencerStepCount} steps | Pattern ${project.activePatternSlot.label} | Chain ${project.patternChain.joinToString("-") { it.label }}")
            appendLine()
            appendLine("[HARMONY]")
            appendLine("  Progression: $chordsText")
            appendLine()
            appendLine("[STRUCTURE]")
            project.arrangement.forEachIndexed { idx, s ->
                appendLine("  ${idx + 1}. ${s.label} — ${s.bars} bars — Energy ${(s.energy * 100).toInt()}% — [${s.activeTracks.joinToString(",") { it.shortName }}]")
            }
            appendLine()
            appendLine("[MIXING & MASTERING]")
            appendLine("  Low-Cut: ${project.mix.lowCutHz.toInt()} Hz | Width: ${(project.mix.stereoWidth * 100).toInt()}% | Sidechain: ${(project.mix.sidechainAmount * 100).toInt()}%")
            appendLine("  Reverb: ${(project.mix.reverbMix * 100).toInt()}% | Delay FB: ${(project.mix.delayFeedback * 100).toInt()}% | Chorus: ${(project.mix.chorusDepth * 100).toInt()}%")
            appendLine("  Master Preset: ${project.mastering.presetName} | Target: ${project.mastering.targetLufs} LUFS")
            appendLine()
            appendLine("[NEGATIVE PROMPT]")
            appendLine("  $negativePrompt")
        }

        // Real validated executable JSON (not just prose!)
        val plan = BriefParser.parseToPlan(simplePrompt).copy(
            title = project.title,
            genre = project.genre,
            bpm = project.bpm,
            key = project.rootKey.displayName,
            scale = project.scale.name,
            swing = project.swing,
            chordProgression = project.chords.map { it.symbol },
            arrangementOrder = project.arrangement.map { it.type.name },
            mixSidechain = project.mix.sidechainAmount,
            mixReverb = project.mix.reverbMix,
            masteringTargetLufs = project.mastering.targetLufs,
        )
        val validation = validator.validatePlanObject(plan, "MusicScriptGenerator")

        return MusicScriptBundle(
            simplePrompt = simplePrompt,
            detailedPrompt = detailedPrompt,
            structuredScript = structuredScript,
            musicalJson = validation.rawJsonPreview,
            negativePrompt = negativePrompt,
            genrePreset = fullGenre,
        )
    }
}
