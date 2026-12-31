package com.example.domain.ai

import com.example.domain.model.ArrangementSection
import com.example.domain.model.MusicProject
import com.example.domain.model.NoteEvent
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import java.util.UUID

data class SectionGenerationResult(
    val updatedProject: MusicProject,
    val generatedSections: List<ArrangementSection>,
    val summaryFr: String,
    val summaryEn: String,
)

/**
 * Context-aware AI Song Section Generator.
 * Creates cohesive Intro, Build-Up, Drop, Bridge/Breakdown, Outro, or a Full Song Arc
 * tuned to the project's BPM, root key, scale, chords, and unlocked tracks.
 */
object AiSectionGenerator {

    fun generateSection(
        project: MusicProject,
        type: SectionType,
        replaceSameType: Boolean = false,
    ): SectionGenerationResult {
        val available = project.tracks.map { it.type }.toSet()
        fun keepAvailable(vararg types: TrackType): List<TrackType> =
            types.filter { it in available }.ifEmpty { project.tracks.take(2).map { it.type } }

        val section = when (type) {
            SectionType.INTRO -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.INTRO,
                label = "AI Intro",
                bars = if (project.bpm >= 132) 8 else 4,
                energy = 0.30f,
                activeTracks = keepAvailable(TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS, TrackType.PERCUSSIONS),
                filterSweep = true,
            )
            SectionType.GROOVE_INTRO -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.GROOVE_INTRO,
                label = "AI Groove Intro",
                bars = 8,
                energy = 0.54f,
                activeTracks = keepAvailable(TrackType.DRUMS, TrackType.PERCUSSIONS, TrackType.SUB_BASS, TrackType.CHORDS),
                filterSweep = false,
            )
            SectionType.BUILD_UP -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.BUILD_UP,
                label = "AI Build-Up",
                bars = 8,
                energy = 0.85f,
                activeTracks = keepAvailable(TrackType.DRUMS, TrackType.CHORDS, TrackType.ARPEGGIATOR, TrackType.FX),
                filterSweep = true,
            )
            SectionType.DROP -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.DROP,
                label = "AI Peak Drop",
                bars = 16,
                energy = 1.0f,
                activeTracks = project.tracks.map { it.type },
                filterSweep = false,
            )
            SectionType.BREAKDOWN -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.BREAKDOWN,
                label = "AI Bridge / Break",
                bars = 8,
                energy = 0.40f,
                activeTracks = keepAvailable(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY),
                filterSweep = true,
            )
            SectionType.SECOND_DROP -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.SECOND_DROP,
                label = "AI Climax Drop",
                bars = 16,
                energy = 0.98f,
                activeTracks = project.tracks.map { it.type },
                filterSweep = false,
            )
            SectionType.MAIN -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.MAIN,
                label = "AI Main Verse",
                bars = 12,
                energy = 0.74f,
                activeTracks = keepAvailable(TrackType.DRUMS, TrackType.SUB_BASS, TrackType.MAIN_BASS, TrackType.CHORDS, TrackType.MAIN_MELODY),
                filterSweep = false,
            )
            SectionType.OUTRO -> ArrangementSection(
                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                type = SectionType.OUTRO,
                label = "AI Outro",
                bars = 8,
                energy = 0.24f,
                activeTracks = keepAvailable(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS),
                filterSweep = true,
            )
        }

        val scaleHigh = MusicTheory.scaleNotes(project.rootKey, project.scale, 4).ifEmpty { listOf(60, 62, 64, 67, 69) }
        val scaleBass = MusicTheory.scaleNotes(project.rootKey, project.scale, 2).ifEmpty { listOf(36, 38, 40, 43, 45) }
        val steps = project.sequencerStepCount.coerceIn(16, 64)
        val risingSweep = List(16) { i -> (0.35f + (i / 15f) * 1.45f) }

        // Enrich unlocked melodic/FX tracks subtly to match section type without touching locked tracks
        val updatedTracks = project.tracks.map { track ->
            if (track.locked) track
            else when {
                type == SectionType.BUILD_UP && track.type == TrackType.FX -> {
                    val riserNote = listOf(
                        NoteEvent(midiNote = (scaleHigh.first() + 12).coerceIn(48, 92), startStep = 0, durationSteps = steps.coerceAtMost(16), velocity = 0.72f)
                    )
                    track.copy(notes = track.notes.ifEmpty { riserNote }, cutoffAutomation = risingSweep)
                }
                type == SectionType.BUILD_UP && track.type == TrackType.ARPEGGIATOR -> {
                    track.copy(cutoffAutomation = risingSweep)
                }
                (type == SectionType.DROP || type == SectionType.SECOND_DROP) && track.type == TrackType.MAIN_BASS && track.notes.isEmpty() -> {
                    val bassNotes = (0 until steps step 4).mapIndexed { idx, s ->
                        NoteEvent(midiNote = scaleBass[idx % scaleBass.size], startStep = s, durationSteps = 2, velocity = 0.88f)
                    }
                    track.copy(notes = bassNotes)
                }
                type == SectionType.BREAKDOWN && track.type == TrackType.ATMOSPHERIC_PADS && track.notes.isEmpty() -> {
                    val root = project.chords.firstOrNull()?.midiNotes?.firstOrNull() ?: scaleHigh.first()
                    val padChord = listOf(root, root + 7, root + 12).map { m ->
                        NoteEvent(midiNote = m.coerceIn(48, 84), startStep = 0, durationSteps = steps.coerceAtMost(16), velocity = 0.64f)
                    }
                    track.copy(notes = padChord)
                }
                else -> track
            }
        }

        val baseList = if (replaceSameType) project.arrangement.filterNot { it.type == type } else project.arrangement
        val nextArrangement = when (type) {
            SectionType.INTRO -> listOf(section) + baseList.filterNot { it.type == SectionType.INTRO && replaceSameType }
            SectionType.OUTRO -> baseList.filterNot { it.type == SectionType.OUTRO && replaceSameType } + section
            else -> baseList + section
        }

        val lockedCount = project.tracks.count { it.locked }
        val lockInfoFr = if (lockedCount > 0) " ($lockedCount piste(s) verrouillée(s) préservée(s))" else ""
        val lockInfoEn = if (lockedCount > 0) " ($lockedCount locked track(s) preserved)" else ""

        return SectionGenerationResult(
            updatedProject = project.copy(
                tracks = updatedTracks,
                arrangement = nextArrangement,
                arrangementPlaybackEnabled = true,
            ),
            generatedSections = listOf(section),
            summaryFr = "Section « ${section.label} » (${section.bars} mes., ${(section.energy * 100).toInt()}% énergie) générée en ${project.rootKey.displayName} ${project.scale.displayName}$lockInfoFr.",
            summaryEn = "Generated \"${section.label}\" (${section.bars} bars, ${(section.energy * 100).toInt()}% energy) in ${project.rootKey.displayName} ${project.scale.displayName}$lockInfoEn.",
        )
    }

    fun generateFullSongArc(project: MusicProject): SectionGenerationResult {
        val available = project.tracks.map { it.type }.toSet()
        fun keepAvailable(vararg types: TrackType): List<TrackType> =
            types.filter { it in available }.ifEmpty { project.tracks.take(2).map { it.type } }

        val sections = listOf(
            ArrangementSection(
                id = "sec_arc_intro_${UUID.randomUUID().toString().take(4)}",
                type = SectionType.INTRO,
                label = "Intro — ${project.rootKey.displayName} ${project.scale.displayName}",
                bars = 8,
                energy = 0.30f,
                activeTracks = keepAvailable(TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS, TrackType.PERCUSSIONS),
                filterSweep = true,
            ),
            ArrangementSection(
                id = "sec_arc_build_${UUID.randomUUID().toString().take(4)}",
                type = SectionType.BUILD_UP,
                label = "Build-Up",
                bars = 8,
                energy = 0.84f,
                activeTracks = keepAvailable(TrackType.DRUMS, TrackType.CHORDS, TrackType.ARPEGGIATOR, TrackType.FX),
                filterSweep = true,
            ),
            ArrangementSection(
                id = "sec_arc_drop1_${UUID.randomUUID().toString().take(4)}",
                type = SectionType.DROP,
                label = "Main Drop",
                bars = 16,
                energy = 1.0f,
                activeTracks = project.tracks.map { it.type },
                filterSweep = false,
            ),
            ArrangementSection(
                id = "sec_arc_bridge_${UUID.randomUUID().toString().take(4)}",
                type = SectionType.BREAKDOWN,
                label = "Bridge / Breakdown",
                bars = 8,
                energy = 0.40f,
                activeTracks = keepAvailable(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY),
                filterSweep = true,
            ),
            ArrangementSection(
                id = "sec_arc_drop2_${UUID.randomUUID().toString().take(4)}",
                type = SectionType.SECOND_DROP,
                label = "Climax Drop",
                bars = 16,
                energy = 0.98f,
                activeTracks = project.tracks.map { it.type },
                filterSweep = false,
            ),
            ArrangementSection(
                id = "sec_arc_outro_${UUID.randomUUID().toString().take(4)}",
                type = SectionType.OUTRO,
                label = "Outro",
                bars = 8,
                energy = 0.24f,
                activeTracks = keepAvailable(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS),
                filterSweep = true,
            ),
        )

        val risingSweep = List(16) { i -> (0.35f + (i / 15f) * 1.45f) }
        val updatedTracks = project.tracks.map { trk ->
            if (!trk.locked && trk.type == TrackType.FX && trk.cutoffAutomation.isEmpty()) {
                trk.copy(cutoffAutomation = risingSweep)
            } else trk
        }

        val totalBars = sections.sumOf { it.bars }
        val lockedCount = project.tracks.count { it.locked }
        return SectionGenerationResult(
            updatedProject = project.copy(
                tracks = updatedTracks,
                arrangement = sections,
                arrangementPlaybackEnabled = true,
            ),
            generatedSections = sections,
            summaryFr = "Structure complète (${sections.size} sections, $totalBars mes.) générée : Intro → Build → Drop → Bridge → Climax → Outro" +
                if (lockedCount > 0) " ($lockedCount verrouillée(s))." else ".",
            summaryEn = "Generated full ${sections.size}-section arc ($totalBars bars): Intro → Build → Drop → Bridge → Climax → Outro" +
                if (lockedCount > 0) " ($lockedCount locked preserved)." else ".",
        )
    }
}
