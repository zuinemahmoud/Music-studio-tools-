package com.example.domain.music

import com.example.domain.model.ArrangementSection
import com.example.domain.model.ChordEvent
import com.example.domain.model.DrumPatternRow
import com.example.domain.model.DrumVoice
import com.example.domain.model.MasteringSettings
import com.example.domain.model.MixSettings
import com.example.domain.model.MusicProject
import com.example.domain.model.MusicProjectPlan
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.NoteEvent
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.SectionType
import com.example.domain.model.SynthPreset
import com.example.domain.model.TrackModel
import com.example.domain.model.TrackType
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Deterministic, offline-first algorithmic music engine.
 * Works with zero external network or LLM installed, and also serves as the
 * real execution backend for validated [MusicProjectPlan] payloads from the AI Music Director.
 */
object AlgorithmicMusicEngine {

    val factoryPresets: List<SynthPreset> = listOf(
        SynthPreset("sub_warm", "Deep Sub Sine", OscillatorWaveform.SINE, 12, 160, 0.85f, 180, 190f, 0.1f),
        SynthPreset("bass_acid", "Analog Moog Bass", OscillatorWaveform.SAW, 8, 220, 0.52f, 140, 620f, 0.42f, 4f),
        SynthPreset("bass_fm", "Sub Punch Bass", OscillatorWaveform.TRIANGLE, 6, 180, 0.6f, 120, 480f, 0.25f),
        SynthPreset("chord_rhodes", "Warm Electric Keys", OscillatorWaveform.TRIANGLE, 24, 420, 0.62f, 380, 1800f, 0.18f, 3f),
        SynthPreset("chord_stab", "Deep House Stab", OscillatorWaveform.SAW, 10, 190, 0.35f, 210, 1300f, 0.36f, 8f),
        SynthPreset("lead_analog", "Hypnotic Analog Lead", OscillatorWaveform.SAW, 18, 260, 0.58f, 290, 2600f, 0.3f, 6f),
        SynthPreset("lead_pluck", "Velvet Pluck", OscillatorWaveform.TRIANGLE, 5, 160, 0.2f, 180, 3200f, 0.22f),
        SynthPreset("arp_glass", "Crystal Pulse Arp", OscillatorWaveform.SQUARE, 6, 140, 0.28f, 140, 2400f, 0.34f),
        SynthPreset("pad_cosmos", "Analog Tape Pad", OscillatorWaveform.SINE, 420, 700, 0.78f, 950, 1250f, 0.14f, 10f),
        SynthPreset("fx_sweep", "Air Shimmer FX", OscillatorWaveform.TRIANGLE, 250, 500, 0.45f, 800, 4200f, 0.4f, 12f),
        SynthPreset("drm_kit", "Organic House Kit", OscillatorWaveform.SINE, 2, 110, 0.0f, 90, 6000f, 0.1f),
        SynthPreset("perc_wood", "Organic Perc Loop", OscillatorWaveform.TRIANGLE, 4, 90, 0.0f, 70, 3400f, 0.15f),
    )

    fun presetFor(type: TrackType, rng: Random): SynthPreset {
        val candidates = when (type) {
            TrackType.DRUMS -> factoryPresets.filter { it.id == "drm_kit" }
            TrackType.PERCUSSIONS -> factoryPresets.filter { it.id == "perc_wood" }
            TrackType.SUB_BASS -> factoryPresets.filter { it.id == "sub_warm" }
            TrackType.MAIN_BASS -> factoryPresets.filter { it.id.startsWith("bass_") }
            TrackType.CHORDS -> factoryPresets.filter { it.id.startsWith("chord_") }
            TrackType.MAIN_MELODY -> factoryPresets.filter { it.id.startsWith("lead_") }
            TrackType.ARPEGGIATOR -> factoryPresets.filter { it.id == "arp_glass" || it.id == "lead_pluck" }
            TrackType.ATMOSPHERIC_PADS -> factoryPresets.filter { it.id == "pad_cosmos" }
            TrackType.FX -> factoryPresets.filter { it.id == "fx_sweep" }
        }
        return candidates[rng.nextInt(candidates.size)]
    }

    fun buildDefaultProject(seed: Long = 202612L): MusicProject {
        val defaultPlan = MusicProjectPlan(
            title = "Midnight Electronic Journey",
            genre = "Deep House",
            bpm = 124,
            key = "F#",
            scale = "MINOR",
            swing = 0.12f,
            mood = "Hypnotic",
            chordProgression = listOf("F#m7", "Dmaj7", "Bm7", "C#m7"),
            activeTracks = TrackType.entries.map { it.name },
            drumPatternKick = listOf(0, 4, 8, 12),
            drumPatternSnare = listOf(4, 12),
            drumPatternHiHat = listOf(2, 6, 10, 14),
            drumPatternPerc = listOf(3, 7, 11, 15),
            bassDensity = 0.62f,
            melodyDensity = 0.56f,
            arpEnabled = true,
            arrangementOrder = SectionType.entries.map { it.name },
            mixSidechain = 0.55f,
            mixReverb = 0.28f,
            masteringTargetLufs = -10.8f,
            creativeRationale = "Hypnotic deep house groove at 124 BPM in F# Minor with warm sub foundation, organic off-beat percussion, and evolving seventh chords.",
        )
        return materializeFromPlan(
            plan = defaultPlan,
            promptBrief = "Crée-moi un morceau Deep House hypnotique à 124 BPM, en F# minor, avec une basse profonde, des percussions organiques, des synthés analogiques et une progression mélodique évolutive.",
            seed = seed,
            randomnessPercent = 30,
        )
    }

