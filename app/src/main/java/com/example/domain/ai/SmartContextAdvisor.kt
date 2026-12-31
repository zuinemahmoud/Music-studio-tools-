package com.example.domain.ai

import com.example.domain.model.MusicProject
import com.example.domain.music.MusicTheory

enum class SmartSeverity(val label: String) {
    CRITICAL("Prioritaire"),
    RECOMMENDED("Recommandé"),
    TIP("Astuce"),
}

sealed interface SmartAction {
    data object FixKey : SmartAction
    data class ApplyDirective(val directiveKey: String, val label: String) : SmartAction
    data object GenerateVariants : SmartAction
    data object SaveSnapshot : SmartAction
    data object GenerateRandom : SmartAction
    data object LaunchAutopilot : SmartAction
    data class Navigate(val route: String) : SmartAction
    data object OpenTemplates : SmartAction
    data object OpenScriptPreview : SmartAction
    data object OpenThemes : SmartAction
    data object OpenQuickHub : SmartAction
    data object GenerateTransitions : SmartAction
    data object GenerateFullSongArc : SmartAction
}

data class SmartRecommendation(
    val id: String,
    val title: String,
    val reason: String,
    val severity: SmartSeverity,
    val actionLabel: String,
    val action: SmartAction,
)

data class SmartPopupSnapshot(
    val healthScore: Int,
    val alertCount: Int,
    val routeLabel: String,
    val headline: String,
    val subtitle: String,
    val recommendations: List<SmartRecommendation>,
)

object SmartContextAdvisor {

