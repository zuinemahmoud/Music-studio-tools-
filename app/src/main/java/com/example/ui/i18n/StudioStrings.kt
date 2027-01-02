package com.example.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.preferences.AppLanguage

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.FR }

object StudioStrings {
    fun navDirector(lang: AppLanguage) = if (lang == AppLanguage.FR) "Directeur IA" else "AI Director"
    fun navStudio(lang: AppLanguage) = "Studio"
    fun navProjects(lang: AppLanguage) = if (lang == AppLanguage.FR) "Projets" else "Projects"
    fun navSettings(lang: AppLanguage) = if (lang == AppLanguage.FR) "Réglages" else "Settings"

    fun appSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Studio de production autonome" else "Autonomous Production Studio"
    fun languageTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Langue de l'interface" else "Interface Language"
    fun languageSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Bascule instantanément les menus, la console, les outils créatifs et les prompts IA."
    } else {
        "Instantly switches navigation, console, creative tools, and AI prompt templates."
    }

    // Mix Console
    fun viewConsole(lang: AppLanguage) = if (lang == AppLanguage.FR) "Console" else "Console"
    fun viewDetailed(lang: AppLanguage) = if (lang == AppLanguage.FR) "Détaillé" else "Detailed"
    fun mixConsoleTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Console de mixage live" else "Live Mix Console"
    fun mixConsoleSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Faders par piste avec VU-mètres crête en temps réel, Mute / Solo / Verrouillage."
    } else {
        "Per-track faders with real-time peak VU meters, Mute / Solo / Lock."
    }
    fun masterLabel(lang: AppLanguage) = "MASTER"
    fun peakLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Crête" else "Peak"

    // Master 3-Band EQ
    fun masterEqTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Égaliseur master 3 bandes" else "3-Band Master EQ"
    fun masterEqDesc(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Courbe visuelle Low / Mid / High appliquée en temps réel sur le bus master."
    } else {
        "Visual Low / Mid / High response curve processed live on the master bus."
    }
    fun eqLow(lang: AppLanguage) = if (lang == AppLanguage.FR) "Graves (260 Hz)" else "Low (260 Hz)"
    fun eqMid(lang: AppLanguage) = if (lang == AppLanguage.FR) "Médiums" else "Mid"
    fun eqHigh(lang: AppLanguage) = if (lang == AppLanguage.FR) "Aigus (3,2 kHz)" else "High (3.2 kHz)"
    fun reset(lang: AppLanguage) = if (lang == AppLanguage.FR) "Réinit." else "Reset"

    // BPM Stereo Delay
    fun delayTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Delay stéréo sync BPM" else "BPM-Synced Stereo Delay"
    fun delayDesc(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Écho ping-pong gauche/droite synchronisé au tempo du projet."
    } else {
        "Left/right ping-pong echo locked to the project tempo."
    }
    fun delayMixLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Dosage Wet" else "Wet Mix"
    fun delayFeedbackLabel(lang: AppLanguage) = "Feedback"

    // Live Keyboard & Chord Pads
    fun liveKeyboardTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Clavier virtuel live" else "Live Virtual Keyboard"
    fun chordPadsTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Pads d'accords diatoniques" else "Diatonic Chord Pads"
    fun seventhLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "7e" else "7th"
    fun stampChord(lang: AppLanguage) = if (lang == AppLanguage.FR) "Écoute & pose" else "Play & stamp"
    fun auditionOnly(lang: AppLanguage) = if (lang == AppLanguage.FR) "Écoute" else "Audition"
    fun progressionGenTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Générateur de progressions" else "Chord Progression Generator"
    fun shuffle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Mélanger" else "Shuffle"
    fun applyProgression(lang: AppLanguage) = if (lang == AppLanguage.FR) "Appliquer" else "Apply"
    fun previewProgression(lang: AppLanguage) = if (lang == AppLanguage.FR) "Écouter" else "Preview"

    // AI Role Prompts
    fun rolePromptsTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Prompts rapides par rôle musical" else "Quick Role Prompt Templates"
    fun rolePromptsHint(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Touchez un rôle pour pré-remplir une instruction précise selon votre style."
    } else {
        "Tap a role to prefill a focused creative instruction for your track."
    }

    // Offline Preset Sound Manager
    fun presetManagerTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Gestionnaire de presets hors ligne" else "Offline Sound Preset Manager"
    fun presetManagerSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Sauvegardez, chargez et partagez vos configurations synthé et effets DSP en JSON local."
    } else {
        "Save, load, and share custom synthesizer and DSP effect configurations locally as JSON."
    }
    fun saveCurrentPreset(lang: AppLanguage) = if (lang == AppLanguage.FR) "Sauver actuel" else "Save Current"
    fun importPresetBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Importer" else "Import"
    fun exportAllPresetsBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Exporter JSON" else "Export JSON"
    fun shareBankBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Partager banque" else "Share Bank"
    fun loadPresetBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Charger" else "Load"
    fun sharePresetBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Partager" else "Share"
    fun copyJsonBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Copier JSON" else "Copy JSON"
    fun duplicateBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Dupliquer" else "Duplicate"
    fun deleteBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Supprimer" else "Delete"
    fun searchPresetsHint(lang: AppLanguage) = if (lang == AppLanguage.FR) "Rechercher un preset ou effet..." else "Search presets or FX..."
    fun allFilter(lang: AppLanguage) = if (lang == AppLanguage.FR) "Tous" else "All"
    fun favoritesFilter(lang: AppLanguage) = if (lang == AppLanguage.FR) "Favoris" else "Favorites"
    fun mineFilter(lang: AppLanguage) = if (lang == AppLanguage.FR) "Mes presets" else "Mine"
    fun factoryBadge(lang: AppLanguage) = if (lang == AppLanguage.FR) "Usine" else "Factory"
    fun customBadge(lang: AppLanguage) = if (lang == AppLanguage.FR) "Perso" else "Custom"

    // Navigation & Common
    fun navHome(lang: AppLanguage) = if (lang == AppLanguage.FR) "Accueil" else "Home"
    fun navCreate(lang: AppLanguage) = if (lang == AppLanguage.FR) "Créer" else "Create"
    fun addBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Ajouter" else "Add"
    fun cancelBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Annuler" else "Cancel"
    fun closeBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Fermer" else "Close"
    fun saveBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Enregistrer" else "Save"
    fun undoBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Annuler" else "Undo"
    fun redoBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Rétablir" else "Redo"

    // Home Screen
    fun homeCreateWithAi(lang: AppLanguage) = if (lang == AppLanguage.FR) "Créer avec l'IA" else "Create with AI"
    fun homeRandomTrack(lang: AppLanguage) = if (lang == AppLanguage.FR) "Aléatoire" else "Random"
    fun homeContinueProject(lang: AppLanguage) = if (lang == AppLanguage.FR) "Ouvrir Studio" else "Open Studio"
    fun homeProjectsTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Mes projets récents" else "Recent Projects"
    fun homeBundleTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Pack Projet hors ligne (.json)" else "Offline Project Bundle (.json)"
    fun homeBundleExport(lang: AppLanguage) = if (lang == AppLanguage.FR) "Exporter Pack" else "Export Bundle"
    fun homeBundleImport(lang: AppLanguage) = if (lang == AppLanguage.FR) "Importer Pack" else "Import Bundle"
    fun homeBundleShare(lang: AppLanguage) = if (lang == AppLanguage.FR) "Partager Pack" else "Share Bundle"

    // AI Critique & One-Tap Fixes
    fun critiqueTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Critique IA Mix & Arrangement" else "AI Mix & Arrangement Critique"
    fun critiqueSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Analyse locale temps réel avec correctifs en un clic et Annuler."
    } else {
        "Real-time local diagnostics with one-tap fixes and safe Undo."
    }
    fun critiqueApplyFix(lang: AppLanguage) = if (lang == AppLanguage.FR) "Corriger" else "Apply Fix"
    fun critiqueApplyAll(lang: AppLanguage) = if (lang == AppLanguage.FR) "Tout corriger (sûr)" else "Apply Safe Batch"
    fun critiqueHealthy(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Mix et arrangement équilibrés — aucun problème critique détecté."
    } else {
        "Mix and arrangement look balanced — no critical issues detected."
    }
    fun critiqueScoreLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Score Santé" else "Health Score"

    // Live Recording
    fun recLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "ENREG." else "REC"
    fun recArmed(lang: AppLanguage) = if (lang == AppLanguage.FR) "Enreg. actif" else "Recording armed"
    fun recQuantize(lang: AppLanguage) = if (lang == AppLanguage.FR) "Quantifier" else "Quantize"
    fun recOverdub(lang: AppLanguage) = if (lang == AppLanguage.FR) "Superposer" else "Overdub"
    fun recTargetLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Piste :" else "Track:"

    // Arpeggiator & Strum
    fun arpTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Arpégiateur & Strum d'accords" else "Arpeggiator & Chord Strum"
    fun arpMode(lang: AppLanguage) = if (lang == AppLanguage.FR) "Mode" else "Mode"
    fun arpRate(lang: AppLanguage) = if (lang == AppLanguage.FR) "Vitesse" else "Rate"
    fun arpOctaves(lang: AppLanguage) = if (lang == AppLanguage.FR) "Octaves" else "Octaves"
    fun arpGate(lang: AppLanguage) = if (lang == AppLanguage.FR) "Durée (Gate)" else "Gate"
    fun arpStrum(lang: AppLanguage) = if (lang == AppLanguage.FR) "Strum accords" else "Chord Strum"

    // Interactive Arrangement Editor
    fun arrangeEditorTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Éditeur de timeline interactif" else "Interactive Arrangement Timeline"
    fun arrangeAddSection(lang: AppLanguage) = if (lang == AppLanguage.FR) "+ Section" else "+ Section"
    fun arrangeBars(lang: AppLanguage) = if (lang == AppLanguage.FR) "mes." else "bars"
    fun arrangeEnergy(lang: AppLanguage) = if (lang == AppLanguage.FR) "Énergie" else "Energy"
    fun arrangeActiveTracks(lang: AppLanguage) = if (lang == AppLanguage.FR) "Pistes actives" else "Active Tracks"

    // Send Automation & Extra DSP FX
    fun sendAutoTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Automation par piste (16 pas)" else "Per-Track Send Automation (16 steps)"
    fun laneVolume(lang: AppLanguage) = if (lang == AppLanguage.FR) "Volume" else "Volume"
    fun laneReverb(lang: AppLanguage) = if (lang == AppLanguage.FR) "Envoi Reverb" else "Reverb Send"
    fun laneDelay(lang: AppLanguage) = if (lang == AppLanguage.FR) "Envoi Delay" else "Delay Send"
    fun extraFxTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Effets créatifs analogiques & Lo-Fi" else "Analog & Lo-Fi Creative FX"
    fun extraFxDesc(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Bitcrusher, Phaser stéréo et Tape Wobble appliqués en direct sur le bus master."
    } else {
        "Live Bitcrusher, Stereo Phaser, and Tape Wobble processed on the master bus."
    }
    fun fxBitcrushDepth(lang: AppLanguage) = if (lang == AppLanguage.FR) "Bitcrusher (Quantif.)" else "Bitcrusher (Bits)"
    fun fxBitcrushRate(lang: AppLanguage) = if (lang == AppLanguage.FR) "Réduction échantillonnage" else "Downsample Factor"
    fun fxPhaserDepth(lang: AppLanguage) = if (lang == AppLanguage.FR) "Phaser stéréo" else "Stereo Phaser"
    fun fxPhaserRate(lang: AppLanguage) = if (lang == AppLanguage.FR) "Vitesse Phaser" else "Phaser Rate"
    fun fxTapeWobble(lang: AppLanguage) = if (lang == AppLanguage.FR) "Tape Wobble (Wow/Flutter)" else "Tape Wobble (Wow/Flutter)"

    // Screen Headers
    fun directorTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Directeur Musical IA" else "AI Music Director"
    fun settingsTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Fournisseurs IA & Réglages" else "AI Providers & Settings"
    fun settingsSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Routage hybride • APIs locales/cloud chiffrées • LLMs embarqués ≤1 Go"
    } else {
        "Hybrid AI Routing • Encrypted OpenAI-Compatible APIs • Local LLMs ≤1 GB"
    }
    fun createTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Studio Créatif" else "Creative Studio"
    fun createSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Paroles, pochettes SVG/PNG et script structuré synchronisés au morceau."
    } else {
        "Lyrics, SVG/PNG cover art, and structured music script synced to your track."
    }
    fun tabLabel(lang: AppLanguage, raw: String): String = when (raw) {
        "LIVE" -> if (lang == AppLanguage.FR) "Live & XY" else "Live"
        "DRUMS" -> if (lang == AppLanguage.FR) "Batterie" else "Drums"
        "PIANO_ROLL" -> "Piano Roll"
        "SYNTH" -> if (lang == AppLanguage.FR) "Synthé" else "Synth"
        "ARRANGE" -> if (lang == AppLanguage.FR) "Structure" else "Arrange"
        "MIX_EXPORT" -> if (lang == AppLanguage.FR) "Mix & Export" else "Mix & Export"
        "PRESETS" -> "Presets"
        "SAMPLES" -> if (lang == AppLanguage.FR) "Échantillons" else "Samples"
        else -> raw
    }

    // V2.6 Studio Ergonomics, FM/Wavetable, Slicer, Background Media & AI Sections
    fun undoHistoryTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Historique Annuler / Rétablir" else "Undo / Redo History"
    fun undoHistoryEmpty(lang: AppLanguage) = if (lang == AppLanguage.FR) "Aucune édition enregistrée pour le moment." else "No edits recorded yet."
    fun backgroundAudioLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Lecture arrière-plan & verrouillé" else "Background & Lockscreen Audio"
    fun fmWavetableTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Moteur FM & Wavetable + Matrice Mod" else "FM & Wavetable Engine + Mod Matrix"
    fun modMatrixTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Matrice de modulation (4 emplacements)" else "Modulation Matrix (4 Slots)"
    fun slicerTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Découpeur de transitoires (Sample Slicer)" else "Transient Audio Slicer"
    fun slicerSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Découpez un sample ou une boucle en tranches et envoyez-les sur les pads batterie."
    } else {
        "Chop any sample or loop into transient slices and map them across drum pads."
    }
    fun companionPaneTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Panneau Studio Compagnon" else "Studio Companion Rack"
    fun aiSectionGenTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Générateur IA de Sections Musicales" else "AI Song Section Generator"
    fun aiSectionGenSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Crée Intro, Build-Up, Drop, Bridge/Break et Outro adaptés au BPM et à la gamme."
    } else {
        "Generate cohesive Intro, Build-Up, Drop, Bridge/Break, and Outro tuned to BPM & key."
    }

    // V2.7 Live Audio Recording, MIDI Hardware, Compact Mode & AI Transitions
    fun liveAudioTrackTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Piste Audio Live & Overdub" else "Live Audio & Overdub Track"
    fun liveAudioTrackSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Enregistrez voix ou instruments avec métronome, décompte, correction de hauteur et doubleur stéréo."
    } else {
        "Record live vocals or instruments with synced metronome, count-in, pitch correction, and stereo doubler."
    }
    fun metronomeLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Métronome" else "Metronome"
    fun countInLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Décompte 1 mesure" else "1-Bar Count-In"
    fun countInBeatText(lang: AppLanguage, beat: Int) = if (lang == AppLanguage.FR) "Décompte: $beat" else "Count-in: $beat"
    fun pitchCorrectionLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Correction Pitch Gamme" else "Scale Pitch Correction"
    fun chorusDoublerLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Doubleur Chœur Stéréo" else "Stereo Chorus Doubler"
    fun midiHardwareTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Clavier MIDI USB / Bluetooth" else "USB & Bluetooth MIDI Keyboard"
    fun midiHardwareSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Connectez un clavier ou contrôleur MIDI matériel pour jouer et enregistrer en direct."
    } else {
        "Connect hardware USB or Bluetooth MIDI controllers to play synths and record live notes."
    }
    fun midiScanBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Actualiser Périphériques" else "Refresh Devices"
    fun midiConnected(lang: AppLanguage) = if (lang == AppLanguage.FR) "Connecté" else "Connected"
    fun midiDisconnected(lang: AppLanguage) = if (lang == AppLanguage.FR) "Déconnecté" else "Disconnected"
    fun midiTargetTrackLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Piste Cible MIDI" else "MIDI Target Track"
    fun midiArmLiveRecordLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Armer Enregistrement Direct" else "Arm Live Recording"
    fun compactStudioModeLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Mode Studio Compact" else "Compact Studio Mode"
    fun compactStudioModeDesc(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Masque les racks DSP avancés pour composer plus rapidement sur petits écrans."
    } else {
        "Hides advanced DSP racks to streamline workflow and compose faster on mobile."
    }
    fun aiTransitionsTitle(lang: AppLanguage) = if (lang == AppLanguage.FR) "Transitions & Fills IA" else "AI Transitions & Fills"
    fun aiTransitionsSubtitle(lang: AppLanguage) = if (lang == AppLanguage.FR) {
        "Génère des risers FX bruit blanc, breaks batterie et sweeps de filtre entre les sections."
    } else {
        "Injects white-noise FX risers, snare/tom drum fills, and filter sweeps between song sections."
    }
    fun generateAiTransitionsBtn(lang: AppLanguage) = if (lang == AppLanguage.FR) "Générer Transitions & Fills" else "Generate Transitions & Fills"
    fun pianoRollZoomLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Zoom" else "Zoom"
    fun velocityLaneLabel(lang: AppLanguage) = if (lang == AppLanguage.FR) "Vélocités" else "Velocity Lane"
}
