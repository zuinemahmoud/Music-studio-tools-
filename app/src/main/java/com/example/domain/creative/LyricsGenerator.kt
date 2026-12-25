package com.example.domain.creative

import com.example.domain.model.LyricsDocument
import com.example.domain.model.LyricsSection
import java.util.UUID
import kotlin.random.Random

/**
 * Offline deterministic multilingual Lyrics Generator (Français, English, العربية).
 * Creates original, non-copyrighted lyric structures adapted to BPM syllable density,
 * topic, emotion, rhyme scheme, and song sections.
 */
object LyricsGenerator {

    val supportedLanguages = listOf("Français", "English", "العربية")
    val emotions = listOf("Hypnotic", "Melancholic", "Euphoric", "Hopeful", "Nocturnal", "Energetic", "Uplifting", "Atmospheric", "Raw")
    val rhymeSchemes = listOf("AABB", "ABAB", "Free")

    private val rhymeBankFr = mapOf(
        "nuit" to listOf("luit", "fuit", "bruit", "suit", "minuit"),
        "cœur" to listOf("lueur", "chaleur", "douceur", "fleur", "ailleurs"),
        "ciel" to listOf("miel", "éternel", "appel", "réel", "arc-en-ciel"),
        "son" to listOf("horizon", "frisson", "chanson", "saison", "raison"),
        "temps" to listOf("vent", "instant", "mouvement", "souvent", "présent"),
        "rêve" to listOf("s'élève", "trêve", "grève", "sève", "achève"),
        "flamme" to listOf("âme", "lame", "calme", "drame", "trame"),
        "onde" to listOf("monde", "profonde", "seconde", "abonde", "gronde"),
        "étoile" to listOf("voile", "toile", "dévoile", "moelle"),
    )

    private val rhymeBankEn = mapOf(
        "night" to listOf("light", "bright", "flight", "sight", "midnight"),
        "sound" to listOf("ground", "bound", "around", "found", "profound"),
        "heart" to listOf("start", "apart", "part", "art", "spark"),
        "sky" to listOf("high", "fly", "by", "sigh", "horizon"),
        "time" to listOf("rhyme", "climb", "shine", "line", "sign"),
        "fire" to listOf("higher", "desire", "wire", "choir", "inspire"),
        "dream" to listOf("stream", "beam", "glow", "gleam", "theme"),
        "wave" to listOf("save", "brave", "crave", "rave", "fade"),
        "soul" to listOf("whole", "glow", "control", "flow", "goal"),
    )

    private val rhymeBankAr = mapOf(
        "ليل" to listOf("جميل", "طويل", "سبيل", "دليل", "نخيل"),
        "نور" to listOf("سطور", "شعور", "عبور", "سرور", "حضور"),
        "قلب" to listOf("درب", "قرب", "عذب", "حب", "صعب"),
        "حلم" to listOf("نجم", "رسم", "عزم", "سلم", "نغم"),
        "بحر" to listOf("فجر", "سحر", "قمر", "سفر", "عمر"),
        "صوت" to listOf("سكوت", "يفوت", "بيوت", "ثبوت", "نوت"),
    )

    fun suggestRhymes(word: String, language: String): List<String> {
        val clean = word.trim().lowercase()
        val bank = when (language) {
            "Français" -> rhymeBankFr
            "العربية" -> rhymeBankAr
            else -> rhymeBankEn
        }
        return bank[clean]
            ?: bank.entries.firstOrNull { (k, vals) -> clean in vals || k.contains(clean) }?.let { listOf(it.key) + it.value }
            ?: bank.values.first()
    }

    fun generate(
        projectId: String,
        title: String,
        language: String,
        topic: String,
        emotion: String,
        genre: String,
        rhymeScheme: String,
        bpm: Int,
        complexity: String,
        verseCount: Int = 2,
        includeBridge: Boolean = true,
        includeOutro: Boolean = true,
        seed: Long = System.currentTimeMillis(),
    ): LyricsDocument {
        val rng = Random(seed)
        val cleanTopic = topic.trim().ifBlank { if (language == "Français") "la lumière nocturne" else if (language == "العربية") "ضوء المدينة" else "midnight lights" }
        val sections = mutableListOf<LyricsSection>()

        repeat(verseCount.coerceIn(1, 4)) { idx ->
            sections.add(
                LyricsSection(
                    id = "sec_v${idx + 1}",
                    label = "Verse ${idx + 1}",
                    lines = buildLines(language, "verse", cleanTopic, emotion, bpm, rng),
                )
            )
            if (idx == 0) {
                sections.add(
                    LyricsSection(
                        id = "sec_ch1",
                        label = "Chorus",
                        lines = buildLines(language, "chorus", cleanTopic, emotion, bpm, rng),
                    )
                )
            }
        }
        if (includeBridge) {
            sections.add(
                LyricsSection(
                    id = "sec_br",
                    label = "Bridge",
                    lines = buildLines(language, "bridge", cleanTopic, emotion, bpm, rng),
                )
            )
        }
        sections.add(
            LyricsSection(
                id = "sec_ch2",
                label = "Final Chorus",
                lines = sections.firstOrNull { it.label == "Chorus" }?.lines
                    ?: buildLines(language, "chorus", cleanTopic, emotion, bpm, rng),
            )
        )
        if (includeOutro) {
            sections.add(
                LyricsSection(
                    id = "sec_outro",
                    label = "Outro",
                    lines = buildLines(language, "outro", cleanTopic, emotion, bpm, rng).take(2),
                )
            )
        }

        return LyricsDocument(
            id = "lyr_${UUID.randomUUID().toString().take(8)}",
            projectId = projectId,
            title = title.ifBlank { "Untitled Lyrics" },
            language = language,
            topic = cleanTopic,
            emotion = emotion,
            genre = genre,
            rhymeScheme = rhymeScheme,
            bpmTarget = bpm.coerceIn(60, 200),
            complexity = complexity,
            sections = sections,
        )
    }

