package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ai.AiCriteriaSpec
import com.example.domain.creative.MusicScriptGenerator
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.AutopilotStepStatus
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.ProjectSnapshot
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.domain.music.CompositionProposal
import com.example.domain.music.SynthPresetLibrary
import com.example.ui.StudioUiState
import com.example.ui.components.AiQuickActionsDialog
import com.example.domain.ai.AiMixCritiqueEngine
import com.example.domain.ai.CritiqueFixId
import com.example.domain.ai.GenreCritiqueProfile
import com.example.ui.components.AiCritiqueCard
import com.example.ui.components.AiStatusChip
import com.example.ui.components.SchemaAuditCard
import com.example.ui.components.ScriptPreviewDialog
import com.example.data.preferences.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.ui.components.curatedGenreBriefs

@Composable
fun AiDirectorScreen(
    uiState: StudioUiState,
    snapshots: List<ProjectSnapshot>,
    onSelectMode: (IntelligenceMode) -> Unit,
    onPromptChange: (String) -> Unit,
    onLaunchAutopilot: (String?) -> Unit,
    onPauseAutopilot: () -> Unit,
    onResumeAutopilot: () -> Unit,
    onStopAutopilot: () -> Unit,
    onApplyDirective: (String, String) -> Unit,
    onKeepVersion: () -> Unit,
    onRestoreSnapshot: (ProjectSnapshot) -> Unit,
    onRandomnessChange: (Int) -> Unit,
    onSeedChange: (Long) -> Unit,
    onToggleLock: (String) -> Unit,
    onGenerateRandomTrack: (Long?) -> Unit,
    onRawJsonChange: (String) -> Unit,
    onValidateApplyJson: () -> Unit,
    onGenerateVariants: () -> Unit = {},
    onApplyProposal: (CompositionProposal) -> Unit = {},
    onFixKey: () -> Unit = {},
    samples: List<AudioSampleItem> = emptyList(),
    onUpdateCriteria: ((AiCriteriaSpec) -> AiCriteriaSpec) -> Unit = {},
    onLaunchFromCriteria: () -> Unit = {},
    onOpenManualStudio: () -> Unit = {},
    onShareScript: () -> Unit = {},
    onOpenThemePicker: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenSmartPopup: () -> Unit = {},
    onApplyCritiqueFix: (CritiqueFixId) -> Unit = {},
    onApplyAllSafeCritiqueFixes: () -> Unit = {},
    critiqueProfile: GenreCritiqueProfile = GenreCritiqueProfile.AUTO,
    onSelectCritiqueProfile: (GenreCritiqueProfile) -> Unit = {},
    onGenerateAiSection: (SectionType) -> Unit = {},
    onGenerateFullSongArc: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var seedText by remember(uiState.randomConfig.seed) { mutableStateOf(uiState.randomConfig.seed.toString()) }
    var showSchemaInspector by remember { mutableStateOf(false) }
    var showCriteriaBuilder by remember { mutableStateOf(true) }
    var showAiQuickActionsDialog by remember { mutableStateOf(false) }
    var showScriptPreviewDialog by remember { mutableStateOf(false) }
    val lang = LocalAppLanguage.current

    if (showAiQuickActionsDialog) {
        AiQuickActionsDialog(
            onDismiss = { showAiQuickActionsDialog = false },
            onSelectTemplate = { tpl ->
                onPromptChange(tpl.brief)
                onUpdateCriteria {
                    it.copy(
                        genre = tpl.genre,
                        mood = tpl.mood,
                        bpm = tpl.bpm,
                        rootKey = tpl.key,
                        scale = tpl.scale,
                        targetDurationSec = tpl.durationSec,
                    )
                }
            },
            onApplyDirective = onApplyDirective,
            onLaunchAutopilot = { onLaunchAutopilot(null) },
        )
    }

    if (showScriptPreviewDialog) {
        ScriptPreviewDialog(
            title = uiState.currentProject.title,
            scriptText = uiState.currentProject.script.ifBlank { uiState.scriptBundle.structuredScript },
            onShare = onShareScript,
            onDismiss = { showScriptPreviewDialog = false },
        )
    }

    val quickBriefs = listOf(
        "Deep House 124 F#m" to "Crée-moi un morceau Deep House hypnotique à 124 BPM, en F# minor, avec une basse profonde, des percussions organiques, des synthés analogiques et une progression mélodique évolutive.",
        "Melodic Techno 128" to "Melodic Techno sombre et progressif à 128 BPM en A minor, 3 min, lead supersaw évolutif, acid 303 discret et mastering Peak Punch.",
        "Synthwave 108 Am" to "Create a nostalgic Synthwave track at 108 BPM in A minor with warm analog pads, punchy retro drums, driving arpeggiator and cinematic drop.",
        "Afro House 122 Gm" to "Organic Afro House groove at 122 BPM in G minor with hypnotic percussion, warm sub bass, Rhodes chords and evolving flute melody.",
        "Lo-Fi Chill 84 Dm" to "Beat Lo-Fi Chill mélancolique à 84 BPM en D dorian, 2 min, Rhodes vinyle, swing doux et mastering Warm Tape.",
        "Ambient 76 C Maj" to "Wide atmospheric Ambient journey at 76 BPM in C major with lush tape pads, soft piano motif and subtle shimmer FX.",
    )
    val moodPresets = listOf("Hypnotic", "Dark", "Euphoric", "Melancholic", "Organic", "Aggressive", "Dreamy", "Epic")
    val durationPresets = listOf(30 to "30s", 60 to "60s", 90 to "90s", 120 to "2:00", 180 to "3:00", 240 to "4:00")
    val masteringPresets = listOf("Club Transparent", "Peak Punch", "Warm Tape", "Wide Cinema", "Streaming Balanced")

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("director_lazy_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Quick Pop-up Toolbar + Mode Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(StudioStrings.directorTitle(lang), style = MaterialTheme.typography.headlineMedium)
                        Text(
                            uiState.intelligenceMode.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AiStatusChip(status = uiState.aiStatus)
                }

                // Helpful Pop-up Quick Toolbar
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = onOpenSmartPopup,
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (lang == AppLanguage.FR) "Popup IA" else "AI Popup") },
                        modifier = Modifier.testTag("ai_open_smart_popup"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showAiQuickActionsDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (lang == AppLanguage.FR) "Modèles & Actions" else "Templates & Actions") },
                        modifier = Modifier.testTag("ai_open_quick_actions_dialog"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showScriptPreviewDialog = true },
                        leadingIcon = { Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (lang == AppLanguage.FR) "Voir Script" else "View Script") },
                        modifier = Modifier.testTag("ai_open_script_preview"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenThemePicker,
                        leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (lang == AppLanguage.FR) "Thèmes" else "Themes") },
                        modifier = Modifier.testTag("ai_open_theme_picker"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = onOpenHelp,
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text(if (lang == AppLanguage.FR) "Aide IA" else "AI Help") },
                        modifier = Modifier.testTag("ai_open_help_dialog"),
                    )
                }

                // Role-based Quick Prompt Templates
                val appLang = LocalAppLanguage.current
                val rolePrompts = remember(appLang, uiState.currentProject.bpm, uiState.currentProject.rootKey, uiState.currentProject.scale) {
                    val keyLabel = "${uiState.currentProject.rootKey.displayName} ${uiState.currentProject.scale.displayName}"
                    val bpm = uiState.currentProject.bpm
                    if (appLang == AppLanguage.FR) {
                        listOf(
                            "Beatmaker" to "En tant que beatmaker : propose un groove batterie punchy à $bpm BPM avec ghost notes, syncopes et variation de fin de mesure.",
                            "Bassiste" to "En tant que bassiste : écris une ligne de basse groovy et hypnotique en $keyLabel qui respire avec le kick (sidechain naturel).",
                            "Mélodiste" to "En tant que mélodiste : crée un motif accrocheur et mémorable en $keyLabel avec espace, appel-réponse et évolution sur 8 mesures.",
                            "Sound Designer" to "En tant que sound designer : façonne des timbres analogiques chaleureux avec filtres évolutifs, unison subtil et textures organiques.",
                            "Mix / Master" to "En tant qu'ingénieur mix/master : équilibre les niveaux, nettoie les graves, élargis la stéréo Mid/Side et vise -10.5 LUFS sans saturation.",
                            "Directeur Artistique" to "En tant que directeur artistique : structure un arc narratif complet (intro, montée, break émotionnel, drop, outro) à $bpm BPM.",
                        )
                    } else {
                        listOf(
                            "Beatmaker" to "As a beatmaker: craft a punchy drum groove at $bpm BPM with ghost notes, syncopation, and an end-of-bar fill variation.",
                            "Bassist" to "As a bassist: write a deep, hypnotic bassline in $keyLabel locked to the kick pocket with natural sidechain breathing.",
                            "Melodist" to "As a melodist: compose a memorable hook in $keyLabel using space, call-and-response phrasing, and an 8-bar evolution.",
                            "Sound Designer" to "As a sound designer: shape warm analog timbres with evolving filters, subtle unison detune, and organic stereo textures.",
                            "Mix / Master" to "As a mix/master engineer: balance levels, carve muddy lows, widen Mid/Side stereo image, and target -10.5 LUFS cleanly.",
                            "Creative Director" to "As a creative director: structure a compelling full arc (intro, build, emotional break, drop, outro) at $bpm BPM.",
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        StudioStrings.rolePromptsTitle(appLang),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rolePrompts.forEach { (role, templatePrompt) ->
                            FilterChip(
                                selected = false,
                                onClick = { onPromptChange(templatePrompt) },
                                label = { Text(role) },
                                modifier = Modifier.testTag("ai_role_prompt_${role.lowercase().replace(" ", "_").replace("/", "_")}"),
                            )
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    IntelligenceMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, IntelligenceMode.entries.size),
                            onClick = { onSelectMode(mode) },
                            selected = uiState.intelligenceMode == mode,
                            modifier = Modifier.testTag("mode_${mode.name.lowercase()}"),
                        ) {
                            Text(mode.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Live AI Mix & Arrangement Critique + One-Tap Fixes (Genre-Aware)
                val critiqueReport = remember(uiState.currentProject, critiqueProfile) {
                    AiMixCritiqueEngine.analyze(uiState.currentProject, critiqueProfile)
                }
                AiCritiqueCard(
                    report = critiqueReport,
                    onApplyFix = onApplyCritiqueFix,
                    onApplySafeBatch = onApplyAllSafeCritiqueFixes,
                    selectedProfile = critiqueProfile,
                    onSelectProfile = onSelectCritiqueProfile,
                )

                // Active Project Live Metrics Strip
                val proj = uiState.currentProject
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MetricPill("BPM", "${proj.bpm}")
                        MetricPill("KEY", "${proj.rootKey.displayName} ${proj.scale.displayName}")
                        MetricPill("DURÉE", "~${proj.durationSeconds}s (${proj.totalBars}m)")
                        MetricPill("MASTER", "${proj.mastering.targetLufs} LUFS")
                        MetricPill("PISTES", "${proj.tracks.size} (${proj.tracks.count { it.locked }} 🔒)")
                    }
                }
            }
        }

        // Prompt Brief Box (shared across Autopilot & Copilot)
        if (uiState.intelligenceMode == IntelligenceMode.AUTOPILOT || uiState.intelligenceMode == IntelligenceMode.COPILOT) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Brief Musical", style = MaterialTheme.typography.titleMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = {
                                        val pick = curatedGenreBriefs.random()
                                        onPromptChange(pick.brief)
                                        onUpdateCriteria {
                                            it.copy(
                                                genre = pick.genre,
                                                mood = pick.mood,
                                                bpm = pick.bpm,
                                                rootKey = pick.key,
                                                scale = pick.scale,
                                                targetDurationSec = pick.durationSec,
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("ai_random_brief_button"),
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Idée")
                                }
                                if (uiState.promptBrief.isNotBlank()) {
                                    IconButton(onClick = { onPromptChange("") }) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Effacer le brief")
                                    }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = uiState.promptBrief,
                            onValueChange = onPromptChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("director_brief_input"),
                            minLines = 3,
                            maxLines = 5,
                            label = { Text("Style, BPM, tonalité, durée, ambiance, sons & mastering") },
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickBriefs.forEach { (label, fullPrompt) ->
                                FilterChip(
                                    selected = uiState.promptBrief == fullPrompt,
                                    onClick = { onPromptChange(fullPrompt) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        if (uiState.intelligenceMode == IntelligenceMode.AUTOPILOT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!uiState.autopilotRunning) {
                                    Button(
                                        onClick = { onLaunchAutopilot(null) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("autopilot_launch_button"),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Create Complete Track")
                                    }
                                } else {
                                    Button(
                                        onClick = { if (uiState.autopilotPaused) onResumeAutopilot() else onPauseAutopilot() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("autopilot_pause_resume_button"),
                                    ) {
                                        Icon(
                                            if (uiState.autopilotPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (uiState.autopilotPaused) "Resume AI" else "Pause AI")
                                    }
                                    OutlinedButton(
                                        onClick = onStopAutopilot,
                                        modifier = Modifier.testTag("autopilot_stop_button"),
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = "Stop AI", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Stop")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Suno-Style Metric / Score / Script Criteria Composer
            item {
                val c = uiState.criteriaSpec
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCriteriaBuilder = !showCriteriaBuilder },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Suno-Style Criteria (Métriques, Partition & Script)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${c.genre} • ${c.mood} • ${c.bpm} BPM • ${c.rootKey} ${c.scale} • ${c.targetDurationSec}s • ${c.masteringProfile}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { showCriteriaBuilder = !showCriteriaBuilder }) {
                                Icon(
                                    if (showCriteriaBuilder) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Afficher ou masquer les critères",
                                )
                            }
                        }

                        if (showCriteriaBuilder) {
                            Text("Style / Genre", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MusicScriptGenerator.genrePresets.forEach { genre ->
                                    FilterChip(
                                        selected = c.genre == genre,
                                        onClick = { onUpdateCriteria { it.copy(genre = genre) } },
                                        label = { Text(genre) },
                                    )
                                }
                            }

                            Text("Ambiance / Mood", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                moodPresets.forEach { mood ->
                                    FilterChip(
                                        selected = c.mood == mood,
                                        onClick = { onUpdateCriteria { it.copy(mood = mood) } },
                                        label = { Text(mood) },
                                    )
                                }
                            }

                            Text("Durée cible (${c.targetDurationSec}s)", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                durationPresets.forEach { (sec, label) ->
                                    FilterChip(
                                        selected = c.targetDurationSec == sec,
                                        onClick = { onUpdateCriteria { it.copy(targetDurationSec = sec) } },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("criteria_duration_$sec"),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Tempo: ${c.bpm} BPM", style = MaterialTheme.typography.labelLarge)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onUpdateCriteria { it.copy(bpm = (it.bpm - 2).coerceIn(60, 200)) } },
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Diminuer BPM")
                                    }
                                    IconButton(
                                        onClick = { onUpdateCriteria { it.copy(bpm = (it.bpm + 2).coerceIn(60, 200)) } },
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Augmenter BPM")
                                    }
                                }
                            }
                            Slider(
                                value = c.bpm.toFloat(),
                                onValueChange = { v -> onUpdateCriteria { it.copy(bpm = v.toInt().coerceIn(60, 200)) } },
                                valueRange = 60f..200f,
                            )

                            Text("Tonalité & Gamme", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MusicalKey.entries.forEach { k ->
                                    FilterChip(
                                        selected = c.rootKey == k.displayName,
                                        onClick = { onUpdateCriteria { it.copy(rootKey = k.displayName) } },
                                        label = { Text(k.displayName) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                MusicalScale.entries.take(8).forEach { s ->
                                    FilterChip(
                                        selected = c.scale == s.name,
                                        onClick = { onUpdateCriteria { it.copy(scale = s.name) } },
                                        label = { Text(s.displayName) },
                                    )
                                }
                            }

                            Text("Mastering & Mix Target", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                masteringPresets.forEach { master ->
                                    FilterChip(
                                        selected = c.masteringProfile == master,
                                        onClick = { onUpdateCriteria { it.copy(masteringProfile = master) } },
                                        label = { Text(master) },
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text("Bibliothèque utilisateur + DSP", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            if (c.useUserSamples) "${samples.size} samples utilisateur + sons génériques DSP"
                                            else "Sons génériques DSP uniquement",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Switch(
                                    checked = c.useUserSamples,
                                    onCheckedChange = { checked -> onUpdateCriteria { it.copy(useUserSamples = checked) } },
                                    modifier = Modifier.testTag("criteria_use_samples_switch"),
                                )
                            }

                            // Quick Preset assignments for Melody & Bass
                            Text("Sons / Presets préférés (Mélodie & Basse)", style = MaterialTheme.typography.labelLarge)
                            val melodyPresetChoices = SynthPresetLibrary.allPresets.filter {
                                it.id in listOf("inst_piano", "inst_vinyl_rhodes", "inst_pluck", "inst_lead", "inst_supersaw", "inst_kalimba", "inst_koto", "inst_bell")
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                melodyPresetChoices.forEach { p ->
                                    val selected = c.preferredPresets[TrackType.MAIN_MELODY.name] == p.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onUpdateCriteria { spec ->
                                                val next = spec.preferredPresets.toMutableMap()
                                                if (selected) next.remove(TrackType.MAIN_MELODY.name)
                                                else next[TrackType.MAIN_MELODY.name] = p.id
                                                spec.copy(preferredPresets = next)
                                            }
                                        },
                                        label = { Text("Lead: ${p.name}") },
                                    )
                                }
                            }
                            val bassPresetChoices = SynthPresetLibrary.allPresets.filter {
                                it.id in listOf("inst_bass", "inst_sub", "inst_808", "inst_303", "inst_reese")
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                bassPresetChoices.forEach { p ->
                                    val selected = c.preferredPresets[TrackType.MAIN_BASS.name] == p.id
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            onUpdateCriteria { spec ->
                                                val next = spec.preferredPresets.toMutableMap()
                                                if (selected) next.remove(TrackType.MAIN_BASS.name)
                                                else next[TrackType.MAIN_BASS.name] = p.id
                                                spec.copy(preferredPresets = next)
                                            }
                                        },
                                        label = { Text("Bass: ${p.name}") },
                                    )
                                }
                            }

                            Button(
                                onClick = onLaunchFromCriteria,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("criteria_launch_button"),
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Générer Métriques, Partition & Script")
                            }
                        }
                    }
                }
            }
        }

        // AI Ideas & Quick Actions Card (visible in Assisted & Autopilot)
        if (uiState.intelligenceMode == IntelligenceMode.COPILOT || uiState.intelligenceMode == IntelligenceMode.AUTOPILOT) {
            item {
                val ideas = uiState.aiQuickIdeas.ifEmpty {
                    listOf(
                        "Ajouter un contre-chant arpégé sur la 2e moitié du drop.",
                        "Pousser le mastering Club (-9.5 LUFS) avec sidechain renforcé.",
                        "Adapter la structure à 120s ou 180s sans changer le groove.",
                    )
                }
                val defaultActions = listOf(
                    "BALANCE_MIX" to "Équilibrer Mix",
                    "MASTER_CLUB" to "Master Club",
                    "MASTER_WARM" to "Master Warm",
                    "MASTER_CINEMA" to "Wide Cinema",
                    "ADAPT_DURATION_60" to "Durée 60s",
                    "ADAPT_DURATION_120" to "Durée 2m",
                    "INCREASE_ENERGY" to "+ Énergie",
                    "DECREASE_ENERGY" to "- Énergie",
                    "MORE_MELODIC" to "+ Mélodique",
                    "MORE_RHYTHMIC" to "+ Rythmique",
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Idées IA & Actions Rapides", style = MaterialTheme.typography.titleMedium)
                        }
                        ideas.take(4).forEach { idea ->
                            Text(
                                "• $idea",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val mergedActions = (uiState.aiSuggestedActions.map { action ->
                            action to action.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
                        } + defaultActions).distinctBy { it.first }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            mergedActions.forEach { (actionKey, label) ->
                                OutlinedButton(
                                    onClick = { onApplyDirective(actionKey, label) },
                                    modifier = Modifier.testTag("quick_action_${actionKey.lowercase()}"),
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    }
                }
            }
        }

        // V2.3.0 Harmonic Coherence + Multi-Variant Composition Proposals
        item {
            val report = uiState.harmonicReport
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Harmonic Coherence & Proposals", style = MaterialTheme.typography.titleMedium)
                            val scoreText = if (report != null) {
                                "${report.scorePercent}% in-key • ${report.outOfKeyNotes} out-of-scale note(s)"
                            } else {
                                "Key check ready"
                            }
                            Text(
                                scoreText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if ((report?.outOfKeyNotes ?: 0) == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                            )
                        }
                        if ((report?.outOfKeyNotes ?: 0) > 0) {
                            OutlinedButton(
                                onClick = onFixKey,
                                modifier = Modifier.testTag("fix_key_button"),
                            ) { Text("Fix Key") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${uiState.compositionProposals.size} playable variants (locked tracks preserved)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onGenerateVariants,
                            modifier = Modifier.testTag("generate_variants_button"),
                        ) {
                            Text("New Variants")
                        }
                    }
                    if (uiState.compositionProposals.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            uiState.compositionProposals.forEach { proposal ->
                                Surface(
                                    modifier = Modifier.width(210.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            proposal.direction.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            proposal.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            proposal.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (proposal.lockedPreservedCount > 0) {
                                            Text(
                                                "Preserves ${proposal.lockedPreservedCount} locked track(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                        Button(
                                            onClick = { onApplyProposal(proposal) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("apply_proposal_${proposal.direction.name.lowercase()}"),
                                        ) {
                                            Text("Apply")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // V2.6 AI Song Section Generator (Intro / Build-Up / Drop / Bridge / Full Arc)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.testTag("director_ai_section_gen_card"),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(StudioStrings.aiSectionGenTitle(lang), style = MaterialTheme.typography.titleMedium)
                            Text(
                                StudioStrings.aiSectionGenSubtitle(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Button(
                            onClick = onGenerateFullSongArc,
                            modifier = Modifier.testTag("director_ai_full_arc_btn"),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (lang == AppLanguage.FR) "Arc Complet" else "Full Arc")
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            SectionType.INTRO to "+ Intro",
                            SectionType.GROOVE_INTRO to "+ Groove",
                            SectionType.BUILD_UP to "+ Build-Up",
                            SectionType.DROP to "+ Drop",
                            SectionType.BREAKDOWN to "+ Bridge / Break",
                            SectionType.OUTRO to "+ Outro",
                        ).forEach { (secType, label) ->
                            FilterChip(
                                selected = uiState.currentProject.arrangement.any { it.type == secType },
                                onClick = { onGenerateAiSection(secType) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("director_ai_sec_${secType.name.lowercase()}"),
                            )
                        }
                    }
                }
            }
        }

        // MODE-SPECIFIC CONTENT
        when (uiState.intelligenceMode) {
            IntelligenceMode.MANUAL -> {
                item {
                    val proj = uiState.currentProject
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_mode_card"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Mode Manuel (100% Contrôle Solo)", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                "Aucune modification automatique IA n'est appliquée. Vous contrôlez chaque note, piste, synthé, effet, groove et mastering directement dans le Studio.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Projet actif : ${proj.title} • ${proj.bpm} BPM • ${proj.rootKey.displayName} ${proj.scale.displayName} • ~${proj.durationSeconds}s • ${proj.mastering.presetName} (${proj.mastering.targetLufs} LUFS)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Button(
                                onClick = onOpenManualStudio,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_manual_studio_button"),
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ouvrir le Studio Manuel")
                            }
                        }
                    }
                }
            }

            IntelligenceMode.COPILOT -> {
                item {
                    Text("Copilot Proposals", style = MaterialTheme.typography.titleLarge)
                }
                items(uiState.copilotSuggestions, key = { it.id }) { sug ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = sug.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(text = sug.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = sug.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { onApplyDirective(sug.actionKey, sug.title) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            IntelligenceMode.AUTOPILOT -> {
                // Steering Directives
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Live Steering Controls", style = MaterialTheme.typography.titleMedium)
                        val directives = listOf(
                            "MORE_CREATIVE" to "More Creative",
                            "MORE_MINIMAL" to "More Minimal",
                            "MORE_MELODIC" to "More Melodic",
                            "MORE_RHYTHMIC" to "More Rhythmic",
                            "RANDOM_ARRANGEMENT" to "Regenerate Section",
                            "RANDOM_CHORDS" to "Change Direction",
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            directives.forEach { (key, label) ->
                                OutlinedButton(
                                    onClick = { onApplyDirective(key, label) },
                                    modifier = Modifier.testTag("directive_${key.lowercase()}"),
                                ) {
                                    Text(label)
                                }
                            }
                            Button(
                                onClick = onKeepVersion,
                                modifier = Modifier.testTag("keep_version_button"),
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Keep Version")
                            }
                        }
                    }
                }

                // 17-Step Workflow Progress
                item {
                    val doneCount = uiState.autopilotSteps.count { it.status == AutopilotStepStatus.DONE }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("17-Step Autopilot Pipeline", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "$doneCount / ${uiState.autopilotSteps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (uiState.autopilotSteps.isEmpty()) 0f
                                    else doneCount.toFloat() / uiState.autopilotSteps.size
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                            )
                            uiState.autopilotSteps.forEach { step ->
                                val dotColor = when (step.status) {
                                    AutopilotStepStatus.DONE -> MaterialTheme.colorScheme.tertiary
                                    AutopilotStepStatus.RUNNING -> MaterialTheme.colorScheme.primary
                                    AutopilotStepStatus.PAUSED -> MaterialTheme.colorScheme.secondary
                                    AutopilotStepStatus.FAILED -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.outline
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(dotColor),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${step.index}. ${step.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (step.status == AutopilotStepStatus.RUNNING) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                        Text(
                                            text = if (step.detail.isNotBlank()) "${step.module} • ${step.detail}" else step.module,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (step.status == AutopilotStepStatus.DONE) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            IntelligenceMode.RANDOM_CREATIVE -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Creative Randomness", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${uiState.randomConfig.randomnessPercent}% • ${uiState.randomConfig.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = uiState.randomConfig.randomnessPercent.toFloat(),
                                onValueChange = { onRandomnessChange(it.toInt()) },
                                valueRange = 0f..100f,
                                steps = 3,
                                modifier = Modifier.testTag("randomness_slider"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = seedText,
                                    onValueChange = { txt ->
                                        seedText = txt.filter { it.isDigit() }.take(10)
                                        seedText.toLongOrNull()?.let(onSeedChange)
                                    },
                                    label = { Text("Random Seed (reproducible)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onGenerateRandomTrack(seedText.toLongOrNull()) },
                                    modifier = Modifier.testTag("random_generate_seed_button"),
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Surprise Me")
                                }
                            }

                            Text("Lock Elements (preserve during regeneration)", style = MaterialTheme.typography.titleSmall)
                            val lockTargets = listOf("CHORDS", "MAIN_BASS", "SUB_BASS", "MAIN_MELODY", "DRUMS", "ARRANGEMENT")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                lockTargets.forEach { key ->
                                    val locked = key in uiState.randomConfig.lockedElements
                                    FilterChip(
                                        selected = locked,
                                        onClick = { onToggleLock(key) },
                                        leadingIcon = {
                                            Icon(
                                                if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = { Text(key.replace("_", " ")) },
                                    )
                                }
                            }

                            Text("Targeted Random Actions", style = MaterialTheme.typography.titleSmall)
                            val randomOps = listOf(
                                "RANDOM_MELODY" to "Random Melody",
                                "RANDOM_CHORDS" to "Random Chords",
                                "RANDOM_GROOVE" to "Random Groove",
                                "RANDOM_BASSLINE" to "Random Bass",
                                "RANDOM_PRESET" to "Random Preset",
                                "RANDOM_ARRANGEMENT" to "Random Arrange",
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                randomOps.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        pair.forEach { (opKey, label) ->
                                            OutlinedButton(
                                                onClick = { onApplyDirective(opKey, label) },
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Schema Validation Engine Inspector (Security Gatekeeper)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSchemaInspector = !showSchemaInspector },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Schema Validation Engine", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Zero-trust JSON gate before DSP execution",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(onClick = { showSchemaInspector = !showSchemaInspector }) {
                            Text(if (showSchemaInspector) "Hide" else "Inspect")
                        }
                    }

                    uiState.lastValidationReport?.let { report ->
                        SchemaAuditCard(
                            report = report,
                            commandCount = uiState.compiledCommands.size,
                        )
                    }

                    if (showSchemaInspector) {
                        OutlinedTextField(
                            value = uiState.rawPlanJsonEditor,
                            onValueChange = onRawJsonChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("schema_json_editor"),
                            label = { Text("MusicProjectPlan JSON (editable, validated)") },
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                        Button(
                            onClick = onValidateApplyJson,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("validate_apply_json_button"),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Validate & Execute Safe Commands")
                        }
                    }
                }
            }
        }

        // Snapshot History & Undo
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Version History & Undo (${snapshots.size})", style = MaterialTheme.typography.titleLarge)
            }
        }
        items(snapshots.take(8), key = { it.id }) { snap ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${snap.sourceMode} • ${snap.project.bpm} BPM • ${snap.project.rootKey.displayName} ${snap.project.scale.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onRestoreSnapshot(snap) }) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Restore snapshot", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun MetricPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    }
}
