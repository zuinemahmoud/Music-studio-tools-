package com.example.domain.music

import com.example.domain.model.MusicProject
import com.example.domain.model.MusicalScale
import com.example.domain.model.NoteEvent
import com.example.domain.model.PatternSlot
import com.example.domain.model.TrackType
import kotlin.random.Random

enum class VariantDirection(val label: String, val summary: String) {
    MORE_MELODIC("More Melodic", "Adds expressive melodic motifs & counter-notes in scale"),
    MORE_RHYTHMIC("More Rhythmic", "Increases syncopation, hats & groove variation"),
    MORE_ATMOSPHERIC("More Atmospheric", "Softer pads, deeper reverb & wider chorus space"),
    MORE_ENERGETIC("More Energetic", "Raises BPM slightly, brightens leads & adds punch"),
    MINIMALIST("Minimalist", "Strips dense layers into clean hypnotic space"),
    DARK_HARMONY("Dark Harmony", "Shifts mood toward Phrygian/Minor tensions"),
    WARM_HARMONY("Warm Harmony", "Shifts toward Dorian/Major warm extended chords"),
    FRESH_VARIATION("Fresh Variation", "Generates a brand-new balanced creative take"),
}

data class CompositionProposal(
    val id: String,
    val direction: VariantDirection,
    val title: String,
    val rationale: String,
    val bpm: Int,
    val keyLabel: String,
    val chordSummary: String,
    val lockedPreservedCount: Int,
    val project: MusicProject,
)

/**
 * Generates multiple playable, harmonically coherent composition proposals from
 * any existing [MusicProject], strictly preserving every locked track and locked drum row.
 */
object CompositionVariantGenerator {