    fun regenerateSection(doc: LyricsDocument, sectionId: String, seed: Long = System.currentTimeMillis()): LyricsDocument {
        val rng = Random(seed)
        return doc.copy(
            sections = doc.sections.map { sec ->
                if (sec.id != sectionId) sec
                else sec.copy(
                    lines = buildLines(
                        language = doc.language,
                        kind = sec.label.lowercase(),
                        topic = doc.topic,
                        emotion = doc.emotion,
                        bpm = doc.bpmTarget,
                        rng = rng,
                    ).let { if (sec.label == "Outro") it.take(2) else it }
                )
            },
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    fun estimateSyllablesPerLine(bpm: Int): String = when {
        bpm >= 135 -> "6–8 syllables (punchy fast phrasing)"
        bpm >= 115 -> "7–10 syllables (club groove pocket)"
        bpm >= 90 -> "8–12 syllables (relaxed melodic flow)"
        else -> "6–14 syllables (spacious ambient delivery)"
    }

    private fun buildLines(
        language: String,
        kind: String,
        topic: String,
        emotion: String,
        bpm: Int,
        rng: Random,
    ): List<String> {
        val fastCue = bpm >= 128
        return when (language) {
            "Français" -> when {
                "chorus" in kind -> listOf(
                    "Dans $topic, la fréquence s'éveille ce soir",
                    "On suit le rythme qui traverse le miroir",
                    "Chaque battement nous ramène vers la lueur",
                    if (fastCue) "Plus fort, plus haut, à l'écoute du cœur" else "On laisse le temps suspendre notre chaleur",
                )
                "bridge" in kind -> listOf(
                    "Un silence respire avant que tout ne reparte",
                    "Les ombres s'effacent sur l'horizon qui s'écarte",
                    "Une onde $emotion glisse dans le vent",
                    "Nous sommes l'écho vivant de cet instant",
                )
                "outro" in kind -> listOf(
                    "La basse s'éloigne doucement dans la nuit",
                    "Seul reste le rêve et la lumière qui luit",
                )
                else -> listOf(
                    listOf("Les néons dessinent le contour de la ville", "Minuit s'allume sur la cadence fragile").random(rng),
                    "Je garde $topic tout près de mon esprit",
                    "Un souffle $emotion traverse le bruit",
                    "Et chaque accord dessine un chemin vers demain",
                )
            }
            "العربية" -> when {
                "chorus" in kind -> listOf(
                    "في قلب $topic يبدأ النغم الجديد",
                    "يسري الصدى فينا بإحساس فريد",
                    "مع كل نبضة يشرق النور البعيد",
                    "نحيا اللحظة فوق لحنٍ لا يحيد",
                )
                "bridge" in kind -> listOf(
                    "لحظة صمت قبل موجات الصوت",
                    "نسمع الحلم حين يهدأ السكوت",
                    "روح $emotion تسري عبر الأفق",
                    "والضوء يجمع بين الليل والفجر",
                )
                "outro" in kind -> listOf(
                    "يخبو الإيقاع في سكون الليل الجميل",
                    "ويبقى أثر اللحن كضوءٍ أصيل",
                )
                else -> listOf(
                    "أضواء المدينة ترسم درباً طويل",
                    "وفي ذاكرة الروح نبضٌ جميل",
                    "يحملنا الإحساس نحو عالم $topic",
                    "ونكتب بالموسيقى قصة اللقاء",
                )
            }
            else -> when {
                "chorus" in kind -> listOf(
                    "Inside $topic we feel the frequency rise",
                    "Tracing electric horizons under velvet skies",
                    "Let every pulse carry us into the light",
                    if (fastCue) "Higher and faster through the neon night" else "Weightless and glowing in the quiet light",
                )
                "bridge" in kind -> listOf(
                    "Hold in the silence while the filters sweep slow",
                    "Memories shimmer where the low sub waves go",
                    "A $emotion feeling drifting over the sound",
                    "Lost in the echo till the groove comes around",
                )
                "outro" in kind -> listOf(
                    "Let the kick fade out beneath the morning sky",
                    "Only the warmth of the analog chords remains nearby",
                )
                else -> listOf(
                    listOf("Shadows move softly across the studio floor", "Midnight is knocking at the open door").random(rng),
                    "We chase $topic where the warm synths breathe",
                    "With a $emotion spark underneath",
                    "Every quiet note becomes a signal to begin",
                )
            }
        }
    }
}
