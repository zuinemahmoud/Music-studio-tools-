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
}
