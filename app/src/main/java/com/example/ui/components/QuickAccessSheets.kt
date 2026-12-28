package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import android.content.ClipData
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import com.example.domain.model.MusicProject
import com.example.domain.music.SynthPresetLibrary
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode

data class QuickGenreBrief(
    val label: String,
    val genre: String,
    val mood: String,
    val bpm: Int,
    val key: String,
    val scale: String,
    val durationSec: Int,
    val brief: String,
)

val curatedGenreBriefs: List<QuickGenreBrief> = listOf(
    QuickGenreBrief(
        label = "Deep House 124",
        genre = "Deep House",
        mood = "Hypnotic",
        bpm = 124,
        key = "F#",
        scale = "MINOR",
        durationSec = 180,
        brief = "Crée un morceau Deep House hypnotique à 124 BPM en F# minor, 3 min, basse analogique profonde, accords Rhodes chauds, percussions organiques et mastering Club Transparent.",
    ),
    QuickGenreBrief(
        label = "Melodic Techno 128",
        genre = "Melodic Techno",
        mood = "Dark",
        bpm = 128,
        key = "A",
        scale = "MINOR",
        durationSec = 180,
        brief = "Melodic Techno sombre et progressif à 128 BPM en A minor, 3 min, lead supersaw évolutif, acid 303 discret, arpège hypnotique et mastering Peak Punch.",
    ),
    QuickGenreBrief(
        label = "Afro House 122",
        genre = "Afro House",
        mood = "Organic",
        bpm = 122,
        key = "G",
        scale = "MINOR",
        durationSec = 180,
        brief = "Afro House organique à 122 BPM en G minor, 3 min, percussions tribales syncopées, kalimba chaude, sub bass ronde et accords évolutifs.",
    ),
    QuickGenreBrief(
        label = "Synthwave 108",
        genre = "Synthwave",
        mood = "Euphoric",
        bpm = 108,
        key = "A",
        scale = "MINOR",
        durationSec = 150,
        brief = "Synthwave nostalgique années 80 à 108 BPM en A minor, 2m30, pads analogiques larges, arpégiateur rétro entraînant et drop cinématique.",
    ),
    QuickGenreBrief(
        label = "Lo-Fi Chill 84",
        genre = "Lo-Fi Chill",
        mood = "Melancholic",
        bpm = 84,
        key = "D",
        scale = "DORIAN",
        durationSec = 120,
        brief = "Beat Lo-Fi Chill mélancolique à 84 BPM en D dorian, 2 min, piano Rhodes vinyle, swing doux, basse ronde et mastering Warm Tape.",
    ),
    QuickGenreBrief(
        label = "Drum & Bass 174",
        genre = "Drum & Bass",
        mood = "Aggressive",
        bpm = 174,
        key = "E",
        scale = "MINOR",
        durationSec = 150,
        brief = "Drum & Bass énergique à 174 BPM en E minor, 2m30, reese bass puissante, break rythmique serré, pads atmosphériques et mastering Peak Punch.",
    ),
    QuickGenreBrief(
        label = "Reggaeton 96",
        genre = "Reggaeton",
        mood = "Euphoric",
        bpm = 96,
        key = "C#",
        scale = "MINOR",
        durationSec = 120,
        brief = "Instrumentale Reggaeton moderne à 96 BPM en C# minor, 2 min, 808 sub glide, pluck mélodique accrocheur, groove dembow percutant.",
    ),
    QuickGenreBrief(
        label = "Ambient 76",
        genre = "Ambient",
        mood = "Dreamy",
        bpm = 76,
        key = "C",
        scale = "LYDIAN",
        durationSec = 240,
        brief = "Voyage Ambient cinématique à 76 BPM en C lydian, 4 min, shimmer pad, chœurs éthérés, piano doux, mastering Wide Cinema.",
    ),
    QuickGenreBrief(
        label = "Amapiano 112",
        genre = "Amapiano",
        mood = "Organic",
        bpm = 112,
        key = "F",
        scale = "MINOR",
        durationSec = 180,
        brief = "Amapiano groovy et chaleureux à 112 BPM en F minor, 3 min, log drum profond, piano Rhodes jazz, shakers swing et mastering Club Transparent.",
    ),
    QuickGenreBrief(
        label = "UK Garage 132",
        genre = "UK Garage",
        mood = "Euphoric",
        bpm = 132,
        key = "C",
        scale = "MINOR",
        durationSec = 150,
        brief = "UK Garage 2-step nerveux à 132 BPM en C minor, 2m30, basse organ percutante, charleys syncopés, accords dub stabs et mastering Peak Punch.",
    ),
)

