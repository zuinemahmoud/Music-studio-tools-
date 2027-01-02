package com.example.domain.model

import com.squareup.moshi.JsonClass

enum class MusicalKey(val displayName: String, val semitoneOffset: Int) {
    C("C", 0),
    C_SHARP("C#", 1),
    D("D", 2),
    D_SHARP("D#", 3),
    E("E", 4),
    F("F", 5),
    F_SHARP("F#", 6),
    G("G", 7),
    G_SHARP("G#", 8),
    A("A", 9),
    A_SHARP("A#", 10),
    B("B", 11);

    companion object {
        fun parse(raw: String): MusicalKey? {
            val norm = raw.trim().uppercase()
                .replace("♯", "#")
                .replace("♭", "B")
                .replace("MIN", "")
                .replace("MAJ", "")
                .replace("MINOR", "")
                .replace("MAJOR", "")
                .trim()
            return when (norm) {
                "C" -> C
                "C#", "DB" -> C_SHARP
                "D" -> D
                "D#", "EB" -> D_SHARP
                "E", "FB" -> E
                "F", "E#" -> F
                "F#", "GB" -> F_SHARP
                "G" -> G
                "G#", "AB" -> G_SHARP
                "A" -> A
                "A#", "BB" -> A_SHARP
                "B", "CB" -> B
                else -> entries.firstOrNull { it.name == norm || it.displayName.equals(norm, true) }
            }
        }
    }
}

enum class MusicalScale(val displayName: String, val intervals: List<Int>) {
    MINOR("Minor", listOf(0, 2, 3, 5, 7, 8, 10)),
    MAJOR("Major", listOf(0, 2, 4, 5, 7, 9, 11)),
    DORIAN("Dorian", listOf(0, 2, 3, 5, 7, 9, 10)),
    PHRYGIAN("Phrygian", listOf(0, 1, 3, 5, 7, 8, 10)),
    LYDIAN("Lydian", listOf(0, 2, 4, 6, 7, 9, 11)),
    MIXOLYDIAN("Mixolydian", listOf(0, 2, 4, 5, 7, 9, 10)),
    LOCRIAN("Locrian", listOf(0, 1, 3, 5, 6, 8, 10)),
    HARMONIC_MINOR("Harmonic Minor", listOf(0, 2, 3, 5, 7, 8, 11)),
    MELODIC_MINOR("Melodic Minor", listOf(0, 2, 3, 5, 7, 9, 11)),
    PENTATONIC_MINOR("Minor Pentatonic", listOf(0, 3, 5, 7, 10)),
    PENTATONIC_MAJOR("Major Pentatonic", listOf(0, 2, 4, 7, 9)),
    BLUES("Blues", listOf(0, 3, 5, 6, 7, 10));

    companion object {
        fun parse(raw: String): MusicalScale? {
            val norm = raw.trim().uppercase().replace("-", "_").replace(" ", "_")
            return when {
                norm in listOf("MINOR", "MIN", "NATURAL_MINOR", "AEOLIAN") -> MINOR
                norm in listOf("MAJOR", "MAJ", "IONIAN") -> MAJOR
                norm == "DORIAN" -> DORIAN
                norm == "PHRYGIAN" -> PHRYGIAN
                norm == "LYDIAN" -> LYDIAN
                norm == "MIXOLYDIAN" -> MIXOLYDIAN
                norm == "LOCRIAN" -> LOCRIAN
                norm in listOf("HARMONIC_MINOR", "HARM_MIN") -> HARMONIC_MINOR
                norm in listOf("MELODIC_MINOR", "MEL_MIN") -> MELODIC_MINOR
                norm in listOf("PENTATONIC_MINOR", "MINOR_PENTATONIC", "PENTATONIC") -> PENTATONIC_MINOR
                norm in listOf("PENTATONIC_MAJOR", "MAJOR_PENTATONIC") -> PENTATONIC_MAJOR
                norm == "BLUES" -> BLUES
                else -> entries.firstOrNull { it.name == norm }
            }
        }
    }
}

