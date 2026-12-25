package com.example.domain.music

import com.example.domain.model.ChordEvent
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import kotlin.math.pow

object MusicTheory {
    private val NOTE_NAMES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun midiToFrequency(midiNote: Int): Double {
        return 440.0 * 2.0.pow((midiNote - 69) / 12.0)
    }

    fun midiToName(midiNote: Int): String {
        val noteIndex = ((midiNote % 12) + 12) % 12
        val octave = (midiNote / 12) - 1
        return "${NOTE_NAMES[noteIndex]}$octave"
    }

    fun scaleNotes(rootKey: MusicalKey, scale: MusicalScale, octave: Int): List<Int> {
        val base = (octave + 1) * 12 + rootKey.semitoneOffset
        return scale.intervals.map { base + it }
    }

    fun buildChordMidi(rootKey: MusicalKey, scale: MusicalScale, degreeIndex: Int, octave: Int, useSeventh: Boolean = true): List<Int> {
        val size = scale.intervals.size
        val baseMidi = (octave + 1) * 12 + rootKey.semitoneOffset
        fun degreeMidi(deg: Int): Int {
            val wrapped = ((deg % size) + size) % size
            val octShift = Math.floorDiv(deg, size)
            return baseMidi + scale.intervals[wrapped] + (octShift * 12)
        }
        val notes = mutableListOf(
            degreeMidi(degreeIndex),
            degreeMidi(degreeIndex + 2),
            degreeMidi(degreeIndex + 4),
        )
        if (useSeventh && size >= 7) {
            notes.add(degreeMidi(degreeIndex + 6))
        }
        return notes
    }

    fun chordSymbolForDegree(rootKey: MusicalKey, scale: MusicalScale, degreeIndex: Int, useSeventh: Boolean = true): String {
        val notes = buildChordMidi(rootKey, scale, degreeIndex, octave = 3, useSeventh = useSeventh)
        if (notes.size < 3) return rootKey.displayName
        val rootName = NOTE_NAMES[((notes[0] % 12) + 12) % 12]
        val thirdInterval = notes[1] - notes[0]
        val fifthInterval = notes[2] - notes[0]
        val baseQuality = when {
            thirdInterval == 3 && fifthInterval == 6 -> "dim"
            thirdInterval == 3 -> "m"
            thirdInterval == 4 && fifthInterval == 8 -> "aug"
            else -> ""
        }
        val seventhSuffix = if (notes.size >= 4) {
            when (notes[3] - notes[0]) {
                10 -> "7"
                11 -> if (baseQuality == "m") "mMaj7" else "maj7"
                else -> ""
            }
        } else ""
        return if (seventhSuffix == "mMaj7") "${rootName}mMaj7" else "$rootName$baseQuality$seventhSuffix"
    }

    fun parseChordSymbolToMidi(symbol: String, fallbackKey: MusicalKey, fallbackScale: MusicalScale, degreeIndex: Int, octave: Int = 3): List<Int> {
        val trimmed = symbol.trim()
        val match = Regex("^([A-Ga-g][#b]?)(.*)$").find(trimmed)
            ?: return buildChordMidi(fallbackKey, fallbackScale, degreeIndex, octave)
        val rootToken = match.groupValues[1]
        val quality = match.groupValues[2].lowercase()
        val key = MusicalKey.parse(rootToken) ?: fallbackKey
        val rootMidi = (octave + 1) * 12 + key.semitoneOffset
        val intervals = when {
            quality.contains("dim7") -> listOf(0, 3, 6, 9)
            quality.contains("dim") -> listOf(0, 3, 6)
            quality.contains("aug7") -> listOf(0, 4, 8, 10)
            quality.contains("aug") -> listOf(0, 4, 8)
            quality.contains("maj9") -> listOf(0, 4, 7, 11, 14)
            quality.contains("m9") || quality.contains("min9") -> listOf(0, 3, 7, 10, 14)
            quality.contains("add9") -> listOf(0, 4, 7, 14)
            quality.contains("11") -> listOf(0, 3, 7, 10, 14, 17)
            quality.contains("m7") || quality.contains("min7") -> listOf(0, 3, 7, 10)
            quality.contains("maj7") -> listOf(0, 4, 7, 11)
            quality.contains("sus2") -> listOf(0, 2, 7)
            quality.contains("sus4") -> listOf(0, 5, 7)
            quality.startsWith("m") && !quality.startsWith("maj") -> listOf(0, 3, 7)
            quality.contains("9") -> listOf(0, 4, 7, 10, 14)
            quality.contains("7") -> listOf(0, 4, 7, 10)
            else -> listOf(0, 4, 7)
        }
        return intervals.map { rootMidi + it }
    }

    fun invertChord(midiNotes: List<Int>, inversion: Int): List<Int> {
        if (midiNotes.size < 2 || inversion == 0) return midiNotes
        val list = midiNotes.sorted().toMutableList()
        val steps = inversion.coerceIn(0, list.size - 1)
        repeat(steps) {
            val lowest = list.removeAt(0)
            list.add((lowest + 12).coerceAtMost(96))
        }
        return list.sorted()
    }

