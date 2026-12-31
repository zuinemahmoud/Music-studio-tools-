package com.example.domain.music

import com.example.domain.model.ChordEvent
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import kotlin.random.Random

data class ChordProgressionIdea(
    val id: String,
    val name: String,
    val style: String,
    val degrees: List<Int>,
    val descriptionFr: String,
    val descriptionEn: String,
    val chords: List<ChordEvent>,
)

object ChordProgressionGenerator {
    val styles: List<String> = listOf(
        "Deep House",
        "Techno",
        "Lo-Fi",
        "Synthwave",
        "Neo-Soul / Pop",
        "Epic",
        "Afro / Amapiano",
        "Phonk / Trap Dark",
        "French Touch",
        "Ambient Cinema",
    )

    private data class Template(
        val name: String,
        val style: String,
        val degrees: List<Int>,
        val descFr: String,
        val descEn: String,
    )

    private val templates = listOf(
        Template("Velvet Groove", "Deep House", listOf(0, 5, 3, 4), "Warm classic i–VI–iv–v club tension", "Warm classic i–VI–iv–v club tension"),
        Template("Midnight Pool", "Deep House", listOf(0, 3, 6, 2), "Hypnotic floating 4-chord cycle", "Hypnotic floating 4-chord cycle"),
        Template("Warehouse Pulse", "Techno", listOf(0, 0, 5, 6), "Minimal pedal root driving the sub", "Minimal pedal root driving the sub"),
        Template("Dark Berlin", "Techno", listOf(0, 1, 6, 0), "Phrygian-leaning hypnotic tension", "Phrygian-leaning hypnotic tension"),
        Template("Melodic Horizon", "Techno", listOf(0, 5, 6, 3), "Soaring emotional peak-time lift", "Soaring emotional peak-time lift"),
        Template("Rainy Tape", "Lo-Fi", listOf(1, 4, 0, 5), "Jazzy ii–V–I–vi turnaround", "Jazzy ii–V–I–vi turnaround"),
        Template("Coffee Study", "Lo-Fi", listOf(3, 4, 0, 2), "Soft nostalgic warmth", "Soft nostalgic warmth"),
        Template("Neon Highway", "Synthwave", listOf(0, 5, 2, 6), "Iconic retro 80s anthem arc", "Iconic retro 80s anthem arc"),
        Template("VHS Sunset", "Synthwave", listOf(5, 3, 0, 4), "Bright wistful arpeggio bed", "Bright wistful arpeggio bed"),
        Template("Golden Hour", "Neo-Soul / Pop", listOf(0, 4, 5, 3), "Open uplifting chorus lift", "Open uplifting chorus lift"),
        Template("Silk Cadence", "Neo-Soul / Pop", listOf(3, 2, 1, 0), "Smooth descending pocket", "Smooth descending pocket"),
        Template("Starlight Rise", "Epic", listOf(0, 3, 5, 2), "Wide cinematic storytelling", "Wide cinematic storytelling"),
        Template("Titan March", "Epic", listOf(0, 6, 5, 4), "Bold descending trailer build", "Bold descending trailer build"),
        Template("Lagos Sunset", "Afro / Amapiano", listOf(0, 5, 4, 3), "Warm syncopated log-drum groove", "Warm syncopated log-drum groove"),
        Template("Amapiano Velvet", "Afro / Amapiano", listOf(3, 4, 5, 0), "Deep uplifting soulful cadence", "Deep uplifting soulful cadence"),
        Template("Memphis Drift", "Phonk / Trap Dark", listOf(0, 1, 0, 5), "Dark phrygian half-step menace", "Dark phrygian half-step menace"),
        Template("Parisian Filter", "French Touch", listOf(1, 4, 0, 3), "Classic disco-house octave bounce", "Classic disco-house octave bounce"),
        Template("Horizon Glass", "Ambient Cinema", listOf(0, 2, 5, 4), "Floating luminous suspended motion", "Floating luminous suspended motion"),
    )

    fun generateIdeas(
        rootKey: MusicalKey,
        scale: MusicalScale,
        styleFilter: String? = null,
        useSeventh: Boolean = true,
        seed: Long = 42L,
        barsPerChord: Int = 2,
    ): List<ChordProgressionIdea> {
        val pool = if (styleFilter.isNullOrBlank() || styleFilter == "All") {
            templates
        } else {
            templates.filter { it.style.equals(styleFilter, ignoreCase = true) }.ifEmpty { templates }
        }
        val rng = Random(seed)
        val ordered = pool.shuffled(rng)
        val extra = if (ordered.size < 3 && styleFilter != null && styleFilter != "All") {
            // Add a varied inversion/degree rotation of the same style so the user always sees fresh options
            pool.map { tpl ->
                val rotated = tpl.degrees.drop(1) + tpl.degrees.first()
                tpl.copy(name = "${tpl.name} Alt", degrees = rotated)
            }.shuffled(rng)
        } else emptyList()

        val selected = (ordered + extra).take(4)
        return selected.mapIndexed { idx, tpl ->
            val chords = tpl.degrees.mapIndexed { barIdx, rawDeg ->
                val deg = rawDeg.coerceIn(0, (scale.intervals.size - 1).coerceAtLeast(0))
                ChordEvent(
                    symbol = MusicTheory.chordSymbolForDegree(rootKey, scale, deg, useSeventh = useSeventh),
                    degree = deg,
                    startBar = barIdx * barsPerChord,
                    durationBars = barsPerChord,
                    midiNotes = MusicTheory.buildChordMidi(rootKey, scale, deg, octave = 3, useSeventh = useSeventh),
                )
            }
            val descFr = when (tpl.name.removeSuffix(" Alt")) {
                "Velvet Groove" -> "Progression club chaleureuse i–VI–iv–v"
                "Midnight Pool" -> "Cycle hypnotique flottant à 4 accords"
                "Warehouse Pulse" -> "Basse pédale minimaliste pour groove techno"
                "Dark Berlin" -> "Tension phrygienne sombre et hypnotique"
                "Melodic Horizon" -> "Montée émotionnelle peak-time"
                "Rainy Tape" -> "Cadence jazz ii–V–I–vi douce et feutrée"
                "Coffee Study" -> "Couleurs nostalgiques idéales pour lo-fi"
                "Neon Highway" -> "Arc rétro synthwave années 80"
                "VHS Sunset" -> "Nappe mélancolique lumineuse pour arpèges"
                "Golden Hour" -> "Refrain lumineux et ouvert"
                "Silk Cadence" -> "Descente harmonique fluide neo-soul"
                "Starlight Rise" -> "Ampleur cinématique grand format"
                "Lagos Sunset" -> "Groove Afro / Amapiano chaleureux"
                "Amapiano Velvet" -> "Cadence soul profonde pour log-drum"
                "Memphis Drift" -> "Tension phrygienne sombre Phonk / Trap"
                "Parisian Filter" -> "Rebond disco-house French Touch"
                "Horizon Glass" -> "Mouvement suspendu lumineux et ambiant"
                else -> "Progression épique descendante"
            }
            ChordProgressionIdea(
                id = "${tpl.style}_${idx}_${seed}",
                name = tpl.name,
                style = tpl.style,
                degrees = tpl.degrees,
                descriptionFr = descFr,
                descriptionEn = tpl.descEn,
                chords = chords,
            )
        }
    }
}