    fun generateProposal(
        base: MusicProject,
        direction: VariantDirection,
        seed: Long = System.currentTimeMillis(),
    ): CompositionProposal {
        val rng = Random(seed)
        val lockedCount = base.tracks.count { it.locked }
        val stepCount = base.sequencerStepCount.coerceIn(16, 64)

        val targetScale = when (direction) {
            VariantDirection.DARK_HARMONY -> if (rng.nextBoolean()) MusicalScale.PHRYGIAN else MusicalScale.HARMONIC_MINOR
            VariantDirection.WARM_HARMONY -> if (rng.nextBoolean()) MusicalScale.DORIAN else MusicalScale.MAJOR
            else -> base.scale
        }
        val targetBpm = when (direction) {
            VariantDirection.MORE_ENERGETIC -> (base.bpm + 6).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
            VariantDirection.MORE_ATMOSPHERIC -> (base.bpm - 6).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
            VariantDirection.MINIMALIST -> (base.bpm - 2).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
            else -> base.bpm
        }
        val targetMix = when (direction) {
            VariantDirection.MORE_ATMOSPHERIC -> base.mix.copy(
                reverbMix = (base.mix.reverbMix + 0.20f).coerceIn(0.15f, 0.72f),
                chorusDepth = (base.mix.chorusDepth + 0.25f).coerceIn(0.2f, 0.85f),
                sidechainAmount = (base.mix.sidechainAmount - 0.1f).coerceIn(0.1f, 0.85f),
            )
            VariantDirection.MORE_ENERGETIC -> base.mix.copy(
                sidechainAmount = (base.mix.sidechainAmount + 0.18f).coerceIn(0.25f, 0.88f),
                distortionDrive = (base.mix.distortionDrive + 0.10f).coerceIn(0.05f, 0.5f),
            )
            VariantDirection.MINIMALIST -> base.mix.copy(
                reverbMix = 0.22f,
                chorusDepth = 0.10f,
                distortionDrive = 0.02f,
            )
            else -> base.mix
        }

        val scaleNotesOct4 = MusicTheory.scaleNotes(base.rootKey, targetScale, 4)
        val scaleNotesOct2 = MusicTheory.scaleNotes(base.rootKey, targetScale, 2)
        val newChords = if (direction == VariantDirection.DARK_HARMONY || direction == VariantDirection.WARM_HARMONY || direction == VariantDirection.FRESH_VARIATION) {
            val degs = MusicTheory.progressionDegreesForGenre(base.genre, targetScale)
                .let { if (direction == VariantDirection.FRESH_VARIATION) it.shuffled(rng) else it }
            MusicTheory.buildChordEvents(base.rootKey, targetScale, degs, barsPerChord = 2)
        } else base.chords

        val updatedTracks = base.tracks.map { track ->
            if (track.locked || track.type.isPercussive) return@map track
            when (track.type) {
                TrackType.MAIN_MELODY -> {
                    val density = when (direction) {
                        VariantDirection.MORE_MELODIC -> 0.78
                        VariantDirection.MINIMALIST -> 0.30
                        VariantDirection.MORE_ATMOSPHERIC -> 0.42
                        VariantDirection.MORE_ENERGETIC -> 0.68
                        else -> 0.54
                    }
                    val notes = buildList {
                        var step = 0
                        while (step < stepCount) {
                            if (rng.nextDouble() < density) {
                                val pitch = scaleNotesOct4[rng.nextInt(scaleNotesOct4.size)]
                                val dur = if (direction == VariantDirection.MORE_ATMOSPHERIC) rng.nextInt(3, 6) else rng.nextInt(1, 4)
                                add(
                                    NoteEvent(
                                        midiNote = MusicTheory.quantizeToScale(pitch, base.rootKey, targetScale),
                                        startStep = step,
                                        durationSteps = dur.coerceAtMost(stepCount - step),
                                        velocity = (0.65f + rng.nextFloat() * 0.3f).coerceIn(0.4f, 0.98f),
                                    )
                                )
                                step += dur.coerceAtLeast(1)
                            } else {
                                step += 1
                            }
                        }
                    }
                    val cutoff = when (direction) {
                        VariantDirection.MORE_ENERGETIC -> (track.preset.filterCutoffHz + 1200f).coerceAtMost(7500f)
                        VariantDirection.MORE_ATMOSPHERIC -> (track.preset.filterCutoffHz - 600f).coerceAtLeast(500f)
                        else -> track.preset.filterCutoffHz
                    }
                    track.copy(notes = notes, preset = track.preset.copy(filterCutoffHz = cutoff))
                }
                TrackType.MAIN_BASS, TrackType.SUB_BASS -> {
                    if (direction == VariantDirection.MORE_MELODIC || direction == VariantDirection.MORE_ATMOSPHERIC) {
                        track.copy(notes = track.notes.map { n ->
                            n.copy(midiNote = MusicTheory.quantizeToScale(n.midiNote, base.rootKey, targetScale))
                        })
                    } else {
                        val density = if (direction == VariantDirection.MINIMALIST) 0.25 else 0.5
                        val bassNotes = buildList {
                            var s = 0
                            while (s < stepCount) {
                                if (s % 4 == 0 || rng.nextDouble() < density * 0.5) {
                                    val degreeIdx = (s / 8) % scaleNotesOct2.size
                                    add(
                                        NoteEvent(
                                            midiNote = scaleNotesOct2[degreeIdx],
                                            startStep = s,
                                            durationSteps = if (direction == VariantDirection.MINIMALIST) 3 else 2,
                                            velocity = if (s % 4 == 0) 0.92f else 0.72f,
                                        )
                                    )
                                }
                                s += 2
                            }
                        }
                        track.copy(notes = bassNotes)
                    }
                }
                TrackType.ARPEGGIATOR -> {
                    if (direction == VariantDirection.MINIMALIST) track.copy(muted = true)
                    else {
                        val arpNotes = (0 until stepCount step 2).mapIndexed { i, step ->
                            val chord = newChords[i % newChords.size]
                            val p = chord.midiNotes[i % chord.midiNotes.size] + 12
                            NoteEvent(
                                midiNote = MusicTheory.quantizeToScale(p, base.rootKey, targetScale),
                                startStep = step,
                                durationSteps = 1,
                                velocity = (0.58f + (i % 4) * 0.08f).coerceAtMost(0.9f),
                            )
                        }
                        track.copy(muted = false, notes = arpNotes)
                    }
                }
                else -> track.copy(
                    notes = track.notes.map { n ->
                        n.copy(midiNote = MusicTheory.quantizeToScale(n.midiNote, base.rootKey, targetScale))
                    }
                )
            }
        }

        val drumsTrackLocked = base.tracks.firstOrNull { it.type == TrackType.DRUMS }?.locked == true
        val updatedBanks = if (!drumsTrackLocked && (direction == VariantDirection.MORE_RHYTHMIC || direction == VariantDirection.FRESH_VARIATION || direction == VariantDirection.MORE_ENERGETIC)) {
            val preset = when (direction) {
                VariantDirection.MORE_RHYTHMIC -> listOf("UK Garage 2-Step", "Breakbeat", "Afro House").random(rng)
                VariantDirection.MORE_ENERGETIC -> listOf("Melodic Techno", "Tech House", "House Classic").random(rng)
                else -> SequencerEngine.groovePresetNames.random(rng)
            }
            val newBank = SequencerEngine.buildPresetBank(preset, base.activePatternSlot, stepCount)
            base.patternBanks.map { existing ->
                if (existing.slot == base.activePatternSlot) {
                    existing.copy(
                        rows = existing.rows.map { row ->
                            if (row.locked) row else newBank.rows.firstOrNull { it.voice == row.voice } ?: row
                        }
                    )
                } else existing
            }
        } else base.patternBanks

        val candidate = MusicTheory.quantizeProjectToScale(
            base.copy(
                bpm = targetBpm,
                scale = targetScale,
                chords = newChords,
                mix = targetMix,
                tracks = updatedTracks,
                patternBanks = updatedBanks,
                randomSeed = seed,
                updatedAtMs = System.currentTimeMillis(),
            )
        )

        return CompositionProposal(
            id = "prop_${direction.name}_${seed % 10000}",
            direction = direction,
            title = direction.label,
            rationale = "${direction.summary}. ${if (lockedCount > 0) "Preserved $lockedCount locked track(s)." else "All unlocked tracks evolved."}",
            bpm = candidate.bpm,
            keyLabel = "${candidate.rootKey.displayName} ${candidate.scale.displayName}",
            chordSummary = candidate.chords.joinToString(" → ") { it.symbol },
            lockedPreservedCount = lockedCount,
            project = candidate,
        )
    }

    fun generateBatch(base: MusicProject, seed: Long = System.currentTimeMillis()): List<CompositionProposal> {
        return listOf(
            VariantDirection.MORE_MELODIC,
            VariantDirection.MORE_RHYTHMIC,
            VariantDirection.MORE_ATMOSPHERIC,
            VariantDirection.MORE_ENERGETIC,
            VariantDirection.DARK_HARMONY,
            VariantDirection.MINIMALIST,
        ).mapIndexed { idx, dir ->
            generateProposal(base, dir, seed + idx * 131L)
        }
    }
}