    fun materializeFromPlan(
        plan: MusicProjectPlan,
        promptBrief: String,
        seed: Long,
        randomnessPercent: Int = 50,
        existingProject: MusicProject? = null,
        lockedElements: Set<String> = emptySet(),
    ): MusicProject {
        val rng = Random(seed)
        val rootKey = MusicalKey.parse(plan.key) ?: MusicalKey.F_SHARP
        val scale = MusicalScale.parse(plan.scale) ?: MusicalScale.MINOR
        val bpm = plan.bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        val randNorm = (randomnessPercent / 100f).coerceIn(0f, 1f)

        val chords = if ("CHORDS" in lockedElements && existingProject != null) {
            existingProject.chords
        } else {
            val degrees = MusicTheory.progressionDegreesForGenre(plan.genre, scale)
            MusicTheory.buildChordEvents(
                rootKey = rootKey,
                scale = scale,
                degrees = degrees,
                customSymbols = plan.chordProgression,
                barsPerChord = 2,
            )
        }

        val tracks = TrackType.entries.map { type ->
            val lockedTrack = existingProject?.tracks?.firstOrNull { it.type == type }
            if (lockedTrack != null && (lockedTrack.locked || type.name in lockedElements)) {
                lockedTrack
            } else {
                buildTrack(type, plan, rootKey, scale, chords, rng, randNorm)
            }
        }

        val arrangement = if ("ARRANGEMENT" in lockedElements && existingProject != null) {
            existingProject.arrangement
        } else {
            buildArrangement(plan.arrangementOrder, targetDurationSec = plan.targetDurationSec, bpm = bpm)
        }

        val mix = MixSettings(
            stereoWidth = plan.stereoWidth.coerceIn(0.3f, 0.95f),
            lowCutHz = if (plan.genre.contains("House", true) || plan.genre.contains("Techno", true)) 30f else 25f,
            reverbMix = plan.mixReverb.coerceIn(0.05f, 0.75f),
            delayFeedback = (0.22f + randNorm * 0.22f).coerceIn(0.1f, 0.65f),
            sidechainAmount = plan.mixSidechain.coerceIn(0f, 0.9f),
            notes = "Auto-balanced by AI Music Director (${plan.mood} profile)",
        )

        val mastering = MasteringSettings(
            targetLufs = plan.masteringTargetLufs.coerceIn(-18f, -7f),
            limiterCeilingDb = -0.3f,
            warmSaturation = when {
                plan.masteringPreset.contains("Warm", true) || plan.genre.contains("Lo-Fi", true) -> 0.34f
                plan.masteringPreset.contains("Punch", true) -> 0.22f
                else -> 0.18f
            },
            compressorRatio = when {
                plan.masteringPreset.contains("Punch", true) -> 3.1f
                plan.genre.contains("Ambient", true) -> 1.8f
                else -> 2.6f
            },
            presetName = plan.masteringPreset.ifBlank {
                when {
                    plan.genre.contains("Ambient", true) -> "Wide Cinema"
                    plan.genre.contains("Lo-Fi", true) -> "Warm Tape"
                    plan.genre.contains("Techno", true) -> "Peak Punch"
                    else -> "Club Transparent"
                }
            },
        )

        val patternBanks = listOf(
            SequencerEngine.buildPresetBank(plan.genre, com.example.domain.model.PatternSlot.A, existingProject?.sequencerStepCount ?: 16),
            SequencerEngine.buildPresetBank("UK Garage 2-Step", com.example.domain.model.PatternSlot.B, existingProject?.sequencerStepCount ?: 16),
            SequencerEngine.buildPresetBank("Afro House", com.example.domain.model.PatternSlot.C, existingProject?.sequencerStepCount ?: 16),
            SequencerEngine.applyFillToLastBeat(
                SequencerEngine.buildPresetBank(plan.genre, com.example.domain.model.PatternSlot.D, existingProject?.sequencerStepCount ?: 16)
            ),
        )

        val baseProject = MusicProject(
            id = existingProject?.id ?: "proj_${UUID.randomUUID().toString().take(8)}",
            schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
            title = plan.title.ifBlank { "Untitled AI Session" },
            genre = plan.genre.ifBlank { "Electronic" },
            promptBrief = promptBrief,
            bpm = bpm,
            rootKey = rootKey,
            scale = scale,
            swing = plan.swing.coerceIn(0f, 0.45f),
            randomSeed = seed,
            chords = chords,
            tracks = tracks,
            arrangement = arrangement,
            mix = mix,
            mastering = mastering,
            versionNumber = (existingProject?.versionNumber ?: 0) + 1,
            updatedAtMs = System.currentTimeMillis(),
            sequencerStepCount = existingProject?.sequencerStepCount ?: 16,
            activePatternSlot = existingProject?.activePatternSlot ?: com.example.domain.model.PatternSlot.A,
            patternBanks = if (existingProject != null && existingProject.patternBanks.isNotEmpty() && "DRUMS" in lockedElements) {
                existingProject.patternBanks
            } else patternBanks,
        )
        return baseProject.copy(script = generateMusicScript(baseProject))
    }