    fun analyze(
        currentRoute: String,
        project: MusicProject,
        harmonicReport: MusicTheory.HarmonicCoherenceReport?,
        isClipping: Boolean,
        hasSnapshots: Boolean,
        hasConfiguredApi: Boolean,
        hasActiveLocalModel: Boolean,
        promptBriefBlank: Boolean,
        variantsCount: Int,
    ): SmartPopupSnapshot {
        val recs = mutableListOf<SmartRecommendation>()
        var score = 100

        // 1. Live audio clipping alert
        if (isClipping) {
            score -= 22
            recs += SmartRecommendation(
                id = "fix_clipping",
                title = "Écrêtage détecté sur le Master",
                reason = "Équilibrez instantanément les niveaux et ajoutez du headroom pour un son propre.",
                severity = SmartSeverity.CRITICAL,
                actionLabel = "Équilibrer",
                action = SmartAction.ApplyDirective("BALANCE_MIX", "Équilibrer Mix"),
            )
        }

        // 2. Out-of-key harmonic coherence alert
        val outOfKey = harmonicReport?.outOfKeyNotes ?: 0
        if (outOfKey > 0) {
            score -= (outOfKey * 3).coerceAtMost(24)
            recs += SmartRecommendation(
                id = "fix_key",
                title = "$outOfKey note(s) hors gamme (${project.rootKey.displayName} ${project.scale.displayName})",
                reason = "Recalez automatiquement les pistes non verrouillées dans la tonalité active.",
                severity = SmartSeverity.CRITICAL,
                actionLabel = "Corriger",
                action = SmartAction.FixKey,
            )
        }

        // 3. Safety snapshot protection
        if (!hasSnapshots) {
            score -= 10
            recs += SmartRecommendation(
                id = "save_snapshot",
                title = "Aucun snapshot de sauvegarde",
                reason = "Créez un point de restauration avant de lancer de nouvelles générations IA.",
                severity = SmartSeverity.RECOMMENDED,
                actionLabel = "Sauvegarder",
                action = SmartAction.SaveSnapshot,
            )
        }

        // 4. Context-specific recommendations by screen
        when (currentRoute) {
            "home" -> {
                if (!hasConfiguredApi && !hasActiveLocalModel) {
                    score -= 6
                    recs += SmartRecommendation(
                        id = "setup_free_api",
                        title = "Activez une API gratuite (0€)",
                        reason = "Configurez OpenRouter :free, Groq ou Ollama LAN pour booster le compositeur IA.",
                        severity = SmartSeverity.RECOMMENDED,
                        actionLabel = "Configurer",
                        action = SmartAction.Navigate("settings"),
                    )
                }
                recs += SmartRecommendation(
                    id = "open_ai_templates",
                    title = "Explorer les ${com.example.ui.components.curatedGenreBriefs.size} templates de styles",
                    reason = "Lancez Deep House, Techno, Afro, Synthwave, Lo-Fi, DnB, Reggaeton, Ambient, Amapiano ou UK Garage.",
                    severity = SmartSeverity.TIP,
                    actionLabel = "Templates",
                    action = SmartAction.OpenTemplates,
                )
            }
            "director" -> {
                if (promptBriefBlank) {
                    score -= 8
                    recs += SmartRecommendation(
                        id = "fill_brief",
                        title = "Brief musical vide",
                        reason = "Choisissez un template complet avec BPM, tonalité, durée et mastering en un clic.",
                        severity = SmartSeverity.RECOMMENDED,
                        actionLabel = "Choisir",
                        action = SmartAction.OpenTemplates,
                    )
                } else {
                    recs += SmartRecommendation(
                        id = "run_autopilot",
                        title = "Lancer le pipeline 17 étapes",
                        reason = "Matérialise vos critères en partition, presets DSP, arrangement et script validé.",
                        severity = SmartSeverity.RECOMMENDED,
                        actionLabel = "Démarrer",
                        action = SmartAction.LaunchAutopilot,
                    )
                }
                if (variantsCount == 0) {
                    recs += SmartRecommendation(
                        id = "gen_variants",
                        title = "Comparer plusieurs variantes",
                        reason = "Générez plusieurs pistes alternatives en protégeant vos éléments verrouillés.",
                        severity = SmartSeverity.TIP,
                        actionLabel = "Variantes",
                        action = SmartAction.GenerateVariants,
                    )
                }
            }
            "workspace" -> {
                if (project.mastering.targetLufs > -8.5f || project.mastering.targetLufs < -16f) {
                    score -= 6
                    recs += SmartRecommendation(
                        id = "optimize_master",
                        title = "Cible LUFS inhabituelle (${project.mastering.targetLufs})",
                        reason = "Passez sur un mastering Club (-9.5), Streaming (-13.5) ou Cinéma (-14.0).",
                        severity = SmartSeverity.RECOMMENDED,
                        actionLabel = "Master Club",
                        action = SmartAction.ApplyDirective("MASTER_CLUB", "Master Club"),
                    )
                }
                if (project.arrangement.size >= 2 && project.arrangement.none { it.filterSweep }) {
                    recs += SmartRecommendation(
                        id = "add_ai_transitions",
                        title = "Transitions & Fills IA manquants",
                        reason = "Ajoutez des risers FX, breaks batterie et sweeps automatiques entre vos sections.",
                        severity = SmartSeverity.RECOMMENDED,
                        actionLabel = "Générer",
                        action = SmartAction.GenerateTransitions,
                    )
                }
                if (project.tracks.none { it.locked }) {
                    recs += SmartRecommendation(
                        id = "tip_lock_tracks",
                        title = "Protégez vos pistes réussies",
                        reason = "Verrouillez (🔒) vos pistes clés avant d'essayer de nouveaux grooves ou variantes.",
                        severity = SmartSeverity.TIP,
                        actionLabel = "Variantes",
                        action = SmartAction.GenerateVariants,
                    )
                }
                recs += SmartRecommendation(
                    id = "cinema_master_option",
                    title = "Essayer le rendu Wide Cinema",
                    reason = "Élargit la stéréo et la réverbe pour une ambiance large et cinématique.",
                    severity = SmartSeverity.TIP,
                    actionLabel = "Appliquer",
                    action = SmartAction.ApplyDirective("MASTER_CINEMA", "Wide Cinema"),
                )
            }
            "create" -> {
                recs += SmartRecommendation(
                    id = "preview_script",
                    title = "Inspecter le script musical",
                    reason = "Copiez ou partagez le script structuré complet (BPM, accords, arrangement, mix).",
                    severity = SmartSeverity.RECOMMENDED,
                    actionLabel = "Voir Script",
                    action = SmartAction.OpenScriptPreview,
                )
            }
            "settings" -> {
                if (!hasConfiguredApi && !hasActiveLocalModel) {
                    recs += SmartRecommendation(
                        id = "free_fallback_tip",
                        title = "Créez une chaîne de fallback gratuite",
                        reason = "Ajoutez un fournisseur principal + un secours (ex. OpenRouter :free + Ollama LAN).",
                        severity = SmartSeverity.RECOMMENDED,
                        actionLabel = "Templates IA",
                        action = SmartAction.OpenTemplates,
                    )
                }
                recs += SmartRecommendation(
                    id = "themes_tip",
                    title = "Personnaliser le thème Studio",
                    reason = "Testez le mode AMOLED true-black et les ${com.example.ui.theme.AccentPalette.entries.size} palettes de console.",
                    severity = SmartSeverity.TIP,
                    actionLabel = "Thèmes",
                    action = SmartAction.OpenThemes,
                )
            }
        }

        // 5. Universal creative suggestion if list is short
        if (recs.size < 3) {
            recs += SmartRecommendation(
                id = "balance_mix_tip",
                title = "Optimiser l'équilibre du mix",
                reason = "Ajuste les volumes, panoramiques et headroom sur les pistes non verrouillées.",
                severity = SmartSeverity.TIP,
                actionLabel = "Équilibrer",
                action = SmartAction.ApplyDirective("BALANCE_MIX", "Équilibrer Mix"),
            )
        }
        if (recs.size < 4) {
            recs += SmartRecommendation(
                id = "surprise_seed_tip",
                title = "Nouvelle inspiration instantanée",
                reason = "Génère une variante aléatoire reproductible par seed (pistes verrouillées gardées).",
                severity = SmartSeverity.TIP,
                actionLabel = "Surprise",
                action = SmartAction.GenerateRandom,
            )
        }

        val finalScore = score.coerceIn(10, 100)
        val alertCount = recs.count { it.severity == SmartSeverity.CRITICAL }
        val routeLabel = when (currentRoute) {
            "home" -> "Accueil"
            "director" -> "IA Director"
            "workspace" -> "Studio"
            "create" -> "Créer"
            "settings" -> "Paramètres"
            else -> "Studio"
        }
        val headline = when {
            isClipping -> "Attention : écrêtage Master détecté"
            outOfKey > 0 -> "Cohérence harmonique à améliorer"
            finalScore >= 90 -> "Session prête & équilibrée"
            else -> "Optimisations rapides disponibles"
        }
        val subtitle = when {
            hasActiveLocalModel -> "LLM local actif • DSP hors ligne prêt"
            hasConfiguredApi -> "API personnalisée prête • Fallback actif"
            else -> "Moteur algorithmique hors ligne actif"
        }

        return SmartPopupSnapshot(
            healthScore = finalScore,
            alertCount = alertCount,
            routeLabel = routeLabel,
            headline = headline,
            subtitle = subtitle,
            recommendations = recs.sortedBy { it.severity.ordinal }.take(5),
        )
    }
}
