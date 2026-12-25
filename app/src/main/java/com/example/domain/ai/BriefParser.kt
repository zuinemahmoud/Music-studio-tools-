package com.example.domain.ai

import com.example.domain.model.MusicProjectPlan
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory

/**
 * Deterministic bilingual (FR/EN) musical brief parser.
 * Converts natural language prompts into a structured [MusicProjectPlan] offline
 * when no LLM is downloaded or when running in pure algorithmic mode.
 */
object BriefParser {

    fun parseToPlan(brief: String): MusicProjectPlan {
        val lower = brief.lowercase()

        val genre = when {
            "deep house" in lower -> "Deep House"
            "tech house" in lower -> "Tech House"
            "afro" in lower -> "Afro House"
            "uk garage" in lower || "2-step" in lower -> "UK Garage"
            "acid" in lower -> "Acid 4x4"
            "techno" in lower -> "Techno"
            "synthwave" in lower || "retro" in lower -> "Synthwave"
            "synthpop" in lower -> "Synthpop"
            "reggaeton" in lower || "dembow" in lower -> "Reggaeton"
            "bossa" in lower -> "Bossa Electronic"
            "lo-fi" in lower || "lofi" in lower -> "Lo-Fi Chill"
            "ambient" in lower || "atmospher" in lower -> "Ambient"
            "trap" in lower -> "Trap"
            "hip hop" in lower || "hip-hop" in lower -> "Hip-Hop"
            "jazz" in lower -> "Jazz Hop"
            "drum and bass" in lower || "dnb" in lower || "drum & bass" in lower -> "Drum & Bass"
            "cinematic" in lower || "film" in lower -> "Cinematic"
            else -> "Deep House"
        }

        val bpmMatch = Regex("""\b(\d{2,3})\s*bpm\b""", RegexOption.IGNORE_CASE).find(brief)
        val bpm = bpmMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(60, 200)
            ?: when (genre) {
                "Deep House" -> 124
                "Tech House" -> 128
                "Afro House" -> 122
                "UK Garage" -> 132
                "Acid 4x4", "Techno" -> 134
                "Synthwave" -> 108
                "Synthpop" -> 118
                "Reggaeton" -> 96
                "Bossa Electronic" -> 114
                "Lo-Fi Chill" -> 84
                "Ambient" -> 76
                "Trap" -> 140
                "Drum & Bass" -> 174
                "Cinematic" -> 92
                else -> 120
            }

        val keyRegex = Regex("""\b(?:en|in|key)?\s*([A-G][#b]?)\s*(minor|mineur|major|majeur|dorian|dorien|phrygian|harmonic\s*minor|min|maj)\b""", RegexOption.IGNORE_CASE)
        val keyMatch = keyRegex.find(brief)
        val key = keyMatch?.groupValues?.get(1)?.let { MusicalKey.parse(it) } ?: when (genre) {
            "Deep House" -> MusicalKey.F_SHARP
            "Synthwave" -> MusicalKey.A
            "Lo-Fi Chill" -> MusicalKey.D
            "Ambient" -> MusicalKey.C
            "Techno", "Acid 4x4" -> MusicalKey.G
            "Reggaeton" -> MusicalKey.C_SHARP
            else -> MusicalKey.F_SHARP
        }
        val scaleToken = keyMatch?.groupValues?.get(2)?.lowercase().orEmpty()
        val scale = when {
            "majeur" in scaleToken || "major" in scaleToken || scaleToken == "maj" -> MusicalScale.MAJOR
            "dorian" in scaleToken || "dorien" in scaleToken -> MusicalScale.DORIAN
            "phrygian" in scaleToken -> MusicalScale.PHRYGIAN
            "harmonic" in scaleToken -> MusicalScale.HARMONIC_MINOR
            else -> MusicalScale.MINOR
        }

        val mood = when {
            "hypnot" in lower -> "Hypnotic"
            "melanchol" in lower || "mélancol" in lower -> "Melancholic"
            "dark" in lower || "sombre" in lower -> "Dark"
            "uplift" in lower || "énerg" in lower || "energe" in lower -> "Energetic"
            "dream" in lower || "rêv" in lower || "chill" in lower -> "Dreamy"
            "organi" in lower -> "Organic"
            else -> "Hypnotic"
        }

        val title = when {
            "midnight" in lower || "nuit" in lower -> "Midnight Electronic Journey"
            genre == "Deep House" && key == MusicalKey.F_SHARP -> "Midnight Electronic Journey"
            else -> "$mood $genre in ${key.displayName}${if (scale == MusicalScale.MINOR) "m" else ""}"
        }

        val degrees = MusicTheory.progressionDegreesForGenre(genre, scale)
        val chords = degrees.map { MusicTheory.chordSymbolForDegree(key, scale, it, useSeventh = true) }

        val kick = when (genre) {
            "Deep House", "Tech House", "Techno", "Acid 4x4", "Reggaeton" -> listOf(0, 4, 8, 12)
            "Drum & Bass", "UK Garage" -> listOf(0, 10)
            "Bossa Electronic" -> listOf(0, 3, 4, 8, 11, 12)
            "Trap", "Hip-Hop" -> listOf(0, 7, 10, 14)
            "Lo-Fi Chill" -> listOf(0, 8, 11)
            "Ambient" -> listOf(0, 8)
            else -> listOf(0, 4, 8, 12)
        }
        val snare = when (genre) {
            "Ambient" -> listOf(12)
            "Trap" -> listOf(8)
            "Reggaeton" -> listOf(3, 6, 11, 14)
            else -> listOf(4, 12)
        }
        val hihat = when (genre) {
            "Deep House" -> listOf(2, 6, 10, 14)
            "Trap" -> listOf(0, 2, 4, 6, 7, 8, 10, 12, 14, 15)
            "Techno", "Acid 4x4" -> listOf(2, 6, 10, 14, 15)
            "Drum & Bass" -> (0..15).filter { it % 2 == 0 }
            else -> listOf(2, 6, 10, 14)
        }
        val perc = if ("organi" in lower || "perc" in lower) listOf(3, 6, 7, 11, 14, 15) else listOf(3, 7, 11, 15)

        val arpEnabled = !("no arp" in lower || "sans arp" in lower || genre == "Lo-Fi Chill")

        // Duration extraction (e.g. "120s", "90 sec", "2 min", "2m30", "3 minutes")
        val minSecMatch = Regex("""\b(\d)\s*m(?:in(?:utes?)?)?\s*(\d{1,2})?\b""", RegexOption.IGNORE_CASE).find(lower)
        val secMatch = Regex("""\b(\d{2,3})\s*(?:s|sec|secs|seconde|secondes|seconds)\b""", RegexOption.IGNORE_CASE).find(lower)
        val targetDurationSec = when {
            secMatch != null -> (secMatch.groupValues[1].toIntOrNull() ?: 0).coerceIn(24, 480)
            minSecMatch != null -> {
                val mins = minSecMatch.groupValues[1].toIntOrNull() ?: 0
                val secs = minSecMatch.groupValues[2].toIntOrNull() ?: 0
                (mins * 60 + secs).coerceIn(24, 480)
            }
            else -> 0
        }

        val (masterPreset, targetLufs, stereoWidth) = when {
            "club" in lower || "peak" in lower || "loud" in lower -> Triple("Peak Punch", -9.5f, 0.76f)
            "warm" in lower || "tape" in lower || "lofi" in lower || "lo-fi" in lower -> Triple("Warm Tape", -12.5f, 0.62f)
            "cinema" in lower || "ambient" in lower || "wide" in lower -> Triple("Wide Cinema", -14.0f, 0.88f)
            "streaming" in lower -> Triple("Streaming Balanced", -13.5f, 0.70f)
            else -> Triple("Club Transparent", if (genre == "Ambient") -14.0f else -10.8f, 0.68f)
        }

        val presetHints = buildMap<String, String> {
            if ("303" in lower || "acid" in lower) put(TrackType.MAIN_BASS.name, "inst_303")
            else if ("808" in lower) put(TrackType.SUB_BASS.name, "inst_808")
            else if ("reese" in lower) put(TrackType.MAIN_BASS.name, "inst_reese")
            if ("rhodes" in lower || "electric piano" in lower) put(TrackType.CHORDS.name, "inst_vinyl_rhodes")
            else if ("piano" in lower) put(TrackType.CHORDS.name, "inst_piano")
            else if ("organ" in lower) put(TrackType.CHORDS.name, "inst_organ")
            if ("supersaw" in lower || "trance" in lower) put(TrackType.MAIN_MELODY.name, "inst_supersaw")
            else if ("pluck" in lower) put(TrackType.MAIN_MELODY.name, "inst_pluck")
            else if ("kalimba" in lower) put(TrackType.MAIN_MELODY.name, "inst_kalimba")
            else if ("koto" in lower) put(TrackType.MAIN_MELODY.name, "inst_koto")
            if ("choir" in lower) put(TrackType.ATMOSPHERIC_PADS.name, "inst_choir")
            else if ("strings" in lower) put(TrackType.ATMOSPHERIC_PADS.name, "inst_strings")
            else if ("shimmer" in lower) put(TrackType.ATMOSPHERIC_PADS.name, "inst_shimmer")
        }

        val quickActions = listOf(
            "MORE_MELODIC",
            "MORE_RHYTHMIC",
            "RANDOM_CHORDS",
            if (masterPreset == "Peak Punch") "MASTER_WARM" else "MASTER_CLUB",
        )
        val ideas = listOf(
            "Tester une modulation ${key.displayName} ${scale.displayName} -> +2dB sur le groove",
            "Allonger ou raccourcir la structure (${if (targetDurationSec > 0) "${targetDurationSec}s" else "2:00"})",
            "Associer un sample de la bibliothèque aux percussions / hats",
        )

        return MusicProjectPlan(
            title = title,
            genre = genre,
            bpm = bpm,
            key = key.displayName,
            scale = scale.name,
            swing = when (genre) {
                "Deep House" -> 0.12f
                "Lo-Fi Chill", "Jazz Hop" -> 0.22f
                else -> 0.06f
            },
            mood = mood,
            chordProgression = chords,
            activeTracks = TrackType.entries.map { it.name },
            drumPatternKick = kick,
            drumPatternSnare = snare,
            drumPatternHiHat = hihat,
            drumPatternPerc = perc,
            bassDensity = if ("profonde" in lower || "deep" in lower || "bass" in lower) 0.72f else 0.56f,
            melodyDensity = if ("mélod" in lower || "melod" in lower) 0.68f else 0.52f,
            arpEnabled = arpEnabled,
            instrumentNotes = mapOf(
                TrackType.MAIN_BASS.name to "Analog Sub + Warm Saw",
                TrackType.PERCUSSIONS.name to if ("organi" in lower) "Organic Shaker & Wood" else "Crisp Perc Loop",
                TrackType.CHORDS.name to if ("analog" in lower) "Analog Poly Synth" else "Electric Keys",
            ),
            arrangementOrder = SectionType.entries.map { it.name },
            mixSidechain = if (genre.contains("House") || genre == "Techno") 0.55f else 0.22f,
            mixReverb = if (genre == "Ambient" || mood == "Dreamy") 0.45f else 0.28f,
            masteringTargetLufs = targetLufs,
            creativeRationale = "Parsed '$brief' into a validated $genre structure ($bpm BPM, ${key.displayName} ${scale.displayName}, $mood mood, $masterPreset).",
            allowedCommands = PlanSchemaValidator.ALLOWED_COMMANDS.toList(),
            targetDurationSec = targetDurationSec,
            presetAssignments = presetHints,
            stereoWidth = stereoWidth,
            masteringPreset = masterPreset,
            suggestedQuickActions = quickActions,
            creativeIdeas = ideas,
        )
    }
}