    private fun buildTrack(
        type: TrackType,
        plan: MusicProjectPlan,
        rootKey: MusicalKey,
        scale: MusicalScale,
        chords: List<ChordEvent>,
        rng: Random,
        randomness: Float,
    ): TrackModel {
        val requestedPresetId = plan.presetAssignments[type.name]
        val preset = if (!requestedPresetId.isNullOrBlank()) {
            (SynthPresetLibrary.allPresets + factoryPresets).firstOrNull {
                it.id.equals(requestedPresetId, ignoreCase = true) ||
                    it.name.equals(requestedPresetId, ignoreCase = true)
            } ?: presetFor(type, rng)
        } else {
            presetFor(type, rng)
        }
        val noteBase = plan.instrumentNotes[type.name]
        val packName = noteBase ?: preset.name

        val volume = when (type) {
            TrackType.DRUMS -> 0.88f
            TrackType.PERCUSSIONS -> 0.62f
            TrackType.SUB_BASS -> 0.80f
            TrackType.MAIN_BASS -> 0.72f
            TrackType.CHORDS -> 0.66f
            TrackType.MAIN_MELODY -> 0.74f
            TrackType.ARPEGGIATOR -> if (plan.arpEnabled) 0.56f else 0.0f
            TrackType.ATMOSPHERIC_PADS -> 0.52f
            TrackType.FX -> 0.42f
        }

        return when (type) {
            TrackType.DRUMS -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.08f,
                delaySend = 0.0f,
                drumRows = listOf(
                    drumRow(DrumVoice.KICK, plan.drumPatternKick, 0.95f),
                    drumRow(DrumVoice.SNARE, plan.drumPatternSnare, 0.82f),
                    drumRow(DrumVoice.HI_HAT, plan.drumPatternHiHat, 0.64f),
                ),
                samplePack = packName,
            )

            TrackType.PERCUSSIONS -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.24f,
                delaySend = 0.16f,
                drumRows = listOf(
                    drumRow(
                        DrumVoice.PERC,
                        plan.drumPatternPerc.ifEmpty { listOf(3, 7, 11, 15) },
                        0.68f,
                    ),
                ),
                samplePack = packName,
            )