enum class OscillatorWaveform(val label: String) {
    SINE("Sine"),
    TRIANGLE("Tri"),
    SAW("Saw"),
    SQUARE("Square"),
    PULSE("Pulse"),
    NOISE("Noise"),
    WAVETABLE("Wavetable"),
    FM("FM 2-Op"),
}

enum class FilterType(val label: String) {
    LOW_PASS("LP"),
    HIGH_PASS("HP"),
    BAND_PASS("BP"),
}

enum class TrackType(
    val displayName: String,
    val shortName: String,
    val defaultWaveform: OscillatorWaveform,
    val defaultOctave: Int,
    val isPercussive: Boolean = false,
) {
    DRUMS("Drums", "DRM", OscillatorWaveform.SINE, 2, isPercussive = true),
    PERCUSSIONS("Percussions", "PRC", OscillatorWaveform.TRIANGLE, 3, isPercussive = true),
    SUB_BASS("Sub Bass", "SUB", OscillatorWaveform.SINE, 1),
    MAIN_BASS("Main Bass", "BAS", OscillatorWaveform.SAW, 2),
    CHORDS("Chords", "CHD", OscillatorWaveform.TRIANGLE, 3),
    MAIN_MELODY("Main Melody", "MLD", OscillatorWaveform.SAW, 4),
    ARPEGGIATOR("Arpeggiator", "ARP", OscillatorWaveform.SQUARE, 4),
    ATMOSPHERIC_PADS("Atmospheric Pads", "PAD", OscillatorWaveform.SINE, 4),
    FX("FX & Risers", "FX", OscillatorWaveform.TRIANGLE, 5);

    companion object {
        fun parse(raw: String): TrackType? {
            val norm = raw.trim().uppercase().replace(" ", "_").replace("-", "_")
            return entries.firstOrNull {
                it.name == norm || it.displayName.uppercase().replace(" ", "_") == norm
            }
        }
    }
}

enum class DrumVoice(val label: String, val midiNote: Int, val group: String) {
    KICK("Kick", 36, "Core"),
    SNARE("Snare", 38, "Core"),
    CLAP("Clap", 39, "Core"),
    HI_HAT("Closed Hat", 42, "Hats"),
    OPEN_HAT("Open Hat", 46, "Hats"),
    RIDE("Ride", 51, "Cymbals"),
    CRASH("Crash", 49, "Cymbals"),
    TOM("Tom", 45, "Toms"),
    RIM("Rim", 37, "Perc"),
    SHAKER("Shaker", 70, "Perc"),
    CONGA("Conga", 63, "Perc"),
    BONGO("Bongo", 60, "Perc"),
    PERC("Perc", 56, "Perc"),
}

enum class SectionType(val label: String, val defaultBars: Int, val defaultEnergy: Float) {
    INTRO("Intro", 8, 0.28f),
    GROOVE_INTRO("Groove Intro", 8, 0.45f),
    MAIN("Main Section", 16, 0.72f),
    BUILD_UP("Build-up", 8, 0.85f),
    DROP("Drop", 16, 1.0f),
    BREAKDOWN("Breakdown", 8, 0.38f),
    SECOND_DROP("Second Drop", 16, 0.96f),
    OUTRO("Outro", 8, 0.22f),
}

enum class PatternSlot(val label: String) { A("A"), B("B"), C("C"), D("D") }

@JsonClass(generateAdapter = true)
data class DrumStepDetail(
    val active: Boolean = false,
    val velocity: Float = 0.82f,
    val probability: Int = 100, // 0..100 %
    val ratchet: Int = 1, // 1..4 repeats
    val flam: Boolean = false,
    val accent: Boolean = false,
    val microTimingMs: Int = 0, // -25..+25 ms
    val pan: Float = 0f, // -1..+1
)

