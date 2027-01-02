package com.example.domain.model

import com.squareup.moshi.JsonClass
import kotlin.math.roundToLong

enum class ArrangeBlockKind {
    PATTERN,
    MIDI,
    AUDIO,
}

enum class ArrangeLaneKind(
    val displayName: String,
    val shortName: String,
    val defaultTrackType: TrackType?,
) {
    DRUMS("Drums", "DRM", TrackType.DRUMS),
    PERCUSSIONS("Percussions", "PRC", TrackType.PERCUSSIONS),
    SUB_BASS("Sub Bass", "SUB", TrackType.SUB_BASS),
    MAIN_BASS("Main Bass", "BAS", TrackType.MAIN_BASS),
    CHORDS("Chords", "CHD", TrackType.CHORDS),
    MAIN_MELODY("Main Melody", "MLD", TrackType.MAIN_MELODY),
    ARPEGGIATOR("Arpeggiator", "ARP", TrackType.ARPEGGIATOR),
    ATMOSPHERIC_PADS("Atmospheric Pads", "PAD", TrackType.ATMOSPHERIC_PADS),
    FX("FX & Risers", "FX", TrackType.FX),
    VOCAL_AUDIO("Vocal / Audio", "AUD", null);

    companion object {
        fun fromTrackType(type: TrackType): ArrangeLaneKind = when (type) {
            TrackType.DRUMS -> DRUMS
            TrackType.PERCUSSIONS -> PERCUSSIONS
            TrackType.SUB_BASS -> SUB_BASS
            TrackType.MAIN_BASS -> MAIN_BASS
            TrackType.CHORDS -> CHORDS
            TrackType.MAIN_MELODY -> MAIN_MELODY
            TrackType.ARPEGGIATOR -> ARPEGGIATOR
            TrackType.ATMOSPHERIC_PADS -> ATMOSPHERIC_PADS
            TrackType.FX -> FX
        }
    }
}

@JsonClass(generateAdapter = true)
data class ArrangeProjectTrack(
    val id: String,
    val name: String,
    val laneKind: ArrangeLaneKind,
    val trackType: TrackType? = laneKind.defaultTrackType,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val locked: Boolean = false,
    val volume: Float = 0.85f,
    val pan: Float = 0f,
    val colorIndex: Int = laneKind.ordinal,
)

enum class SnapMode(val labelFr: String, val labelEn: String) {
    BAR("Mesure", "Bar"),
    BEAT("Temps", "Beat"),
    OFF("Libre", "Free"),
}

@JsonClass(generateAdapter = true)
data class ArrangeBlock(
    val id: String,
    val trackId: String,
    val kind: ArrangeBlockKind,
    val label: String,
    val startStep: Int,
    val lengthSteps: Int,
    val sourcePatternSlot: PatternSlot? = null,
    val sourceTrackType: TrackType? = null,
    val sourceClipId: String? = null,
    val sourceSampleId: String? = null,
    val inlineNotes: List<NoteEvent> = emptyList(),
    val inlineDrumSteps: List<DrumPatternRow> = emptyList(),
    val linkedGroupId: String? = null,
    val offsetSteps: Int = 0,
    val originalBpm: Int? = null,
    val gain: Float = 1.0f,
    val muted: Boolean = false,
    val colorIndex: Int = 0,
) {
    val endStep: Int get() = startStep + lengthSteps.coerceAtLeast(1)
}

object ArrangeGridSnap {
    fun snapIncrementSteps(stepsPerBar: Int, snapMode: SnapMode): Int = when (snapMode) {
        SnapMode.BAR -> stepsPerBar.coerceAtLeast(4)
        SnapMode.BEAT -> SongSampleClock.STEPS_PER_BEAT
        SnapMode.OFF -> 1
    }

    fun snapStep(rawStep: Int, stepsPerBar: Int, snapMode: SnapMode): Int {
        val inc = snapIncrementSteps(stepsPerBar, snapMode)
        if (inc <= 1) return rawStep.coerceAtLeast(0)
        val rounded = ((rawStep + inc / 2) / inc) * inc
        return rounded.coerceAtLeast(0)
    }

    fun snapLengthSteps(rawLen: Int, stepsPerBar: Int, snapMode: SnapMode): Int {
        val inc = snapIncrementSteps(stepsPerBar, snapMode)
        if (inc <= 1) return rawLen.coerceIn(1, 2048)
        val snapped = ((rawLen + inc / 2) / inc) * inc
        return snapped.coerceIn(inc, 2048)
    }
}

/**
 * Sample-accurate global song clock using Double rational arithmetic on the absolute sample index.
 * Never accumulates truncated integer step durations, eliminating cumulative timing drift across
 * songs of any length and tempo.
 */
object SongSampleClock {
    const val STEPS_PER_BEAT = 4