            TrackType.SUB_BASS -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.02f,
                delaySend = 0.0f,
                notes = generateSubBassNotes(chords, rng, randomness),
                samplePack = packName,
            )

            TrackType.MAIN_BASS -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.08f,
                delaySend = 0.10f,
                notes = generateMainBassNotes(chords, rootKey, scale, plan.bassDensity, rng, randomness),
                samplePack = packName,
            )

            TrackType.CHORDS -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.34f,
                delaySend = 0.18f,
                notes = generateChordNotes(chords, rng, randomness),
                samplePack = packName,
            )

            TrackType.MAIN_MELODY -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.30f,
                delaySend = 0.28f,
                notes = generateMelodyNotes(rootKey, scale, plan.melodyDensity, rng, randomness),
                samplePack = packName,
            )

            TrackType.ARPEGGIATOR -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                muted = !plan.arpEnabled,
                reverbSend = 0.26f,
                delaySend = 0.36f,
                notes = generateArpNotes(chords, rng, randomness),
                samplePack = packName,
            )

            TrackType.ATMOSPHERIC_PADS -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.56f,
                delaySend = 0.22f,
                notes = generatePadNotes(chords),
                samplePack = packName,
            )

            TrackType.FX -> TrackModel(
                id = "trk_${type.name.lowercase()}",
                type = type,
                name = type.displayName,
                preset = preset,
                volume = volume,
                reverbSend = 0.62f,
                delaySend = 0.40f,
                notes = listOf(
                    NoteEvent(MusicTheory.scaleNotes(rootKey, scale, 5).first(), 0, 8, 0.5f),
                    NoteEvent(MusicTheory.scaleNotes(rootKey, scale, 5).last(), 12, 4, 0.65f),
                ),
                samplePack = packName,
            )
        }
    }

    private fun drumRow(voice: DrumVoice, activeIndices: List<Int>, baseVel: Float): DrumPatternRow {
        val activeSet = activeIndices.filter { it in 0..15 }.toSet()
        return DrumPatternRow(
            voice = voice,
            steps = List(16) { it in activeSet },
            accentVelocity = List(16) { if (it % 4 == 0) (baseVel + 0.05f).coerceAtMost(1f) else baseVel },
        )
    }

    private fun generateSubBassNotes(chords: List<ChordEvent>, rng: Random, randomness: Float): List<NoteEvent> {
        val firstRoot = (chords.firstOrNull()?.midiNotes?.firstOrNull() ?: 42) - 24
        val secondRoot = (chords.getOrNull(1)?.midiNotes?.firstOrNull() ?: firstRoot + 24) - 24
        val list = mutableListOf<NoteEvent>()
        list.add(NoteEvent(firstRoot.coerceIn(28, 46), 0, 6, 0.92f))
        if (randomness > 0.3f && rng.nextFloat() < randomness) {
            list.add(NoteEvent(firstRoot.coerceIn(28, 46), 6, 2, 0.72f))
        }
        list.add(NoteEvent(secondRoot.coerceIn(28, 46), 8, 6, 0.90f))
        return list
    }

    private fun generateMainBassNotes(
        chords: List<ChordEvent>,
        rootKey: MusicalKey,
        scale: MusicalScale,
        density: Float,
        rng: Random,
        randomness: Float,
    ): List<NoteEvent> {
        val root = (chords.firstOrNull()?.midiNotes?.firstOrNull() ?: 54) - 12
        val notes = mutableListOf<NoteEvent>()
        val candidateSteps = listOf(0, 2, 3, 6, 7, 8, 10, 11, 14, 15)
        for (step in candidateSteps) {
            val prob = if (step % 4 == 0) 0.85f else (density * 0.7f + randomness * 0.2f)
            if (rng.nextFloat() < prob) {
                val shift = if (step >= 8 && rng.nextFloat() < 0.4f) {
                    val deg = chords.getOrNull(1)?.midiNotes?.firstOrNull()?.minus(12) ?: root
                    deg
                } else if (rng.nextFloat() < randomness * 0.45f) {
                    MusicTheory.quantizeToScale(root + listOf(0, 3, 5, 7, 10, 12).random(rng), rootKey, scale)
                } else root
                notes.add(NoteEvent(shift.coerceIn(32, 56), step, if (step % 2 == 0) 2 else 1, 0.75f + rng.nextFloat() * 0.2f))
            }
        }
        return notes.ifEmpty { listOf(NoteEvent(root.coerceIn(32, 56), 0, 2, 0.85f), NoteEvent(root.coerceIn(32, 56), 8, 2, 0.85f)) }
    }

    private fun generateChordNotes(chords: List<ChordEvent>, rng: Random, randomness: Float): List<NoteEvent> {
        val c1 = chords.firstOrNull()?.midiNotes ?: listOf(54, 57, 61)
        val c2 = chords.getOrNull(1)?.midiNotes ?: c1
        val out = mutableListOf<NoteEvent>()
        c1.forEach { midi -> out.add(NoteEvent(midi, 0, 6, 0.72f)) }
        if (randomness > 0.25f && rng.nextBoolean()) {
            c1.take(3).forEach { midi -> out.add(NoteEvent(midi, 6, 2, 0.56f)) }
        }
        c2.forEach { midi -> out.add(NoteEvent(midi, 8, 6, 0.70f)) }
        return out
    }

    private fun generateMelodyNotes(
        rootKey: MusicalKey,
        scale: MusicalScale,
        density: Float,
        rng: Random,
        randomness: Float,
    ): List<NoteEvent> {
        val palette = MusicTheory.scaleNotes(rootKey, scale, 4) + MusicTheory.scaleNotes(rootKey, scale, 5).take(3)
        val out = mutableListOf<NoteEvent>()
        var lastIdx = 2
        var step = 0
        while (step < 16) {
            if (rng.nextFloat() < (density * 0.75f + 0.15f)) {
                val maxJump = (1 + (randomness * 4).toInt()).coerceAtLeast(1)
                val delta = rng.nextInt(-maxJump, maxJump + 1)
                lastIdx = (lastIdx + delta).coerceIn(0, palette.lastIndex)
                val duration = listOf(1, 2, 2, 3, 4).random(rng).coerceAtMost(16 - step)
                out.add(
                    NoteEvent(
                        midiNote = palette[lastIdx],
                        startStep = step,
                        durationSteps = duration,
                        velocity = (0.68f + rng.nextFloat() * 0.25f).coerceIn(0.4f, 1f),
                    )
                )
                step += duration
            } else {
                step += 1
            }
        }
        return out.ifEmpty { listOf(NoteEvent(palette[0], 0, 2, 0.8f), NoteEvent(palette[2], 4, 2, 0.8f)) }
    }

    private fun generateArpNotes(chords: List<ChordEvent>, rng: Random, randomness: Float): List<NoteEvent> {
        val c1 = chords.firstOrNull()?.midiNotes?.map { it + 12 } ?: listOf(66, 69, 73)
        val c2 = chords.getOrNull(1)?.midiNotes?.map { it + 12 } ?: c1
        return (0 until 16).mapNotNull { step ->
            if (randomness > 0.6f && rng.nextFloat() < 0.18f) null
            else {
                val pool = if (step < 8) c1 else c2
                val idx = if (randomness > 0.5f && rng.nextFloat() < 0.35f) rng.nextInt(pool.size) else step % pool.size
                NoteEvent(pool[idx].coerceIn(55, 88), step, 1, if (step % 4 == 0) 0.78f else 0.52f)
            }
        }
    }

    private fun generatePadNotes(chords: List<ChordEvent>): List<NoteEvent> {
        val c1 = chords.firstOrNull()?.midiNotes?.take(3) ?: listOf(54, 57, 61)
        return c1.map { NoteEvent((it + 12).coerceIn(54, 84), 0, 16, 0.44f) }
    }

    fun buildArrangement(
        order: List<String>,
        targetDurationSec: Int = 0,
        bpm: Int = 124,
    ): List<ArrangementSection> {
        val parsed = order.mapNotNull { raw ->
            runCatching { SectionType.valueOf(raw.trim().uppercase().replace(" ", "_").replace("-", "_")) }.getOrNull()
        }.ifEmpty { SectionType.entries }

        val baseBarsList = parsed.map { it.defaultBars }
        val baseTotalBars = baseBarsList.sum().coerceAtLeast(1)
        val scaledBars = if (targetDurationSec > 0) {
            val safeBpm = bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
            val targetTotalBars = ((targetDurationSec * safeBpm) / 240.0).roundToInt().coerceIn(8, 240)
            val ratio = targetTotalBars.toDouble() / baseTotalBars.toDouble()
            val rawScaled = baseBarsList.map { b -> (b * ratio).roundToInt().coerceAtLeast(2) }.toMutableList()
            var diff = targetTotalBars - rawScaled.sum()
            var cursor = 0
            while (diff != 0 && rawScaled.isNotEmpty()) {
                val i = cursor % rawScaled.size
                if (diff > 0) {
                    rawScaled[i] += 1
                    diff--
                } else if (rawScaled[i] > 2) {
                    rawScaled[i] -= 1
                    diff++
                } else if (rawScaled.all { it <= 2 }) {
                    break
                }
                cursor++
            }
            rawScaled
        } else {
            baseBarsList
        }

        return parsed.mapIndexed { idx, type ->
            val tracks = when (type) {
                SectionType.INTRO -> listOf(TrackType.ATMOSPHERIC_PADS, TrackType.FX, TrackType.PERCUSSIONS)
                SectionType.GROOVE_INTRO -> listOf(TrackType.DRUMS, TrackType.PERCUSSIONS, TrackType.SUB_BASS, TrackType.ATMOSPHERIC_PADS)
                SectionType.MAIN -> listOf(TrackType.DRUMS, TrackType.PERCUSSIONS, TrackType.SUB_BASS, TrackType.MAIN_BASS, TrackType.CHORDS, TrackType.MAIN_MELODY)
                SectionType.BUILD_UP -> listOf(TrackType.PERCUSSIONS, TrackType.CHORDS, TrackType.ARPEGGIATOR, TrackType.FX)
                SectionType.DROP -> TrackType.entries
                SectionType.BREAKDOWN -> listOf(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY, TrackType.FX)
                SectionType.SECOND_DROP -> TrackType.entries
                SectionType.OUTRO -> listOf(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS, TrackType.FX)
            }
            ArrangementSection(
                id = "sec_${idx}_${type.name.lowercase()}",
                type = type,
                label = type.label,
                bars = scaledBars[idx],
                energy = type.defaultEnergy,
                activeTracks = tracks,
                filterSweep = type == SectionType.BUILD_UP || type == SectionType.BREAKDOWN || type == SectionType.OUTRO,
            )
        }
    }

    // --- Targeted AI Copilot & Autopilot Modifiers ---
    fun applyDirective(
        project: MusicProject,
        directive: String,
        seed: Long = System.currentTimeMillis(),
        randomnessPercent: Int = 55,
    ): MusicProject {
        val rng = Random(seed)
        val updated = when (directive) {
            "MORE_CREATIVE" -> {
                val updatedTracks = project.tracks.map { t ->
                    if (t.locked || t.type == TrackType.DRUMS) t
                    else when (t.type) {
                        TrackType.MAIN_MELODY -> t.copy(notes = generateMelodyNotes(project.rootKey, project.scale, 0.78f, rng, 0.82f))
                        TrackType.ARPEGGIATOR -> t.copy(muted = false, notes = generateArpNotes(project.chords, rng, 0.8f))
                        TrackType.CHORDS -> t.copy(notes = generateChordNotes(project.chords, rng, 0.8f))
                        else -> t
                    }
                }
                project.copy(
                    tracks = updatedTracks,
                    swing = (project.swing + 0.04f).coerceAtMost(0.32f),
                    randomSeed = seed,
                    versionNumber = project.versionNumber + 1,
                )
            }
            "MORE_MINIMAL" -> {
                val updatedTracks = project.tracks.map { t ->
                    if (t.locked) t
                    else when (t.type) {
                        TrackType.MAIN_MELODY -> t.copy(notes = t.notes.filterIndexed { i, _ -> i % 2 == 0 })
                        TrackType.ARPEGGIATOR -> t.copy(muted = true)
                        TrackType.PERCUSSIONS -> t.copy(volume = (t.volume * 0.75f).coerceAtLeast(0.25f))
                        TrackType.MAIN_BASS -> t.copy(notes = t.notes.filterIndexed { i, _ -> i % 2 == 0 })
                        else -> t
                    }
                }
                project.copy(
                    tracks = updatedTracks,
                    mix = project.mix.copy(reverbMix = (project.mix.reverbMix + 0.08f).coerceAtMost(0.6f)),
                    versionNumber = project.versionNumber + 1,
                )
            }
            "MORE_MELODIC" -> {
                val updatedTracks = project.tracks.map { t ->
                    if (t.locked) t
                    else when (t.type) {
                        TrackType.MAIN_MELODY -> t.copy(
                            volume = (t.volume + 0.08f).coerceAtMost(0.95f),
                            notes = generateMelodyNotes(project.rootKey, project.scale, 0.86f, rng, randomnessPercent / 100f),
                        )
                        TrackType.CHORDS -> t.copy(volume = (t.volume + 0.06f).coerceAtMost(0.9f))
                        TrackType.ARPEGGIATOR -> t.copy(muted = false, notes = generateArpNotes(project.chords, rng, 0.3f))
                        else -> t
                    }
                }
                project.copy(tracks = updatedTracks, randomSeed = seed, versionNumber = project.versionNumber + 1)
            }
            "MORE_RHYTHMIC" -> {
                val updatedTracks = project.tracks.map { t ->
                    if (t.locked) t
                    else when (t.type) {
                        TrackType.DRUMS -> t.copy(
                            drumRows = listOf(
                                drumRow(DrumVoice.KICK, listOf(0, 4, 8, 12, 14).filter { it < 16 }, 0.96f),
                                drumRow(DrumVoice.SNARE, listOf(4, 12, 15), 0.85f),
                                drumRow(DrumVoice.HI_HAT, listOf(0, 2, 3, 6, 8, 10, 11, 14), 0.68f),
                            )
                        )
                        TrackType.PERCUSSIONS -> t.copy(
                            drumRows = listOf(drumRow(DrumVoice.PERC, listOf(1, 3, 5, 7, 10, 13, 15), 0.72f))
                        )
                        TrackType.MAIN_BASS -> t.copy(notes = generateMainBassNotes(project.chords, project.rootKey, project.scale, 0.88f, rng, 0.5f))
                        else -> t
                    }
                }
                project.copy(
                    tracks = updatedTracks,
                    swing = (project.swing + 0.05f).coerceAtMost(0.35f),
                    randomSeed = seed,
                    versionNumber = project.versionNumber + 1,
                )
            }
            "RANDOM_MELODY" -> project.copy(
                tracks = project.tracks.map {
                    if (it.type == TrackType.MAIN_MELODY && !it.locked) {
                        it.copy(notes = generateMelodyNotes(project.rootKey, project.scale, 0.55f + randomnessPercent / 250f, rng, randomnessPercent / 100f))
                    } else it
                },
                randomSeed = seed,
                versionNumber = project.versionNumber + 1,
            )
            "RANDOM_CHORDS" -> {
                val degrees = listOf(0, 1, 2, 3, 4, 5, 6).shuffled(rng).take(4)
                val chords = MusicTheory.buildChordEvents(project.rootKey, project.scale, degrees, barsPerChord = 2)
                project.copy(
                    chords = chords,
                    tracks = project.tracks.map {
                        if (it.type == TrackType.CHORDS && !it.locked) it.copy(notes = generateChordNotes(chords, rng, randomnessPercent / 100f))
                        else if (it.type == TrackType.ATMOSPHERIC_PADS && !it.locked) it.copy(notes = generatePadNotes(chords))
                        else it
                    },
                    randomSeed = seed,
                    versionNumber = project.versionNumber + 1,
                )
            }
            "RANDOM_GROOVE" -> {
                val kickSteps = listOf(0, 4, 8, 12) + if (randomnessPercent > 40 && rng.nextBoolean()) listOf(14) else emptyList()
                val snareSteps = listOf(4, 12) + if (randomnessPercent > 50) listOf(listOf(7, 11, 15).random(rng)) else emptyList()
                val hatSteps = (0..15).filter { (it % 2 == 0 && rng.nextFloat() < 0.7f) || (rng.nextFloat() < randomnessPercent / 180f) }
                val percSteps = (0..15).filter { it % 2 == 1 && rng.nextFloat() < 0.3f + randomnessPercent / 200f }
                project.copy(
                    tracks = project.tracks.map {
                        when {
                            it.type == TrackType.DRUMS && !it.locked -> it.copy(
                                drumRows = listOf(
                                    drumRow(DrumVoice.KICK, kickSteps.distinct().sorted(), 0.95f),
                                    drumRow(DrumVoice.SNARE, snareSteps.distinct().sorted(), 0.84f),
                                    drumRow(DrumVoice.HI_HAT, hatSteps.ifEmpty { listOf(2, 6, 10, 14) }, 0.65f),
                                )
                            )
                            it.type == TrackType.PERCUSSIONS && !it.locked -> it.copy(
                                drumRows = listOf(drumRow(DrumVoice.PERC, percSteps.ifEmpty { listOf(3, 11) }, 0.68f))
                            )
                            else -> it
                        }
                    },
                    randomSeed = seed,
                    versionNumber = project.versionNumber + 1,
                )
            }
            "RANDOM_BASSLINE" -> project.copy(
                tracks = project.tracks.map {
                    if (it.type == TrackType.MAIN_BASS && !it.locked) {
                        it.copy(notes = generateMainBassNotes(project.chords, project.rootKey, project.scale, 0.5f + randomnessPercent / 220f, rng, randomnessPercent / 100f))
                    } else if (it.type == TrackType.SUB_BASS && !it.locked) {
                        it.copy(notes = generateSubBassNotes(project.chords, rng, randomnessPercent / 100f))
                    } else it
                },
                randomSeed = seed,
                versionNumber = project.versionNumber + 1,
            )
            "RANDOM_PRESET" -> project.copy(
                tracks = project.tracks.map {
                    if (!it.locked && !it.type.isPercussive) it.copy(preset = presetFor(it.type, rng))
                    else it
                },
                randomSeed = seed,
                versionNumber = project.versionNumber + 1,
            )
            "RANDOM_ARRANGEMENT" -> {
                val mid = listOf(SectionType.GROOVE_INTRO, SectionType.MAIN, SectionType.BUILD_UP, SectionType.DROP, SectionType.BREAKDOWN, SectionType.SECOND_DROP).shuffled(rng)
                val full = listOf(SectionType.INTRO) + mid + listOf(SectionType.OUTRO)
                project.copy(
                    arrangement = buildArrangement(full.map { it.name }),
                    randomSeed = seed,
                    versionNumber = project.versionNumber + 1,
                )
            }
            "MASTER_CLUB" -> project.copy(
                mix = project.mix.copy(
                    sidechainAmount = (project.mix.sidechainAmount + 0.12f).coerceIn(0.45f, 0.85f),
                    stereoWidth = 0.76f,
                ),
                mastering = project.mastering.copy(
                    targetLufs = -9.5f,
                    warmSaturation = 0.22f,
                    compressorRatio = 3.2f,
                    presetName = "Peak Punch",
                ),
                versionNumber = project.versionNumber + 1,
            )
            "MASTER_WARM" -> project.copy(
                mix = project.mix.copy(
                    chorusDepth = (project.mix.chorusDepth + 0.1f).coerceAtMost(0.45f),
                    stereoWidth = 0.64f,
                ),
                mastering = project.mastering.copy(
                    targetLufs = -12.5f,
                    warmSaturation = 0.36f,
                    compressorRatio = 2.4f,
                    presetName = "Warm Tape",
                ),
                versionNumber = project.versionNumber + 1,
            )
            "MASTER_STREAMING" -> project.copy(
                mix = project.mix.copy(stereoWidth = 0.72f),
                mastering = project.mastering.copy(
                    targetLufs = -13.5f,
                    warmSaturation = 0.15f,
                    compressorRatio = 2.1f,
                    presetName = "Streaming Balanced",
                ),
                versionNumber = project.versionNumber + 1,
            )
            "ADAPT_DURATION_60", "ADAPT_DURATION_120", "ADAPT_DURATION_180" -> {
                val secTarget = when (directive) {
                    "ADAPT_DURATION_60" -> 60
                    "ADAPT_DURATION_180" -> 180
                    else -> 120
                }
                val order = project.arrangement.map { it.type.name }
                project.copy(
                    arrangement = buildArrangement(order, targetDurationSec = secTarget, bpm = project.bpm),
                    versionNumber = project.versionNumber + 1,
                )
            }
            "INCREASE_ENERGY" -> project.copy(
                tracks = project.tracks.map { t ->
                    if (t.locked) t
                    else when (t.type) {
                        TrackType.DRUMS -> t.copy(volume = (t.volume + 0.06f).coerceAtMost(0.98f))
                        TrackType.ARPEGGIATOR -> t.copy(muted = false, volume = (t.volume + 0.12f).coerceAtLeast(0.55f))
                        TrackType.MAIN_BASS -> t.copy(notes = generateMainBassNotes(project.chords, project.rootKey, project.scale, 0.84f, rng, 0.4f))
                        else -> t
                    }
                },
                mastering = project.mastering.copy(targetLufs = -9.8f, presetName = "Peak Punch"),
                versionNumber = project.versionNumber + 1,
            )
            "DECREASE_ENERGY" -> project.copy(
                tracks = project.tracks.map { t ->
                    if (t.locked) t
                    else when (t.type) {
                        TrackType.DRUMS -> t.copy(volume = (t.volume - 0.1f).coerceAtLeast(0.35f))
                        TrackType.ARPEGGIATOR -> t.copy(volume = (t.volume - 0.14f).coerceAtLeast(0.2f))
                        TrackType.ATMOSPHERIC_PADS -> t.copy(muted = false, volume = (t.volume + 0.06f).coerceAtMost(0.75f))
                        else -> t
                    }
                },
                mastering = project.mastering.copy(targetLufs = -13.5f, presetName = "Warm Tape"),
                versionNumber = project.versionNumber + 1,
            )
            "MASTER_CINEMA" -> project.copy(
                mix = project.mix.copy(
                    stereoWidth = 0.88f,
                    reverbMix = (project.mix.reverbMix + 0.14f).coerceAtMost(0.62f),
                    sidechainAmount = (project.mix.sidechainAmount * 0.7f).coerceAtLeast(0.15f),
                ),
                mastering = project.mastering.copy(
                    targetLufs = -14.0f,
                    warmSaturation = 0.18f,
                    compressorRatio = 1.9f,
                    presetName = "Wide Cinema",
                ),
                versionNumber = project.versionNumber + 1,
            )
            "BALANCE_MIX" -> project.copy(
                masterGain = 0.84f,
                tracks = project.tracks.map { t ->
                    if (t.locked) t
                    else when (t.type) {
                        TrackType.DRUMS -> t.copy(volume = 0.82f, pan = 0f)
                        TrackType.SUB_BASS -> t.copy(volume = 0.72f, pan = 0f)
                        TrackType.MAIN_BASS -> t.copy(volume = 0.74f, pan = 0f)
                        TrackType.CHORDS -> t.copy(volume = 0.62f, pan = -0.18f)
                        TrackType.ATMOSPHERIC_PADS -> t.copy(volume = 0.52f, pan = 0.22f)
                        TrackType.MAIN_MELODY -> t.copy(volume = 0.68f, pan = 0.08f)
                        TrackType.ARPEGGIATOR -> t.copy(volume = 0.48f, pan = -0.25f)
                        else -> t.copy(volume = t.volume.coerceIn(0.35f, 0.78f))
                    }
                },
                mix = project.mix.copy(
                    sidechainAmount = project.mix.sidechainAmount.coerceIn(0.25f, 0.55f),
                    stereoWidth = 0.72f,
                ),
                mastering = project.mastering.copy(
                    targetLufs = -11.5f,
                    compressorRatio = 2.4f,
                    presetName = "Balanced Studio",
                ),
                versionNumber = project.versionNumber + 1,
            )
            else -> project.copy(versionNumber = project.versionNumber + 1)
        }
        return updated.copy(script = generateMusicScript(updated), updatedAtMs = System.currentTimeMillis())
    }

    fun generateMusicScript(project: MusicProject): String {
        val sb = StringBuilder()
        sb.appendLine("# MELODY LAB STUDIO — AI MUSIC SCRIPT v${project.schemaVersion}")
        sb.appendLine("TRACK \"${project.title}\"")
        sb.appendLine("GENRE \"${project.genre}\"")
        sb.appendLine("TEMPO ${project.bpm} BPM • DURATION ~${project.durationSeconds}s (${project.totalBars} bars)")
        sb.appendLine("KEY \"${project.rootKey.displayName} ${project.scale.displayName}\"")
        sb.appendLine("SWING ${(project.swing * 100).toInt()}%")
        sb.appendLine("SEED ${project.randomSeed}")
        sb.appendLine()
        sb.appendLine("PROGRESSION [ ${project.chords.joinToString(" | ") { it.symbol }} ]")
        sb.appendLine()
        sb.appendLine("ARRANGEMENT:")
        project.arrangement.forEachIndexed { i, sec ->
            sb.appendLine("  ${i + 1}. ${sec.label} (${sec.bars} bars, energy=${(sec.energy * 100).toInt()}%) -> [${sec.activeTracks.joinToString(", ") { it.shortName }}]")
        }
        sb.appendLine()
        sb.appendLine("TRACKS:")
        project.tracks.forEach { t ->
            val state = buildString {
                if (t.muted) append("MUTE ")
                if (t.solo) append("SOLO ")
                if (t.locked) append("LOCK ")
            }.trim().ifEmpty { "ON" }
            sb.appendLine("  - ${t.name} | ${t.preset.name} (${t.preset.waveform.label}) | vol=${(t.volume * 100).toInt()}% | $state")
        }
        sb.appendLine()
        sb.appendLine("MIX: sidechain=${(project.mix.sidechainAmount * 100).toInt()}%, reverb=${(project.mix.reverbMix * 100).toInt()}%, width=${(project.mix.stereoWidth * 100).toInt()}%, lowCut=${project.mix.lowCutHz.toInt()}Hz")
        sb.appendLine("MASTER: ${project.mastering.presetName}, target=${project.mastering.targetLufs} LUFS, ceiling=${project.mastering.limiterCeilingDb} dB")
        return sb.toString()
    }
}
