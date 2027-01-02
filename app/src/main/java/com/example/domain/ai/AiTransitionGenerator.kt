package com.example.domain.ai

import com.example.domain.model.DrumPatternBank
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.MusicProject
import com.example.domain.model.NoteEvent
import com.example.domain.model.PatternSlot
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import com.example.domain.music.SequencerEngine

data class TransitionGenerationResult(
    val updatedProject: MusicProject,
    val transitionsCount: Int,
)

/**
 * Generates non-destructive FX risers, cutoff filter sweeps, and end-of-bar drum fills
 * between arrangement sections while strictly preserving locked tracks and drum rows.
 */
object AiTransitionGenerator {

    fun generateTransitionsAndFills(project: MusicProject): TransitionGenerationResult {
        val stepCount = project.sequencerStepCount.coerceIn(16, 64)
        val scaleHigh = MusicTheory.scaleNotes(project.rootKey, project.scale, 5).ifEmpty { listOf(72, 74, 76, 79, 81) }
        var transitionCount = 0

        val updatedArrangement = project.arrangement.mapIndexed { idx, sec ->
            val nextSec = project.arrangement.getOrNull(idx + 1)
            val needsSweep = sec.type == SectionType.BUILD_UP ||
                sec.type == SectionType.INTRO ||
                sec.type == SectionType.BREAKDOWN ||
                (nextSec != null && (nextSec.type == SectionType.DROP || nextSec.type == SectionType.SECOND_DROP))
            if (needsSweep) {
                transitionCount++
                sec.copy(filterSweep = true)
            } else {
                sec
            }
        }

        val riserAutomation = List(16) { i -> (0.28f + (i / 15f) * 1.65f) }
        val updatedTracks = project.tracks.map { track ->
            if (track.locked || track.type != TrackType.FX) {
                track
            } else {
                val riserNotes = listOf(
                    NoteEvent(
                        midiNote = scaleHigh.first().coerceIn(60, 96),
                        startStep = (stepCount - 8).coerceAtLeast(0),
                        durationSteps = 8.coerceAtMost(stepCount),
                        velocity = 0.78f,
                    ),
                    NoteEvent(
                        midiNote = (scaleHigh.last()).coerceIn(60, 96),
                        startStep = (stepCount - 4).coerceAtLeast(0),
                        durationSteps = 4.coerceAtMost(stepCount),
                        velocity = 0.90f,
                    ),
                )
                track.copy(
                    notes = riserNotes,
                    cutoffAutomation = riserAutomation,
                    muted = false,
                )
            }
        }

        val targetSlot = PatternSlot.B
        val existingBankB = project.patternBanks.firstOrNull { it.slot == targetSlot }
            ?: SequencerEngine.buildPresetBank(project.genre, targetSlot, stepCount)

        val filledRows = existingBankB.rows.map { row ->
            if (row.locked) row
            else when (row.voice) {
                DrumVoice.SNARE -> {
                    val details = row.normalizedDetails(stepCount).toMutableList()
                    val startFill = (stepCount - 4).coerceAtLeast(0)
                    for (s in startFill until stepCount) {
                        val frac = (s - startFill + 1) / 4f
                        details[s] = DrumStepDetail(
                            active = true,
                            velocity = (0.55f + frac * 0.42f).coerceIn(0.4f, 1f),
                            accent = s == stepCount - 1,
                            ratchet = if (s == stepCount - 1) 2 else 1,
                        )
                    }
                    row.copy(
                        steps = details.map { it.active },
                        accentVelocity = details.map { it.velocity },
                        stepDetails = details,
                    )
                }
                DrumVoice.TOM -> {
                    val details = row.normalizedDetails(stepCount).toMutableList()
                    val s2 = (stepCount - 2).coerceAtLeast(0)
                    if (s2 in details.indices) {
                        details[s2] = DrumStepDetail(active = true, velocity = 0.85f)
                    }
                    row.copy(
                        steps = details.map { it.active },
                        accentVelocity = details.map { it.velocity },
                        stepDetails = details,
                    )
                }
                DrumVoice.CRASH -> {
                    val details = row.normalizedDetails(stepCount).toMutableList()
                    if (details.isNotEmpty()) {
                        details[0] = DrumStepDetail(active = true, velocity = 0.92f, accent = true)
                    }
                    row.copy(
                        steps = details.map { it.active },
                        accentVelocity = details.map { it.velocity },
                        stepDetails = details,
                    )
                }
                else -> row
            }
        }
        val nextBankB = DrumPatternBank(slot = targetSlot, stepCount = stepCount, rows = filledRows)
        val nextBanks = (project.patternBanks.filterNot { it.slot == targetSlot } + nextBankB).sortedBy { it.slot.ordinal }

        val updated = project.copy(
            arrangement = updatedArrangement,
            tracks = updatedTracks,
            patternBanks = nextBanks,
        )
        return TransitionGenerationResult(
            updatedProject = updated,
            transitionsCount = transitionCount.coerceAtLeast(1),
        )
    }
}