    fun stepsPerBar(timeSignatureNumerator: Int): Int {
        return timeSignatureNumerator.coerceIn(2, 12) * STEPS_PER_BEAT
    }

    fun samplesPerBeat(bpm: Int, sampleRate: Int): Double {
        val safeBpm = bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        return (60.0 * sampleRate.coerceAtLeast(8000)) / safeBpm.toDouble()
    }

    fun samplesPerBar(bpm: Int, sampleRate: Int, timeSignatureNumerator: Int): Double {
        return timeSignatureNumerator.coerceIn(2, 12) * samplesPerBeat(bpm, sampleRate)
    }

    fun barStartSample(
        barIndex: Int,
        bpm: Int,
        sampleRate: Int,
        timeSignatureNumerator: Int,
    ): Long {
        if (barIndex <= 0) return 0L
        return (barIndex.toDouble() * samplesPerBar(bpm, sampleRate, timeSignatureNumerator)).roundToLong()
    }

    fun beatStartSample(
        beatIndex: Long,
        bpm: Int,
        sampleRate: Int,
    ): Long {
        if (beatIndex <= 0L) return 0L
        return (beatIndex.toDouble() * samplesPerBeat(bpm, sampleRate)).roundToLong()
    }

    fun stepStartSample(
        globalStep: Long,
        bpm: Int,
        sampleRate: Int,
        timeSignatureNumerator: Int,
        swing: Float = 0f,
    ): Long {
        if (globalStep <= 0L) return 0L
        val spb = samplesPerBeat(bpm, sampleRate) / STEPS_PER_BEAT.toDouble()
        val base = globalStep.toDouble() * spb
        val stepInBeat = (globalStep % STEPS_PER_BEAT).toInt()
        val clampedSwing = swing.coerceIn(0f, 0.5f).toDouble()
        val swingOffset = if (stepInBeat % 2 == 1 && clampedSwing > 0.0001) {
            clampedSwing * 0.35 * spb
        } else {
            0.0
        }
        return (base + swingOffset).roundToLong()
    }

    fun sampleToBar(
        sampleIndex: Long,
        bpm: Int,
        sampleRate: Int,
        timeSignatureNumerator: Int,
    ): Int {
        if (sampleIndex <= 0L) return 0
        val spBar = samplesPerBar(bpm, sampleRate, timeSignatureNumerator)
        if (spBar <= 0.0) return 0
        return (sampleIndex.toDouble() / spBar).toInt().coerceAtLeast(0)
    }

    fun sampleToGlobalStep(
        sampleIndex: Long,
        bpm: Int,
        sampleRate: Int,
    ): Long {
        if (sampleIndex <= 0L) return 0L
        val spStep = samplesPerBeat(bpm, sampleRate) / STEPS_PER_BEAT.toDouble()
        if (spStep <= 0.0) return 0L
        return (sampleIndex.toDouble() / spStep).toLong().coerceAtLeast(0L)
    }
}

/**
 * Non-destructive, idempotent schema migrator from v1/v2 projects to v3 Arrangeur schema.
 * Original tracks, pattern banks, chords, mix, and audio clips are preserved intact.
 */
object ProjectSchemaMigrator {
    fun migrateToLatest(project: MusicProject): MusicProject {
        val safeBpm = project.bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        val safeTimeSig = project.timeSignatureNumerator.coerceIn(2, 12)
        val stepsPerBar = SongSampleClock.stepsPerBar(safeTimeSig)
        val safeSteps = project.sequencerStepCount.coerceIn(16, 64)
        val safeSections = if (project.arrangement.isNotEmpty()) {
            project.arrangement.mapIndexed { idx, sec ->
                sec.copy(
                    bars = sec.bars.coerceIn(1, 128),
                    energy = sec.energy.coerceIn(0.05f, 1.0f),
                    colorIndex = if (sec.colorIndex >= 0) sec.colorIndex else idx % 8,
                )
            }
        } else {
            listOf(
                ArrangementSection(
                    id = "sec_main_${project.id.take(6)}",
                    type = SectionType.MAIN,
                    label = "Main",
                    bars = 8,
                    energy = 0.85f,
                    activeTracks = project.tracks.map { it.type },
                    colorIndex = 2,
                )
            )
        }

        val tracks = if (project.arrangeTracks.isNotEmpty()) {
            project.arrangeTracks
        } else {
            buildDefaultArrangeTracks(project)
        }

        val totalBars = safeSections.sumOf { it.bars }.coerceAtLeast(4)
        val blocks = if (project.arrangeBlocks.isNotEmpty()) {
            project.arrangeBlocks
        } else {
            seedBlocksFromProject(
                project = project,
                arrangeTracks = tracks,
                sections = safeSections,
                stepsPerBar = stepsPerBar,
            )
        }

        val loopStart = project.arrangeLoopStartBar.coerceIn(0, (totalBars - 1).coerceAtLeast(0))
        val loopEnd = if (project.arrangeLoopEndBar <= loopStart) {
            totalBars.coerceAtLeast(loopStart + 1)
        } else {
            project.arrangeLoopEndBar.coerceIn(loopStart + 1, totalBars.coerceAtLeast(loopStart + 1))
        }

        return project.copy(
            schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
            bpm = safeBpm,
            timeSignatureNumerator = safeTimeSig,
            sequencerStepCount = safeSteps,
            arrangement = safeSections,
            arrangeTracks = tracks,
            arrangeBlocks = blocks,
            arrangeLoopStartBar = loopStart,
            arrangeLoopEndBar = loopEnd,
            arrangePlayheadBar = project.arrangePlayheadBar.coerceIn(0, totalBars),
        )
    }