enum class ModSource(val label: String, val labelFr: String) {
    LFO("LFO", "LFO"),
    ENV_ADSR("ADSR Env", "Enveloppe"),
    VELOCITY("Velocity", "Vélocité"),
    RANDOM_STEP("Step Rand", "Aléat. Step"),
}

enum class ModTarget(val label: String, val labelFr: String) {
    FILTER_CUTOFF("Cutoff", "Coupure"),
    FM_INDEX("FM Index", "Index FM"),
    WAVETABLE_POS("WT Morph", "Morph WT"),
    PITCH_CENTS("Pitch", "Pitch"),
    AMP_TREMOLO("Amp", "Amplitude"),
    PAN("Pan", "Panoramique"),
}

@JsonClass(generateAdapter = true)
data class ModMatrixRoute(
    val source: ModSource,
    val target: ModTarget,
    val amount: Float = 0.5f, // -1f..1f
)

@JsonClass(generateAdapter = true)
data class SynthPreset(
    val id: String,
    val name: String,
    val waveform: OscillatorWaveform,
    val attackMs: Int,
    val decayMs: Int,
    val sustain: Float,
    val releaseMs: Int,
    val filterCutoffHz: Float,
    val resonance: Float,
    val detuneCents: Float = 0f,
    val lfoRateHz: Float = 0f,
    val lfoDepth: Float = 0f,
    val filterType: FilterType = FilterType.LOW_PASS,
    val unisonVoices: Int = 1,
    val wavetablePos: Float = 0f,
    val fmRatio: Float = 2.0f,
    val fmIndex: Float = 0f,
    val modMatrix: List<ModMatrixRoute> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NoteEvent(
    val midiNote: Int,
    val startStep: Int,
    val durationSteps: Int,
    val velocity: Float = 0.8f,
    val expression: Float = 1.0f,
)

@JsonClass(generateAdapter = true)
data class ChordEvent(
    val symbol: String,
    val degree: Int,
    val startBar: Int,
    val durationBars: Int,
    val midiNotes: List<Int>,
)

@JsonClass(generateAdapter = true)
data class DrumPatternRow(
    val voice: DrumVoice,
    val steps: List<Boolean>, // 16, 32, or 64 steps
    val accentVelocity: List<Float>,
    val stepDetails: List<DrumStepDetail> = emptyList(),
    val locked: Boolean = false,
    val muted: Boolean = false,
    val solo: Boolean = false,
) {
    fun detailAt(index: Int): DrumStepDetail {
        if (index in stepDetails.indices) return stepDetails[index]
        val active = steps.getOrElse(index) { false }
        val vel = accentVelocity.getOrElse(index) { 0.8f }
        return DrumStepDetail(active = active, velocity = vel, accent = vel >= 0.92f)
    }

    fun normalizedDetails(targetLength: Int = steps.size.coerceAtLeast(16)): List<DrumStepDetail> {
        return List(targetLength) { idx -> detailAt(idx) }
    }
}

@JsonClass(generateAdapter = true)
data class DrumPatternBank(
    val slot: PatternSlot,
    val stepCount: Int = 16, // 16, 32, or 64
    val rows: List<DrumPatternRow> = emptyList(),
)

enum class ArpMode(val labelFr: String, val labelEn: String) {
    UP("Montant", "Up"),
    DOWN("Descendant", "Down"),
    UP_DOWN("Aller-retour", "Up-Down"),
    RANDOM("Aléatoire", "Random"),
}

enum class ArpRate(val label: String, val divisorSteps: Int) {
    EIGHTH("1/8", 2),
    SIXTEENTH("1/16", 1),
    EIGHTH_TRIPLET("1/8T", 2),
}

@JsonClass(generateAdapter = true)
data class ArpSettings(
    val enabled: Boolean = false,
    val mode: ArpMode = ArpMode.UP,
    val rate: ArpRate = ArpRate.SIXTEENTH,
    val octaves: Int = 1, // 1..3
    val gate: Float = 0.65f, // 0.15..1.0
    val strumMs: Int = 0, // 0..80 ms chord strum offset
)

@JsonClass(generateAdapter = true)
data class TrackModel(
    val id: String,
    val type: TrackType,
    val name: String,
    val preset: SynthPreset,
    val volume: Float = 0.78f,
    val pan: Float = 0f,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val locked: Boolean = false,
    val reverbSend: Float = 0.2f,
    val delaySend: Float = 0.1f,
    val notes: List<NoteEvent> = emptyList(),
    val drumRows: List<DrumPatternRow> = emptyList(),
    val samplePack: String = "Internal Analog DSP",
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val cutoffAutomation: List<Float> = emptyList(),
    // V2.4 Arp, Strum & Send Automation (backwards-compatible defaults)
    val arp: ArpSettings = ArpSettings(),
    val volumeAutomation: List<Float> = emptyList(),
    val reverbSendAutomation: List<Float> = emptyList(),
    val delaySendAutomation: List<Float> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ArrangementSection(
    val id: String,
    val type: SectionType,
    val label: String,
    val bars: Int,
    val energy: Float,
    val activeTracks: List<TrackType>,
    val filterSweep: Boolean = false,
    val colorIndex: Int = -1,
)

@JsonClass(generateAdapter = true)
data class MixSettings(
    val stereoWidth: Float = 0.65f,
    val lowCutHz: Float = 28f,
    val reverbMix: Float = 0.24f,
    val delayMix: Float = 0.0f,
    val delayFeedback: Float = 0.30f,
    val delayDivision: String = "1/8D",
    val masterEqLowDb: Float = 0.0f,
    val masterEqMidDb: Float = 0.0f,
    val masterEqHighDb: Float = 0.0f,
    val sidechainAmount: Float = 0.45f,
    val chorusDepth: Float = 0.15f,
    val distortionDrive: Float = 0.05f,
    // V2.4 Extra analog & lo-fi DSP FX (backwards-compatible defaults)
    val bitcrushDepth: Float = 0.0f,
    val bitcrushDownsample: Int = 1,
    val phaserDepth: Float = 0.0f,
    val phaserRateHz: Float = 0.6f,
    val tapeWobbleDepth: Float = 0.0f,
    // V2.5 Dedicated Master Bus Compressor & Brickwall Limiter
    val compEnabled: Boolean = false,
    val compThresholdDb: Float = -14.0f,
    val compRatio: Float = 3.0f,
    val compMakeupDb: Float = 2.0f,
    val limiterCeilingDb: Float = -0.3f,
    val notes: String = "Clean headroom at -6 dBFS prior to mastering",
)

@JsonClass(generateAdapter = true)
data class MasteringSettings(
    val targetLufs: Float = -11.5f,
    val limiterCeilingDb: Float = -0.3f,
    val warmSaturation: Float = 0.18f,
    val compressorRatio: Float = 2.5f,
    val presetName: String = "Club Transparent",
)

@JsonClass(generateAdapter = true)
data class AudioLoopClip(
    val id: String,
    val label: String = "Vocal Loop",
    val filePath: String,
    val bars: Int = 2,
    val recordedBpm: Int = 120,
    val sampleRate: Int = 44100,
    val volume: Float = 0.85f,
    val muted: Boolean = false,
    val pitchCorrectionAmount: Float = 0f,
    val doublerAmount: Float = 0f,
    val createdAtMs: Long = System.currentTimeMillis(),
    val name: String = label,
)

@JsonClass(generateAdapter = true)
data class MusicProject(
    val id: String,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val title: String,
    val genre: String,
    val promptBrief: String,
    val bpm: Int,
    val rootKey: MusicalKey,
    val scale: MusicalScale,
    val swing: Float = 0.08f,
    val randomSeed: Long = 42L,
    val chords: List<ChordEvent>,
    val tracks: List<TrackModel>,
    val arrangement: List<ArrangementSection>,
    val mix: MixSettings = MixSettings(),
    val mastering: MasteringSettings = MasteringSettings(),
    val script: String = "",
    val versionNumber: Int = 1,
    val updatedAtMs: Long = System.currentTimeMillis(),
    // V2 Sequencer extensions (backwards compatible defaults)
    val sequencerStepCount: Int = 16, // 16, 32, or 64
    val activePatternSlot: PatternSlot = PatternSlot.A,
    val patternBanks: List<DrumPatternBank> = emptyList(),
    val patternChain: List<PatternSlot> = listOf(PatternSlot.A, PatternSlot.A, PatternSlot.B, PatternSlot.A),
    val timeSignatureNumerator: Int = 4,
    val humanizeAmount: Float = 0.1f,
    val favorite: Boolean = false,
    // V2.1 Audio engine & ergonomics fields (backwards compatible defaults)
    val patternChainEnabled: Boolean = false,
    val patternChainRepeats: Int = 1,
    val arrangementPlaybackEnabled: Boolean = false,
    val masterGain: Float = 0.92f,
    val loopStartStep: Int = 0,
    val loopEndStep: Int = 16,
    // V2.5 Organization metadata
    val tags: List<String> = emptyList(),
    // V2.7 Live Audio Loop Recording & Metronome
    val audioLoopClips: List<AudioLoopClip> = emptyList(),
    val metronomeEnabled: Boolean = false,
    val countInEnabled: Boolean = true,
    // V3.0 Arrangeur Timeline (Lot 1 — non-destructive song timeline)
    val arrangeTracks: List<ArrangeProjectTrack> = emptyList(),
    val arrangeBlocks: List<ArrangeBlock> = emptyList(),
    val arrangePlaybackMode: Boolean = false,
    val arrangeLoopZoneEnabled: Boolean = false,
    val arrangeLoopStartBar: Int = 0,
    val arrangeLoopEndBar: Int = 8,
    val arrangePlayheadBar: Int = 0,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 3
        const val MIN_BPM = 60
        const val MAX_BPM = 200
    }

    val totalBars: Int get() = arrangement.sumOf { it.bars }

    val durationSeconds: Int
        get() = ((totalBars * timeSignatureNumerator.toDouble()) / bpm.coerceAtLeast(1) * 60.0).toInt()
}

@JsonClass(generateAdapter = true)
data class ProjectSnapshot(
    val id: String,
    val projectId: String,
    val versionNumber: Int,
    val label: String,
    val reason: String,
    val sourceMode: String,
    val timestampMs: Long,
    val project: MusicProject,
)

@JsonClass(generateAdapter = true)
data class MusicProjectPlan(
    val schemaVersion: Int = MusicProject.CURRENT_SCHEMA_VERSION,
    val title: String,
    val genre: String,
    val bpm: Int,
    val key: String,
    val scale: String,
    val swing: Float = 0.08f,
    val mood: String = "Hypnotic",
    val chordProgression: List<String>,
    val activeTracks: List<String>,
    val drumPatternKick: List<Int>,
    val drumPatternSnare: List<Int>,
    val drumPatternHiHat: List<Int>,
    val drumPatternPerc: List<Int> = emptyList(),
    val bassDensity: Float = 0.6f,
    val melodyDensity: Float = 0.55f,
    val arpEnabled: Boolean = true,
    val instrumentNotes: Map<String, String> = emptyMap(),
    val arrangementOrder: List<String>,
    val mixSidechain: Float = 0.45f,
    val mixReverb: Float = 0.25f,
    val masteringTargetLufs: Float = -11.5f,
    val creativeRationale: String = "",
    val allowedCommands: List<String> = emptyList(),
    val targetDurationSec: Int = 0, // 0 = default section bar lengths; >0 scales arrangement to target duration
    val presetAssignments: Map<String, String> = emptyMap(), // TrackType.name -> SynthPreset id
    val stereoWidth: Float = 0.65f,
    val masteringPreset: String = "Club Transparent",
    val suggestedQuickActions: List<String> = emptyList(),
    val creativeIdeas: List<String> = emptyList(),
)
