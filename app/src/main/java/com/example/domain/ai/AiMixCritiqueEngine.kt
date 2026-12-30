package com.example.domain.ai

import com.example.domain.model.ArrangementSection
import com.example.domain.model.MusicProject
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import java.util.UUID
import kotlin.math.abs

enum class CritiqueSeverity { INFO, WARNING, CRITICAL }

enum class GenreCritiqueProfile(
    val labelFr: String,
    val labelEn: String,
    val bpmRange: IntRange,
    val targetLufs: Float,
    val minStereoWidth: Float,
    val targetStereoWidth: Float,
    val minSidechain: Float,
    val targetSidechain: Float,
    val maxReverb: Float,
    val maxDelay: Float,
) {
    AUTO("Auto", "Auto", 65..175, -11.5f, 0.35f, 0.74f, 0.18f, 0.38f, 0.48f, 0.40f),
    HOUSE_TECHNO("House/Techno", "House/Techno", 118..142, -9.5f, 0.45f, 0.80f, 0.35f, 0.56f, 0.36f, 0.32f),
    HIP_HOP_TRAP("Hip-Hop/Trap", "Hip-Hop/Trap", 75..155, -10.5f, 0.35f, 0.68f, 0.22f, 0.42f, 0.34f, 0.28f),
    AMBIENT_LOFI("Ambient/Lo-Fi", "Ambient/Lo-Fi", 60..105, -14.0f, 0.55f, 0.92f, 0.0f, 0.12f, 0.68f, 0.55f),
    POP_SYNTH("Pop/Synthwave", "Pop/Synthwave", 95..134, -10.0f, 0.48f, 0.82f, 0.20f, 0.36f, 0.42f, 0.34f),
    DRUM_AND_BASS("Drum & Bass", "Drum & Bass", 160..180, -9.0f, 0.45f, 0.78f, 0.30f, 0.52f, 0.32f, 0.26f);

    companion object {
        fun resolve(profile: GenreCritiqueProfile, genre: String): GenreCritiqueProfile {
            if (profile != AUTO) return profile
            val g = genre.lowercase()
            return when {
                "house" in g || "techno" in g || "trance" in g || "edm" in g || "club" in g -> HOUSE_TECHNO
                "trap" in g || "hip" in g || "rap" in g || "drill" in g -> HIP_HOP_TRAP
                "ambient" in g || "lofi" in g || "lo-fi" in g || "chill" in g -> AMBIENT_LOFI
                "dnb" in g || "drum" in g || "jungle" in g -> DRUM_AND_BASS
                "pop" in g || "synth" in g || "retrowave" in g -> POP_SYNTH
                else -> AUTO
            }
        }
    }
}

enum class CritiqueFixId {
    TRIM_HEADROOM,
    REDUCE_LOW_MUD,
    WIDEN_STEREO,
    TAME_DELAY_MUD,
    ENABLE_SIDECHAIN,
    FIX_HARMONIC_KEY,
    ADD_INTRO_OUTRO,
    FIX_LOUDNESS_TARGET,
    BALANCE_PANNING,
    ADD_ENERGY_DYNAMIC,
    UNMUTE_SILENT_MIX,
    DEDUPLICATE_NOTES,
    SEPARATE_SUB_AND_BASS,
    FIX_EXTREME_BPM,
    ENABLE_MASTER_GLUE,
}

data class CritiqueIssue(
    val fixId: CritiqueFixId,
    val severity: CritiqueSeverity,
    val titleFr: String,
    val titleEn: String,
    val detailFr: String,
    val detailEn: String,
    val safeForBatch: Boolean = true,
)

data class CritiqueReport(
    val healthScore: Int,
    val issues: List<CritiqueIssue>,
)

object AiMixCritiqueEngine {

