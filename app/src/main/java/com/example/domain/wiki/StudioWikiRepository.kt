package com.example.domain.wiki

data class WikiArticle(
    val id: String,
    val title: String,
    val category: String,
    val summary: String,
    val steps: List<String>,
    val keywords: List<String>,
    val targetRoute: String,
    val targetLabel: String,
)

/**
 * Embedded French Wiki & navigation guide covering every screen and core engine
 * of Melody Lab Studio (MFTH Studio). Supports offline keyword search + context
 * generation for Mode A / Mode B AI Q&A.
 */
object StudioWikiRepository {

    val articles: List<WikiArticle> = listOf(
        WikiArticle(
            id = "wiki_home",
            title = "Accueil, Transport & Accès Rapide",
            category = "Navigation",
            summary = "Lancez l'écoute en direct, accédez au Popup Intelligent (★), personnalisez l'ordre de vos Actions Rapides et reprenez vos projets.",
            steps = listOf(
                "Appuyez sur Play/Pause dans la barre de transport pour écouter le morceau en temps réel.",
                "Touchez « Popup IA » ou le bouton flottant ★ pour corriger l'harmonie ou l'écrêtage en 1 tap.",
                "Ouvrez « Accès Rapide » pour déclencher Undo/Redo, export MIDI/WAV ou réorganiser vos raccourcis.",
            ),
            keywords = listOf("accueil", "home", "lecture", "play", "popup", "raccourci", "actions rapides", "transport"),
            targetRoute = "home",
            targetLabel = "Aller à Accueil",
        ),
        WikiArticle(
            id = "wiki_director",
            title = "IA Director (Autopilot, Assisté, Manuel, Surprise)",
            category = "Intelligence Artificielle",
            summary = "L'IA conçoit métriques (BPM, durée, tonalité, LUFS), accords, pistes et scripts JSON validés sans générer de MP3 opaque.",
            steps = listOf(
                "Décrivez votre idée ou réglez les critères (Genre, Ambiance, Durée, Samples, Mastering).",
                "Choisissez votre mode : Auto (17 étapes avec backup), Assisté (idées & variantes), Surprise (seed) ou Manuel.",
                "Verrouillez (🔒) vos pistes réussies avant de générer 6 variantes ou d'appliquer un script JSON.",
            ),
            keywords = listOf("ia", "ai", "director", "autopilot", "brief", "criteres", "variantes", "script", "json", "suno", "verrouiller"),
            targetRoute = "director",
            targetLabel = "Aller à IA Director",
        ),
        WikiArticle(
            id = "wiki_sequencer",
            title = "Séquenceur 16/32/64 pas, Pattern Chain & Piano Roll",
            category = "Studio Audio",
            summary = "Programmez 13 voix de batterie dans 4 banques A/B/C/D, chaîne de patterns, notes mélodiques et Audio-to-MIDI.",
            steps = listOf(
                "Dans l'onglet Drums V2, choisissez 16/32/64 pas, appliquez un groove ou des rythmes euclidiens.",
                "Enchaînez vos patterns A → B → C → D avec la fonction Pattern Chain et le mode Arrangement.",
                "Dans Piano Roll, touchez la grille, utilisez les outils rapides (octave, quantification, humanisation, duplication) ou importez un audio en MIDI.",
            ),
            keywords = listOf("batterie", "drums", "sequenceur", "pas", "pattern", "piano roll", "midi", "transcription", "audio"),
            targetRoute = "workspace",
            targetLabel = "Ouvrir Studio (Drums/Piano)",
        ),
        WikiArticle(
            id = "wiki_synth_presets",
            title = "Synthétiseur DSP, Presets & Vos Presets Custom",
            category = "Synthèse",
            summary = "Explorez 40 presets intégrés par catégorie, filtrez vos favoris, dupliquez et sauvegardez vos propres réglages d'onde, filtre et ADSR.",
            steps = listOf(
                "Ouvrez l'onglet Synth dans Studio puis sélectionnez une piste (Bass, Melody, Chords, Pad, Arp).",
                "Filtrez par catégorie (Basses, Leads, Pads, Claviers, Plucks) ou recherchez un son par nom.",
                "Touchez « Sauver / Dupliquer » pour créer votre preset personnel réutilisable et exportable.",
            ),
            keywords = listOf("synth", "synthe", "preset", "filtre", "cutoff", "adsr", "lfo", "unison", "favori", "dupliquer"),
            targetRoute = "workspace",
            targetLabel = "Ouvrir Synth & Presets",
        ),
        WikiArticle(
            id = "wiki_mix_export",
            title = "Mixage, Mastering, Sidechain & Export Pro",
            category = "Mix & Export",
            summary = "Équilibrez volume/pan/EQ 3 bandes, réglez le sidechain et la largeur stéréo Mid/Side, puis exportez en WAV 16/24-bit, FLAC, MIDI ou Pack ZIP.",
            steps = listOf(
                "Si l'indicateur CLIP rouge s'allume, baissez le Master Gain vers 0.85–0.90 ou lancez « Équilibrer Mix ».",
                "Réglez le Sidechain (35–55%) pour laisser respirer le kick face à la basse et aux accords.",
                "Exportez en boucle WAV 24-bit, arrangement complet, FLAC lossless ou pistes séparées (Stems).",
            ),
            keywords = listOf("mix", "mastering", "clip", "saturation", "sidechain", "reverb", "wav", "flac", "stems", "export", "son"),
            targetRoute = "workspace",
            targetLabel = "Ouvrir Mix & Export",
        ),
        WikiArticle(
            id = "wiki_samples",
            title = "Samples Locaux, Freesound & Attribution",
            category = "Bibliothèque",
            summary = "Importez des fichiers WAV/MP3/OGG via le sélecteur Android sans permission invasive, découpez-les et assignez-les aux pads.",
            steps = listOf(
                "Dans l'onglet Samples, importez un son local (SAF) ou recherchez sur Freesound avec filtre de licence.",
                "Ajustez Start/End trim puis assignez le sample directement à une voix (Kick, Snare, Hi-Hat, etc.).",
                "Le cache audio privé reste léger et peut être vidé à tout moment.",
            ),
            keywords = listOf("sample", "freesound", "wav", "mp3", "trim", "pad", "cache"),
            targetRoute = "workspace",
            targetLabel = "Ouvrir Samples",
        ),
        WikiArticle(
            id = "wiki_creative",
            title = "Studio Créatif : Paroles, Scripts & Pochettes SVG/PNG",
            category = "Création",
            summary = "Rédigez des paroles multilingues calées sur le BPM, générez des scripts musicaux et exportez des pochettes jusqu'en 3000×3000 px.",
            steps = listOf(
                "Générez des couplets/refrains hors-ligne ou via votre API IA (FR, EN, AR, ES) puis ajustez chaque ligne.",
                "Reconstruisez le script musical détaillé (prompt simple, structuré, négatif et JSON).",
                "Personnalisez votre pochette vectorielle (5 styles) et exportez en SVG ou PNG haute définition.",
            ),
            keywords = listOf("paroles", "lyrics", "pochette", "cover", "svg", "png", "create"),
            targetRoute = "create",
            targetLabel = "Ouvrir Studio Créatif",
        ),
        WikiArticle(
            id = "wiki_ai_modes",
            title = "IA Mode A (API Personnalisée) & Mode B (Local / Scanner)",
            category = "Paramètres IA",
            summary = "Configurez des API OpenAI-compatibles (avec retries auto et streaming), ou scannez Ollama/LM Studio/llama.cpp en local.",
            steps = listOf(
                "Mode A : ajoutez une API gratuite (OpenRouter :free, Groq, Mistral, Gemini Direct) avec timeout, température et maxTokens.",
                "Mode B : lancez « Scanner serveurs locaux » pour détecter Ollama (11434), LM Studio (1234) ou llama.cpp (8080), ou téléchargez un GGUF ≤1 Go.",
                "Activez « Bascule auto A ↔ B » pour basculer automatiquement vers le secours si le mode actif échoue.",
            ),
            keywords = listOf("api", "mode a", "mode b", "ollama", "lm studio", "scanner", "local", "fallback", "gguf", "gemini", "cle", "gratuit"),
            targetRoute = "settings",
            targetLabel = "Ouvrir Paramètres IA",
        ),
        WikiArticle(
            id = "wiki_profile_eco",
            title = "Thèmes, Taille Texte, Mode Éco & Profil Portable JSON",
            category = "Confort & Sauvegarde",
            summary = "12 palettes couleur (dont AMOLED), texte agrandissable, mode Économie RAM/Batterie, export du journal d'erreurs et Profil Portable.",
            steps = listOf(
                "Dans Settings, ajustez la taille du texte (0.9x à 1.3x) et activez le Mode Économie si votre appareil chauffe.",
                "Exportez votre Profil Portable JSON (thèmes, fournisseurs sans clés secrètes, presets perso, mémoire IA) pour l'importer plus tard.",
                "En cas de souci, consultez « À propos MFTH Studio » et exportez le journal de diagnostic sans aucune fuite de clé API.",
            ),
            keywords = listOf("theme", "amoled", "texte", "taille", "economie", "batterie", "profil", "portable", "json", "erreur", "log", "mfth", "apropos"),
            targetRoute = "settings",
            targetLabel = "Ouvrir Confort & Profil",
        ),
    )

    fun searchArticles(query: String): List<WikiArticle> {
        val clean = query.trim().lowercase()
        if (clean.isBlank()) return articles
        val tokens = clean.split(Regex("\\s+")).filter { it.length >= 2 }.ifEmpty { listOf(clean) }
        return articles.mapNotNull { art ->
            val titleLower = art.title.lowercase()
            val summaryLower = art.summary.lowercase()
            val stepsLower = art.steps.joinToString(" ").lowercase()
            var score = 0
            for (tok in tokens) {
                if (tok in titleLower) score += 6
                if (art.keywords.any { it.contains(tok) || tok.contains(it) }) score += 5
                if (tok in summaryLower) score += 3
                if (tok in stepsLower) score += 2
            }
            if (score > 0) art to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    fun buildContextSummaryForQuestion(query: String): String {
        val matches = searchArticles(query).take(3)
        if (matches.isEmpty()) return ""
        return matches.joinToString("\n\n") { art ->
            "${art.title} [${art.targetLabel}]: ${art.summary}\nÉtapes: ${art.steps.joinToString(" | ")}"
        }
    }
}