@Composable
fun StudioQuickHubDialog(
    project: MusicProject,
    isPlaying: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onKeepVersion: () -> Unit,
    onApplyDirective: (String, String) -> Unit,
    onGenerateRandom: () -> Unit,
    onExportMidi: () -> Unit,
    onExportWav: () -> Unit,
    onShareScript: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
    onOpenHelp: () -> Unit,
    onResetProject: () -> Unit,
    quickActionsOrder: List<String> = emptyList(),
    onUpdateQuickActionsOrder: (List<String>) -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    var showCustomizeQuickOrder by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 680.dp)
                .testTag("studio_quick_hub_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Column {
                            Text("Accès Rapide Studio", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${project.bpm} BPM • ${project.rootKey.displayName} ${project.scale.displayName} • ~${project.durationSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onOpenHelp) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Aide Studio")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Transport + Undo/Redo/Save Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = onTogglePlay,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_hub_play_button"),
                        ) {
                            Icon(
                                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPlaying) "Pause" else "Lecture")
                        }
                        FilledTonalButton(
                            onClick = onUndo,
                            enabled = canUndo,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Annuler", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalButton(
                            onClick = onRedo,
                            enabled = canRedo,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Rétablir", modifier = Modifier.size(18.dp))
                        }
                        FilledTonalButton(
                            onClick = {
                                onKeepVersion()
                                onDismiss()
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Sauvegarder snapshot", modifier = Modifier.size(18.dp))
                        }
                    }

                    // Quick Navigation
                    Text("Navigation rapide", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickNavPill("Accueil", Icons.Rounded.Home) { onNavigateRoute("home"); onDismiss() }
                        QuickNavPill("IA Director", Icons.Rounded.AutoAwesome) { onNavigateRoute("director"); onDismiss() }
                        QuickNavPill("Studio", Icons.Rounded.GraphicEq) { onNavigateRoute("workspace"); onDismiss() }
                        QuickNavPill("Créer", Icons.Rounded.Palette) { onNavigateRoute("create"); onDismiss() }
                        QuickNavPill("Paramètres", Icons.Rounded.Settings) { onNavigateRoute("settings"); onDismiss() }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Quick Studio & AI Actions
                    Text("Quick Actions IA & Mastering", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val quickActions = listOf(
                        Triple("SURPRISE", "Surprise Seed", Icons.Rounded.Casino),
                        Triple("BALANCE_MIX", "Équilibrer Mix", Icons.Rounded.Tune),
                        Triple("INCREASE_ENERGY", "+ Énergie", Icons.Rounded.Bolt),
                        Triple("DECREASE_ENERGY", "- Énergie", Icons.Rounded.Tune),
                        Triple("MORE_MELODIC", "+ Mélodique", Icons.Rounded.AutoAwesome),
                        Triple("MORE_RHYTHMIC", "+ Rythmique", Icons.Rounded.GraphicEq),
                        Triple("MASTER_CLUB", "Master Club", Icons.Rounded.Tune),
                        Triple("MASTER_WARM", "Master Warm", Icons.Rounded.Tune),
                        Triple("MASTER_CINEMA", "Wide Cinema", Icons.Rounded.Tune),
                        Triple("ADAPT_DURATION_60", "Format 60s", Icons.Rounded.Tune),
                        Triple("ADAPT_DURATION_120", "Format 2m", Icons.Rounded.Tune),
                        Triple("ADAPT_DURATION_180", "Format 3m", Icons.Rounded.Tune),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        quickActions.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                pair.forEach { (key, label, icon) ->
                                    OutlinedButton(
                                        onClick = {
                                            if (key == "SURPRISE") onGenerateRandom()
                                            else onApplyDirective(key, label)
                                            onDismiss()
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("quick_hub_action_${key.lowercase()}"),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                    ) {
                                        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Quick Export
                    Text("Export & Partage rapide", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = { onExportMidi(); onDismiss() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("MIDI", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onExportWav(); onDismiss() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("WAV", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onShareScript(); onDismiss() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Script", maxLines = 1)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Instant Theme Switcher
                    Text("Thème instantané", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ThemeModeAndAccentCompactPicker(
                        themeMode = themeMode,
                        accentPalette = accentPalette,
                        onThemeModeChange = onThemeModeChange,
                        onAccentChange = onAccentChange,
                    )

                    // Quick Action Order Customization
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { showCustomizeQuickOrder = !showCustomizeQuickOrder }) {
                            Text(if (showCustomizeQuickOrder) "Masquer ordre Accueil" else "Personnaliser barre Accueil")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { onDismiss(); onOpenWiki() }) {
                                Text("Wiki IA")
                            }
                            TextButton(onClick = { onDismiss(); onOpenAbout() }) {
                                Text("À propos")
                            }
                        }
                    }
                    if (showCustomizeQuickOrder && quickActionsOrder.isNotEmpty()) {
                        val labels = mapOf(
                            "BALANCE_MIX" to "Équilibrer",
                            "MASTER_CLUB" to "Master Club",
                            "INCREASE_ENERGY" to "+ Énergie",
                            "ADAPT_DURATION_120" to "Durée 2m",
                            "MORE_MELODIC" to "+ Mélodique",
                            "MORE_RHYTHMIC" to "+ Rythmique",
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            quickActionsOrder.forEachIndexed { idx, key ->
                                FilterChip(
                                    selected = idx == 0,
                                    onClick = {
                                        if (idx > 0) {
                                            val next = listOf(key) + quickActionsOrder.filterNot { it == key }
                                            onUpdateQuickActionsOrder(next)
                                        }
                                    },
                                    label = {
                                        Text("${idx + 1}. ${labels[key] ?: key}${if (idx > 0) " ↑" else ""}")
                                    },
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = {
                                onResetProject()
                                onDismiss()
                            },
                        ) {
                            Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nouveau projet")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun QuickThemePickerDialog(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_theme_picker_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Thèmes Studio (${AccentPalette.entries.size} palettes)", style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
                ThemeModeAndAccentCompactPicker(
                    themeMode = themeMode,
                    accentPalette = accentPalette,
                    onThemeModeChange = onThemeModeChange,
                    onAccentChange = onAccentChange,
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Appliquer")
                }
            }
        }
    }
}

@Composable
fun ThemeModeAndAccentCompactPicker(
    themeMode: ThemeMode,
    accentPalette: AccentPalette,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                    onClick = { onThemeModeChange(mode) },
                    selected = themeMode == mode,
                    modifier = Modifier.testTag("theme_quick_${mode.name.lowercase()}"),
                ) {
                    Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccentPalette.entries.forEach { accent ->
                val selected = accentPalette == accent
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onAccentChange(accent) }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                        .testTag("accent_quick_${accent.name.lowercase()}"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(accent.previewColor)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Sélectionné",
                                tint = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        accent.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(
                        accent.tagline,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun AiQuickActionsDialog(
    onDismiss: () -> Unit,
    onSelectTemplate: (QuickGenreBrief) -> Unit,
    onApplyDirective: (String, String) -> Unit,
    onLaunchAutopilot: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 650.dp)
                .testTag("ai_quick_actions_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Templates & Quick Actions IA", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
                Text(
                    "Choisissez un modèle de morceau (métriques, BPM, tonalité, durée, mastering) ou déclenchez une action rapide.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Templates de styles (1 clic)", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    curatedGenreBriefs.forEach { tpl ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectTemplate(tpl)
                                    onDismiss()
                                }
                                .testTag("ai_tpl_${tpl.genre.lowercase().replace(" ", "_").replace("&", "n")}"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(tpl.label, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${tpl.key} ${tpl.scale} • ${tpl.durationSec}s",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    tpl.brief,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Actions rapides immédiates", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    val ops = listOf(
                        "MORE_CREATIVE" to "+ Créatif",
                        "MORE_MINIMAL" to "+ Minimal",
                        "MORE_MELODIC" to "+ Mélodique",
                        "MORE_RHYTHMIC" to "+ Rythmique",
                        "INCREASE_ENERGY" to "+ Énergie",
                        "DECREASE_ENERGY" to "- Énergie",
                        "BALANCE_MIX" to "Équilibrer Mix",
                        "RANDOM_CHORDS" to "Nouveaux Accords",
                        "RANDOM_PRESET" to "Nouveaux Presets",
                        "RANDOM_ARRANGEMENT" to "Nouvelle Structure",
                        "MASTER_CLUB" to "Master Club",
                        "MASTER_WARM" to "Master Warm Tape",
                        "MASTER_CINEMA" to "Wide Cinema",
                        "MASTER_STREAMING" to "Master Streaming",
                        "ADAPT_DURATION_60" to "Durée 60s",
                        "ADAPT_DURATION_120" to "Durée 2m",
                        "ADAPT_DURATION_180" to "Durée 3m",
                    )
                    ops.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { (key, label) ->
                                OutlinedButton(
                                    onClick = {
                                        onApplyDirective(key, label)
                                        onDismiss()
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onLaunchAutopilot()
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Lancer le Pipeline Complet (17 étapes)")
                    }
                }
            }
        }
    }
}

@Composable
fun StudioHelpDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .testTag("studio_help_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Guide Rapide Melody Lab", style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HelpSection(
                        title = "1. Compositeur IA (Métriques, Partition & Script)",
                        body = "Comme un studio intelligent : l'IA ne génère pas un MP3 opaque. Elle conçoit les métriques (BPM, durée, tonalité, LUFS), les grilles d'accords/notes, assigne les ${SynthPresetLibrary.allPresets.size} presets synthé DSP + vos samples, puis produit un script structuré et validé avant exécution.",
                    )
                    HelpSection(
                        title = "2. Les 4 Modes de Contrôle",
                        body = "• Manuel : contrôle total solo dans le Studio.\n• Assisté : l'IA propose des idées & actions rapides validées par vous.\n• Auto : pipeline complet 17 étapes avec backup.\n• Surprise : génération aléatoire reproductible par seed.",
                    )
                    HelpSection(
                        title = "3. API Gratuites, Mode B Local & Fallback",
                        body = "Dans Settings, utilisez les templates en 1 clic (OpenRouter :free, Groq, Mistral, HuggingFace) ou scannez Ollama / LM Studio en local. La bascule auto Mode A ↔ Mode B protège chaque requête.",
                    )
                    HelpSection(
                        title = "4. Popup Intelligent, Verrouillage & Exports",
                        body = "Le bouton IA (★) ouvre le Popup Intelligent qui analyse votre écran actif, l'accord harmonique et l'écrêtage en direct. Verrouillez (🔒) vos pistes préférées avant toute régénération. Personnalisez parmi ${AccentPalette.entries.size} palettes (dont AMOLED) et exportez en MIDI, WAV, FLAC, stems ou Profil Portable JSON.",
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenWiki()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Wiki & IA")
                    }
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onOpenSettings()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Réglages")
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("OK")
                    }
                }
            }
        }
    }
}

@Composable
fun ScriptPreviewDialog(
    title: String,
    scriptText: String,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 600.dp)
                .testTag("script_preview_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Script Musical — $title", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Fermer")
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 390.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = scriptText,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Melody Lab Script", scriptText)))
                                copied = true
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (copied) "Copié !" else "Copier")
                    }
                    Button(
                        onClick = { onShare(); onDismiss() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Partager")
                    }
                }
            }
        }
    }
}

@Composable
private fun HelpSection(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuickNavPill(label: String, icon: ImageVector, onClick: () -> Unit) {
    FilterChip(
        selected = false,
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(label) },
    )
}
