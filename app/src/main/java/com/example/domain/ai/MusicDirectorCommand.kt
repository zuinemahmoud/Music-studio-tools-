package com.example.domain.ai

import com.example.domain.model.MusicProjectPlan

/**
 * Typed, allowlisted commands connecting the AI Music Director orchestration layer
 * to internal DSP synthesis, sequencer, mixer, mastering, and script modules.
 */
sealed interface MusicDirectorCommand {
    val commandId: String
    val moduleName: String

    data class SetTempo(val bpm: Int, val swing: Float) : MusicDirectorCommand {
        override val commandId = "SET_TEMPO"
        override val moduleName = "Transport & Clock"
    }

    data class SetKeyScale(val key: String, val scale: String) : MusicDirectorCommand {
        override val commandId = "SET_KEY_SCALE"
        override val moduleName = "Harmony Engine"
    }

    data class UpdateChords(val progression: List<String>) : MusicDirectorCommand {
        override val commandId = "UPDATE_CHORDS"
        override val moduleName = "Harmony Generator"
    }

    data class ReplaceDrumPattern(
        val kick: List<Int>,
        val snare: List<Int>,
        val hiHat: List<Int>,
        val perc: List<Int>,
    ) : MusicDirectorCommand {
        override val commandId = "REPLACE_DRUM_PATTERN"
        override val moduleName = "Drum Machine"
    }

    data class ReplaceTrackNotes(val activeTracks: List<String>, val bassDensity: Float, val melodyDensity: Float) : MusicDirectorCommand {
        override val commandId = "REPLACE_TRACK_NOTES"
        override val moduleName = "Melody & Bassline Generator"
    }

    data class ApplySynthPresets(val assignments: Map<String, String>) : MusicDirectorCommand {
        override val commandId = "APPLY_SYNTH_PRESET"
        override val moduleName = "Synth Preset Library"
    }

    data class SetArrangement(val sectionOrder: List<String>, val targetDurationSec: Int = 0) : MusicDirectorCommand {
        override val commandId = "SET_ARRANGEMENT"
        override val moduleName = "Arrangement Studio"
    }

    data class ApplyMix(val sidechain: Float, val reverb: Float, val stereoWidth: Float = 0.65f) : MusicDirectorCommand {
        override val commandId = "APPLY_MIX"
        override val moduleName = "Mixing Console"
    }

    data class ApplyMastering(val targetLufs: Float, val presetName: String = "Club Transparent") : MusicDirectorCommand {
        override val commandId = "APPLY_MASTERING"
        override val moduleName = "Mastering Chain"
    }

    data object GenerateScript : MusicDirectorCommand {
        override val commandId = "GENERATE_SCRIPT"
        override val moduleName = "Music Script Generator"
    }

    data object SaveSnapshot : MusicDirectorCommand {
        override val commandId = "SAVE_SNAPSHOT"
        override val moduleName = "Version History"
    }

    companion object {
        fun compileFromValidatedPlan(plan: MusicProjectPlan): List<MusicDirectorCommand> {
            val base = mutableListOf<MusicDirectorCommand>(
                SetTempo(plan.bpm, plan.swing),
                SetKeyScale(plan.key, plan.scale),
                UpdateChords(plan.chordProgression),
                ReplaceDrumPattern(plan.drumPatternKick, plan.drumPatternSnare, plan.drumPatternHiHat, plan.drumPatternPerc),
                ReplaceTrackNotes(plan.activeTracks, plan.bassDensity, plan.melodyDensity),
                SetArrangement(plan.arrangementOrder, plan.targetDurationSec),
                ApplyMix(plan.mixSidechain, plan.mixReverb, plan.stereoWidth),
                ApplyMastering(plan.masteringTargetLufs, plan.masteringPreset),
                GenerateScript,
                SaveSnapshot,
            )
            if (plan.presetAssignments.isNotEmpty()) {
                base.add(ApplySynthPresets(plan.presetAssignments))
            }
            return base
        }
    }
}