    fun analyze(
        project: MusicProject,
        profile: GenreCritiqueProfile = GenreCritiqueProfile.AUTO,
    ): CritiqueReport {
        val target = GenreCritiqueProfile.resolve(profile, project.genre)
        val issues = mutableListOf<CritiqueIssue>()
        var penalty = 0

        val activeTracks = project.tracks.filter { !it.muted }
        val loudCount = activeTracks.count { it.volume > 0.85f }

        // 1. Headroom / clipping risk
        if (project.masterGain > 1.08f || loudCount >= 4) {
            penalty += 18
            issues += CritiqueIssue(
                fixId = CritiqueFixId.TRIM_HEADROOM,
                severity = CritiqueSeverity.CRITICAL,
                titleFr = "Risque de saturation master",
                titleEn = "Master headroom risk",
                detailFr = "Gain master ${(project.masterGain * 100).toInt()}% et $loudCount piste(s) >85%. Ramener la réserve à -6 dBFS.",
                detailEn = "Master gain ${(project.masterGain * 100).toInt()}% with $loudCount hot track(s). Pull back for clean headroom.",
            )
        }

        // 2. Low-end mud / EQ boost stacking
        if (project.mix.masterEqLowDb > 4.0f || project.tracks.any { it.type == TrackType.MAIN_BASS && it.eqLowDb > 4.0f }) {
            penalty += 12
            issues += CritiqueIssue(
                fixId = CritiqueFixId.REDUCE_LOW_MUD,
                severity = CritiqueSeverity.WARNING,
                titleFr = "Accumulation de graves",
                titleEn = "Low-end buildup detected",
                detailFr = "L'EQ grave est fortement relevé (+${"%.1f".format(project.mix.masterEqLowDb)} dB). Alléger autour de 260 Hz.",
                detailEn = "Low EQ boost (+${"%.1f".format(project.mix.masterEqLowDb)} dB) may muddy kick and bass separation.",
            )
        }

        // 3. Stereo width / panning balance (genre-aware)
        if (project.mix.stereoWidth < target.minStereoWidth) {
            penalty += 8
            issues += CritiqueIssue(
                fixId = CritiqueFixId.WIDEN_STEREO,
                severity = CritiqueSeverity.INFO,
                titleFr = "Image stéréo étroite (${target.labelFr})",
                titleEn = "Narrow stereo image (${target.labelEn})",
                detailFr = "Largeur ${(project.mix.stereoWidth * 100).toInt()}% (cible ~${(target.targetStereoWidth * 100).toInt()}%).",
                detailEn = "Mid/Side width ${(project.mix.stereoWidth * 100).toInt()}% (target ~${(target.targetStereoWidth * 100).toInt()}%).",
            )
        }

        val melodicActive = activeTracks.filter { !it.type.isPercussive && it.type != TrackType.SUB_BASS && it.type != TrackType.FX }
        if (melodicActive.size >= 3 && melodicActive.all { abs(it.pan) < 0.08f }) {
            penalty += 10
            issues += CritiqueIssue(
                fixId = CritiqueFixId.BALANCE_PANNING,
                severity = CritiqueSeverity.WARNING,
                titleFr = "Toutes les pistes centrées",
                titleEn = "All melodic tracks dead-center",
                detailFr = "Répartir accords, arpège et lead entre L et R pour dégager le centre.",
                detailEn = "Spread chords, arp, and lead across L/R to unmask the center channel.",
            )
        }

        // 4. Excessive Reverb/Delay wash (genre-aware)
        if (project.mix.reverbMix > target.maxReverb && project.mix.delayMix > target.maxDelay) {
            penalty += 12
            issues += CritiqueIssue(
                fixId = CritiqueFixId.TAME_DELAY_MUD,
                severity = CritiqueSeverity.WARNING,
                titleFr = "Excès de Reverb + Delay",
                titleEn = "Reverb + Delay wash",
                detailFr = "Reverb ${(project.mix.reverbMix * 100).toInt()}% et Delay ${(project.mix.delayMix * 100).toInt()}% dépassent la cible ${target.labelFr}.",
                detailEn = "Reverb (${(project.mix.reverbMix * 100).toInt()}%) & delay (${(project.mix.delayMix * 100).toInt()}%) exceed ${target.labelEn} target.",
            )
        }

        // 5. Missing Sidechain groove against kick (genre-aware)
        val hasBass = project.tracks.any { (it.type == TrackType.SUB_BASS || it.type == TrackType.MAIN_BASS) && !it.muted }
        if (hasBass && target.minSidechain > 0f && project.mix.sidechainAmount < target.minSidechain) {
            penalty += 9
            issues += CritiqueIssue(
                fixId = CritiqueFixId.ENABLE_SIDECHAIN,
                severity = CritiqueSeverity.INFO,
                titleFr = "Sidechain insuffisant (${target.labelFr})",
                titleEn = "Low sidechain ducking (${target.labelEn})",
                detailFr = "Régler vers ${(target.targetSidechain * 100).toInt()}% pour un groove net kick/basse.",
                detailEn = "Raise toward ${(target.targetSidechain * 100).toInt()}% for clean kick/bass punch.",
            )
        }

        // 6. Harmonic coherence
        val harmReport = MusicTheory.validateHarmonicCoherence(project)
        if (harmReport.outOfKeyNotes > 0) {
            penalty += (harmReport.outOfKeyNotes * 3).coerceIn(8, 22)
            issues += CritiqueIssue(
                fixId = CritiqueFixId.FIX_HARMONIC_KEY,
                severity = if (harmReport.outOfKeyNotes >= 4) CritiqueSeverity.CRITICAL else CritiqueSeverity.WARNING,
                titleFr = "${harmReport.outOfKeyNotes} note(s) hors tonalité",
                titleEn = "${harmReport.outOfKeyNotes} out-of-key note(s)",
                detailFr = "Quantifier automatiquement sur ${project.rootKey.displayName} ${project.scale.displayName}.",
                detailEn = "Snap unlocked melodic notes to ${project.rootKey.displayName} ${project.scale.displayName}.",
            )
        }

        // 7. Arrangement completeness (Intro / Outro)
        val hasIntro = project.arrangement.any { it.type == SectionType.INTRO || it.type == SectionType.GROOVE_INTRO }
        val hasOutro = project.arrangement.any { it.type == SectionType.OUTRO }
        if (!hasIntro || !hasOutro) {
            penalty += 10
            issues += CritiqueIssue(
                fixId = CritiqueFixId.ADD_INTRO_OUTRO,
                severity = CritiqueSeverity.WARNING,
                titleFr = "Structure incomplète",
                titleEn = "Missing Intro or Outro",
                detailFr = "Ajouter des sections d'ouverture/clôture fluides pour un vrai morceau.",
                detailEn = "Add smooth Intro/Outro sections to frame your arrangement properly.",
            )
        }

        // 8. Flat energy curve across arrangement
        if (project.arrangement.size >= 3) {
            val energies = project.arrangement.map { it.energy }
            val spread = (energies.maxOrNull() ?: 0f) - (energies.minOrNull() ?: 0f)
            if (spread < 0.25f) {
                penalty += 8
                issues += CritiqueIssue(
                    fixId = CritiqueFixId.ADD_ENERGY_DYNAMIC,
                    severity = CritiqueSeverity.INFO,
                    titleFr = "Dynamique d'arrangement plate",
                    titleEn = "Flat arrangement dynamics",
                    detailFr = "Accentuer les contrastes Intro → Drop → Breakdown pour plus d'impact.",
                    detailEn = "Increase contrast across Intro → Drop → Breakdown for stronger emotional arc.",
                )
            }
        }

        // 9. Loudness target sanity (genre-aware)
        if (abs(project.mastering.targetLufs - target.targetLufs) > 2.0f) {
            penalty += 8
            issues += CritiqueIssue(
                fixId = CritiqueFixId.FIX_LOUDNESS_TARGET,
                severity = CritiqueSeverity.INFO,
                titleFr = "Cible LUFS hors profil ${target.labelFr}",
                titleEn = "LUFS off ${target.labelEn} target",
                detailFr = "Actuel ${"%.1f".format(project.mastering.targetLufs)} → cible ${"%.1f".format(target.targetLufs)} LUFS.",
                detailEn = "Current ${"%.1f".format(project.mastering.targetLufs)} → target ${"%.1f".format(target.targetLufs)} LUFS.",
            )
        }

        // 10. Silent / all-muted safety check
        if (activeTracks.isEmpty() || project.masterGain < 0.08f) {
            penalty += 25
            issues += CritiqueIssue(
                fixId = CritiqueFixId.UNMUTE_SILENT_MIX,
                severity = CritiqueSeverity.CRITICAL,
                titleFr = "Mix silencieux détecté",
                titleEn = "Silent mix detected",
                detailFr = "Toutes les pistes sont coupées ou le gain master est quasi nul.",
                detailEn = "All tracks are muted or master gain is near zero.",
            )
        }

        // 11. Duplicate overlapping notes (wasted polyphony & phase comb)
        val duplicateCount = project.tracks.sumOf { t ->
            t.notes.size - t.notes.distinctBy { it.midiNote to it.startStep }.size
        }
        if (duplicateCount > 0) {
            penalty += (duplicateCount * 2).coerceIn(6, 16)
            issues += CritiqueIssue(
                fixId = CritiqueFixId.DEDUPLICATE_NOTES,
                severity = CritiqueSeverity.WARNING,
                titleFr = "$duplicateCount note(s) en doublon",
                titleEn = "$duplicateCount duplicate note(s)",
                detailFr = "Supprimer les notes superposées identiques pour libérer le CPU et éviter le phasing.",
                detailEn = "Remove identical stacked notes to save CPU polyphony and avoid phase buildup.",
            )
        }

        // 12. Sub-bass & Main-bass masking clash
        val subBass = activeTracks.firstOrNull { it.type == TrackType.SUB_BASS }
        val mainBass = activeTracks.firstOrNull { it.type == TrackType.MAIN_BASS }
        if (subBass != null && mainBass != null && subBass.volume > 0.78f && mainBass.volume > 0.78f && mainBass.eqLowDb > 1.5f) {
            penalty += 10
            issues += CritiqueIssue(
                fixId = CritiqueFixId.SEPARATE_SUB_AND_BASS,
                severity = CritiqueSeverity.WARNING,
                titleFr = "Conflit Sub-Basse / Basse",
                titleEn = "Sub-bass / Main bass clash",
                detailFr = "Alléger les graves sur la basse principale et équilibrer le niveau du sub.",
                detailEn = "Trim low EQ on main bass and balance sub level for cleaner low-end punch.",
            )
        }

        // 13. Genre BPM sanity check
        if (project.bpm !in target.bpmRange) {
            penalty += 6
            issues += CritiqueIssue(
                fixId = CritiqueFixId.FIX_EXTREME_BPM,
                severity = CritiqueSeverity.INFO,
                titleFr = "Tempo hors profil ${target.labelFr} (${project.bpm} BPM)",
                titleEn = "Tempo outside ${target.labelEn} (${project.bpm} BPM)",
                detailFr = "Plage conseillée : ${target.bpmRange.first}–${target.bpmRange.last} BPM.",
                detailEn = "Recommended range: ${target.bpmRange.first}–${target.bpmRange.last} BPM.",
            )
        }

        // 14. Master bus glue compressor recommendation for hot/loud targets
        if (!project.mix.compEnabled && (project.masterGain > 0.96f || target.targetLufs >= -10.5f)) {
            penalty += 7
            issues += CritiqueIssue(
                fixId = CritiqueFixId.ENABLE_MASTER_GLUE,
                severity = CritiqueSeverity.INFO,
                titleFr = "Compression bus master recommandée (${target.labelFr})",
                titleEn = "Master bus glue recommended (${target.labelEn})",
                detailFr = "Activer le compresseur & limiteur brickwall pour stabiliser les crêtes.",
                detailEn = "Enable master compressor & brickwall limiter to glue peaks cleanly.",
            )
        }

        val score = (100 - penalty).coerceIn(10, 100)
        return CritiqueReport(
            healthScore = score,
            issues = issues.sortedByDescending { it.severity.ordinal },
        )
    }