    fun progressionDegreesForGenre(genre: String, scale: MusicalScale): List<Int> {
        val g = genre.lowercase()
        return when {
            "uk garage" in g || "2-step" in g -> listOf(0, 3, 5, 4)
            "afro" in g || "tribal" in g -> listOf(0, 6, 3, 4)
            "reggaeton" in g || "dembow" in g -> listOf(0, 5, 2, 6)
            "bossa" in g -> listOf(0, 1, 4, 0)
            "deep house" in g || "house" in g -> listOf(0, 5, 3, 4)
            "melodic techno" in g -> listOf(0, 5, 6, 3)
            "acid" in g || "techno" in g || "minimal" in g -> listOf(0, 0, 5, 6)
            "breakbeat" in g || "dnb" in g || "drum & bass" in g -> listOf(0, 2, 5, 6)
            "synthwave" in g || "synthpop" in g || "retro" in g -> listOf(0, 5, 2, 6)
            "lo-fi" in g || "lofi" in g || "jazz" in g -> listOf(1, 4, 0, 5)
            "ambient" in g || "cinematic" in g -> listOf(0, 3, 5, 2)
            "trap" in g || "hip" in g -> listOf(0, 5, 6, 0)
            scale == MusicalScale.MAJOR -> listOf(0, 4, 5, 3)
            scale == MusicalScale.DORIAN -> listOf(0, 3, 0, 4)
            scale == MusicalScale.PHRYGIAN -> listOf(0, 1, 6, 0)
            else -> listOf(0, 5, 2, 6)
        }
    }

    fun buildChordEvents(
        rootKey: MusicalKey,
        scale: MusicalScale,
        degrees: List<Int>,
        customSymbols: List<String> = emptyList(),
        barsPerChord: Int = 2,
    ): List<ChordEvent> {
        return if (customSymbols.isNotEmpty()) {
            customSymbols.take(8).mapIndexed { index, symbol ->
                val deg = degrees.getOrElse(index % degrees.size) { index % scale.intervals.size }
                ChordEvent(
                    symbol = symbol.trim(),
                    degree = deg,
                    startBar = index * barsPerChord,
                    durationBars = barsPerChord,
                    midiNotes = parseChordSymbolToMidi(symbol, rootKey, scale, deg, octave = 3),
                )
            }
        } else {
            degrees.mapIndexed { index, deg ->
                ChordEvent(
                    symbol = chordSymbolForDegree(rootKey, scale, deg, useSeventh = true),
                    degree = deg,
                    startBar = index * barsPerChord,
                    durationBars = barsPerChord,
                    midiNotes = buildChordMidi(rootKey, scale, deg, octave = 3, useSeventh = true),
                )
            }
        }
    }

    fun quantizeToScale(midiNote: Int, rootKey: MusicalKey, scale: MusicalScale): Int {
        val pc = ((midiNote - rootKey.semitoneOffset) % 12 + 12) % 12
        val closest = scale.intervals.minByOrNull { interval ->
            val diff = kotlin.math.abs(interval - pc)
            minOf(diff, 12 - diff)
        } ?: 0
        val delta = closest - pc
        return (midiNote + delta).coerceIn(24, 96)
    }

    fun isInScale(midiNote: Int, rootKey: MusicalKey, scale: MusicalScale): Boolean {
        val pc = ((midiNote - rootKey.semitoneOffset) % 12 + 12) % 12
        return pc in scale.intervals
    }

    data class HarmonicCoherenceReport(
        val scorePercent: Int,
        val totalNotes: Int,
        val outOfKeyNotes: Int,
        val summary: String,
    )

    fun validateHarmonicCoherence(project: com.example.domain.model.MusicProject): HarmonicCoherenceReport {
        val melodicNotes = project.tracks
            .filter { !it.type.isPercussive && it.type != com.example.domain.model.TrackType.FX }
            .flatMap { it.notes }
        if (melodicNotes.isEmpty()) {
            return HarmonicCoherenceReport(100, 0, 0, "No melodic notes to validate.")
        }
        val outOfKey = melodicNotes.count { !isInScale(it.midiNote, project.rootKey, project.scale) }
        val score = (((melodicNotes.size - outOfKey).toDouble() / melodicNotes.size) * 100.0).toInt().coerceIn(0, 100)
        val summary = if (outOfKey == 0) {
            "100% in key (${project.rootKey.displayName} ${project.scale.displayName})"
        } else {
            "$outOfKey/${melodicNotes.size} notes outside ${project.rootKey.displayName} ${project.scale.displayName} — tap Fix Key"
        }
        return HarmonicCoherenceReport(score, melodicNotes.size, outOfKey, summary)
    }

    fun quantizeProjectToScale(project: com.example.domain.model.MusicProject): com.example.domain.model.MusicProject {
        return project.copy(
            tracks = project.tracks.map { track ->
                if (track.type.isPercussive || track.locked || track.type == com.example.domain.model.TrackType.FX) track
                else track.copy(
                    notes = track.notes.map { n ->
                        n.copy(midiNote = quantizeToScale(n.midiNote, project.rootKey, project.scale))
                    }
                )
            },
            updatedAtMs = System.currentTimeMillis(),
        )
    }
}