    fun buildDefaultArrangeTracks(project: MusicProject): List<ArrangeProjectTrack> {
        val list = mutableListOf<ArrangeProjectTrack>()
        project.tracks.forEachIndexed { idx, trk ->
            val lane = ArrangeLaneKind.fromTrackType(trk.type)
            list += ArrangeProjectTrack(
                id = "atrk_${trk.type.name.lowercase()}",
                name = trk.name.ifBlank { trk.type.displayName },
                laneKind = lane,
                trackType = trk.type,
                muted = trk.muted,
                solo = trk.solo,
                locked = trk.locked,
                volume = trk.volume.coerceIn(0f, 1.2f),
                pan = trk.pan.coerceIn(-1f, 1f),
                colorIndex = idx % 9,
            )
        }
        list += ArrangeProjectTrack(
            id = "atrk_vocal_audio",
            name = "Vocal / Audio",
            laneKind = ArrangeLaneKind.VOCAL_AUDIO,
            trackType = null,
            muted = false,
            solo = false,
            locked = false,
            volume = 0.9f,
            pan = 0f,
            colorIndex = 9,
        )
        return list
    }

    private fun seedBlocksFromProject(
        project: MusicProject,
        arrangeTracks: List<ArrangeProjectTrack>,
        sections: List<ArrangementSection>,
        stepsPerBar: Int,
    ): List<ArrangeBlock> {
        val out = mutableListOf<ArrangeBlock>()
        val trackByType = arrangeTracks.filter { it.trackType != null }.associateBy { it.trackType!! }
        var cursorBar = 0
        sections.forEachIndexed { secIdx, sec ->
            val startStep = cursorBar * stepsPerBar
            val lenSteps = sec.bars * stepsPerBar
            val slot = when (sec.type) {
                SectionType.BUILD_UP -> PatternSlot.B
                SectionType.BREAKDOWN -> PatternSlot.C
                SectionType.SECOND_DROP -> PatternSlot.D
                else -> project.activePatternSlot
            }
            sec.activeTracks.forEach { tType ->
                val lane = trackByType[tType] ?: return@forEach
                val sourceTrack = project.tracks.firstOrNull { it.type == tType }
                val hasDrumContent = tType.isPercussive
                val hasNotes = (sourceTrack?.notes?.isNotEmpty() == true)
                if (!hasDrumContent && !hasNotes) return@forEach
                out += ArrangeBlock(
                    id = "blk_seed_${secIdx}_${tType.name.lowercase()}",
                    trackId = lane.id,
                    kind = if (tType.isPercussive) ArrangeBlockKind.PATTERN else ArrangeBlockKind.MIDI,
                    label = if (tType.isPercussive) "${sec.label} • Pat ${slot.label}" else "${sec.label} • ${tType.shortName}",
                    startStep = startStep,
                    lengthSteps = lenSteps,
                    sourcePatternSlot = if (tType.isPercussive) slot else null,
                    sourceTrackType = tType,
                    linkedGroupId = "grp_seed_${tType.name.lowercase()}_${slot.name.lowercase()}",
                    colorIndex = lane.colorIndex,
                )
            }
            cursorBar += sec.bars
        }
        val vocalLane = arrangeTracks.firstOrNull { it.laneKind == ArrangeLaneKind.VOCAL_AUDIO }
        if (vocalLane != null) {
            var audioStartStep = 0
            project.audioLoopClips.forEachIndexed { idx, clip ->
                val lenSteps = (clip.bars.coerceIn(1, 32) * stepsPerBar)
                out += ArrangeBlock(
                    id = "blk_audio_${clip.id}",
                    trackId = vocalLane.id,
                    kind = ArrangeBlockKind.AUDIO,
                    label = clip.label.ifBlank { "Audio ${idx + 1}" },
                    startStep = audioStartStep,
                    lengthSteps = lenSteps,
                    sourceClipId = clip.id,
                    gain = clip.volume.coerceIn(0f, 1.5f),
                    muted = clip.muted,
                    colorIndex = vocalLane.colorIndex,
                )
                audioStartStep += lenSteps
            }
        }
        return out
    }
}