    fun applyFix(
        project: MusicProject,
        fixId: CritiqueFixId,
        profile: GenreCritiqueProfile = GenreCritiqueProfile.AUTO,
    ): MusicProject {
        val target = GenreCritiqueProfile.resolve(profile, project.genre)
        return when (fixId) {
            CritiqueFixId.TRIM_HEADROOM -> project.copy(
                masterGain = 0.88f,
                tracks = project.tracks.map { t ->
                    if (!t.locked && t.volume > 0.82f) t.copy(volume = 0.76f) else t
                },
            )
            CritiqueFixId.REDUCE_LOW_MUD -> project.copy(
                mix = project.mix.copy(masterEqLowDb = project.mix.masterEqLowDb.coerceAtMost(1.5f)),
                tracks = project.tracks.map { t ->
                    if (t.type == TrackType.MAIN_BASS && !t.locked) t.copy(eqLowDb = t.eqLowDb.coerceAtMost(1.5f))
                    else if (!t.type.isPercussive && t.type != TrackType.SUB_BASS && !t.locked) t.copy(eqLowDb = t.eqLowDb.coerceAtMost(-1.0f))
                    else t
                },
            )
            CritiqueFixId.WIDEN_STEREO -> project.copy(
                mix = project.mix.copy(stereoWidth = target.targetStereoWidth),
            )
            CritiqueFixId.BALANCE_PANNING -> project.copy(
                tracks = project.tracks.map { t ->
                    if (t.locked) t else when (t.type) {
                        TrackType.CHORDS -> t.copy(pan = -0.28f)
                        TrackType.ARPEGGIATOR -> t.copy(pan = 0.34f)
                        TrackType.ATMOSPHERIC_PADS -> t.copy(pan = -0.18f)
                        TrackType.MAIN_MELODY -> t.copy(pan = 0.14f)
                        else -> t
                    }
                },
            )
            CritiqueFixId.TAME_DELAY_MUD -> project.copy(
                mix = project.mix.copy(
                    reverbMix = project.mix.reverbMix.coerceAtMost((target.maxReverb - 0.10f).coerceAtLeast(0.18f)),
                    delayMix = project.mix.delayMix.coerceAtMost((target.maxDelay - 0.10f).coerceAtLeast(0.14f)),
                    delayFeedback = project.mix.delayFeedback.coerceAtMost(0.42f),
                ),
            )
            CritiqueFixId.ENABLE_SIDECHAIN -> project.copy(
                mix = project.mix.copy(sidechainAmount = target.targetSidechain),
            )
            CritiqueFixId.FIX_HARMONIC_KEY -> MusicTheory.quantizeProjectToScale(project)
            CritiqueFixId.ADD_INTRO_OUTRO -> {
                val list = project.arrangement.toMutableList()
                if (list.none { it.type == SectionType.INTRO || it.type == SectionType.GROOVE_INTRO }) {
                    list.add(
                        0,
                        ArrangementSection(
                            id = "sec_${UUID.randomUUID().toString().take(6)}",
                            type = SectionType.INTRO,
                            label = "Intro",
                            bars = 8,
                            energy = 0.30f,
                            activeTracks = listOf(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS)
                                .filter { tt -> project.tracks.any { it.type == tt } },
                            filterSweep = true,
                        ),
                    )
                }
                if (list.none { it.type == SectionType.OUTRO }) {
                    list.add(
                        ArrangementSection(
                            id = "sec_${UUID.randomUUID().toString().take(6)}",
                            type = SectionType.OUTRO,
                            label = "Outro",
                            bars = 8,
                            energy = 0.24f,
                            activeTracks = listOf(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS)
                                .filter { tt -> project.tracks.any { it.type == tt } },
                            filterSweep = true,
                        ),
                    )
                }
                project.copy(arrangement = list)
            }
            CritiqueFixId.ADD_ENERGY_DYNAMIC -> project.copy(
                arrangement = project.arrangement.map { sec ->
                    val tgt = when (sec.type) {
                        SectionType.INTRO -> 0.28f
                        SectionType.GROOVE_INTRO -> 0.48f
                        SectionType.BREAKDOWN -> 0.36f
                        SectionType.BUILD_UP -> 0.84f
                        SectionType.DROP -> 1.0f
                        SectionType.SECOND_DROP -> 0.96f
                        SectionType.OUTRO -> 0.22f
                        SectionType.MAIN -> 0.72f
                    }
                    sec.copy(energy = tgt)
                },
            )
            CritiqueFixId.FIX_LOUDNESS_TARGET -> project.copy(
                mastering = project.mastering.copy(targetLufs = target.targetLufs),
            )
            CritiqueFixId.UNMUTE_SILENT_MIX -> project.copy(
                masterGain = project.masterGain.coerceAtLeast(0.85f),
                tracks = project.tracks.map { t -> if (t.locked) t else t.copy(muted = false) },
            )
            CritiqueFixId.DEDUPLICATE_NOTES -> project.copy(
                tracks = project.tracks.map { t ->
                    if (t.locked || t.notes.isEmpty()) t
                    else {
                        val cleaned = t.notes
                            .groupBy { it.midiNote to it.startStep }
                            .values
                            .map { group -> group.maxWith(compareBy({ it.velocity }, { it.durationSteps })) }
                            .sortedWith(compareBy({ it.startStep }, { it.midiNote }))
                        t.copy(notes = cleaned)
                    }
                },
            )
            CritiqueFixId.SEPARATE_SUB_AND_BASS -> project.copy(
                tracks = project.tracks.map { t ->
                    if (t.locked) t else when (t.type) {
                        TrackType.SUB_BASS -> t.copy(volume = t.volume.coerceAtMost(0.72f))
                        TrackType.MAIN_BASS -> t.copy(eqLowDb = t.eqLowDb.coerceAtMost(-1.5f), volume = t.volume.coerceAtMost(0.76f))
                        else -> t
                    }
                },
            )
            CritiqueFixId.FIX_EXTREME_BPM -> project.copy(
                bpm = project.bpm.coerceIn(target.bpmRange.first.coerceAtLeast(60), target.bpmRange.last.coerceAtMost(200)),
            )
            CritiqueFixId.ENABLE_MASTER_GLUE -> {
                val (thr, ratio, makeup, ceil) = when (target) {
                    GenreCritiqueProfile.DRUM_AND_BASS -> listOf(-12.0f, 4.0f, 2.5f, -0.3f)
                    GenreCritiqueProfile.HOUSE_TECHNO -> listOf(-14.0f, 3.5f, 2.0f, -0.3f)
                    GenreCritiqueProfile.AMBIENT_LOFI -> listOf(-18.0f, 2.0f, 1.0f, -0.8f)
                    else -> listOf(-15.0f, 2.8f, 1.8f, -0.4f)
                }
                project.copy(
                    mix = project.mix.copy(
                        compEnabled = true,
                        compThresholdDb = thr,
                        compRatio = ratio,
                        compMakeupDb = makeup,
                        limiterCeilingDb = ceil,
                    )
                )
            }
        }.copy(updatedAtMs = System.currentTimeMillis())
    }

    fun applySafeBatch(
        project: MusicProject,
        profile: GenreCritiqueProfile = GenreCritiqueProfile.AUTO,
    ): Pair<MusicProject, Int> {
        val report = analyze(project, profile)
        val safeFixes = report.issues.filter { it.safeForBatch }
        var current = project
        safeFixes.forEach { issue ->
            current = applyFix(current, issue.fixId, profile)
        }
        return current to safeFixes.size
    }
}
