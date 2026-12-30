package com.example.ui.screens.workspace

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.MusicProject
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import com.example.domain.music.OfflineSoundPresetStore
import com.example.domain.music.SoundPresetBundle
import com.example.domain.music.SoundPresetKind
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings

private enum class PresetFilterChip {
    ALL, SYNTH, DSP_FX, COMBINED, FAVORITES, MINE
}

@Composable
fun SoundPresetManagerSection(
    project: MusicProject,
    soundPresets: List<SoundPresetBundle>,
    favoriteIds: Set<String>,
    onSavePreset: (name: String, category: String, description: String, kind: SoundPresetKind, sourceTrack: TrackType, overwriteId: String?) -> Unit,
    onLoadPreset: (SoundPresetBundle, TrackType) -> Unit,
    onDuplicatePreset: (SoundPresetBundle) -> Unit,
    onDeletePreset: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAuditionChord: (List<Int>, OscillatorWaveform) -> Unit,
    onImportJson: (String) -> Unit,
    onExportAllJson: () -> String,
    onExportSingleJson: (SoundPresetBundle) -> String,
    onSharePresetIntent: (SoundPresetBundle) -> Intent,
    onShareAllIntent: () -> Intent,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val melodicTracks = remember(project.tracks) {
        project.tracks.filter { !it.type.isPercussive && it.type != TrackType.FX }
    }
    var targetTrackType by remember { mutableStateOf(melodicTracks.firstOrNull { it.type == TrackType.MAIN_MELODY }?.type ?: TrackType.MAIN_MELODY) }
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(PresetFilterChip.ALL) }

    var showSaveDialog by remember { mutableStateOf(false) }
    var editingBundle by remember { mutableStateOf<SoundPresetBundle?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importTextDraft by remember { mutableStateOf("") }
    var pendingExportSingle by remember { mutableStateOf<SoundPresetBundle?>(null) }

    val exportAllLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = onExportAllJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify(if (lang == AppLanguage.FR) "Banque de presets exportée (.json)." else "Preset bank exported (.json).")
            }.onFailure { err ->
                onNotify(if (lang == AppLanguage.FR) "Erreur export : ${err.localizedMessage}" else "Export failed: ${err.localizedMessage}")
            }
        }
    }

    val exportSingleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val target = pendingExportSingle
        pendingExportSingle = null
        if (uri != null && target != null) {
            runCatching {
                val json = onExportSingleJson(target)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify(if (lang == AppLanguage.FR) "Preset « ${target.name} » exporté." else "Exported \"${target.name}\".")
            }.onFailure { err ->
                onNotify(if (lang == AppLanguage.FR) "Erreur export : ${err.localizedMessage}" else "Export failed: ${err.localizedMessage}")
            }
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }.onSuccess { raw ->
                if (raw.isNotBlank()) {
                    onImportJson(raw)
                    showImportDialog = false
                }
            }.onFailure { err ->
                onNotify(if (lang == AppLanguage.FR) "Impossible de lire le fichier : ${err.localizedMessage}" else "Cannot read file: ${err.localizedMessage}")
            }
        }
    }

    val userCount = remember(soundPresets) { soundPresets.count { !it.isFactory } }
    val factoryCount = remember(soundPresets) { soundPresets.count { it.isFactory } }
    val favCount = remember(soundPresets, favoriteIds) { soundPresets.count { it.id in favoriteIds } }

    val filtered = remember(soundPresets, searchQuery, activeFilter, favoriteIds) {
        val q = searchQuery.trim().lowercase()
        soundPresets.filter { b ->
            val matchFilter = when (activeFilter) {
                PresetFilterChip.ALL -> true
                PresetFilterChip.SYNTH -> b.kind == SoundPresetKind.SYNTH
                PresetFilterChip.DSP_FX -> b.kind == SoundPresetKind.DSP_FX
                PresetFilterChip.COMBINED -> b.kind == SoundPresetKind.COMBINED
                PresetFilterChip.FAVORITES -> b.id in favoriteIds
                PresetFilterChip.MINE -> !b.isFactory
            }
            val matchQuery = q.isEmpty() ||
                b.name.lowercase().contains(q) ||
                b.category.lowercase().contains(q) ||
                b.description.lowercase().contains(q) ||
                (b.synthPreset?.waveform?.label?.lowercase()?.contains(q) == true)
            matchFilter && matchQuery
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header & Global Actions Card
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(StudioStrings.presetManagerTitle(lang), style = MaterialTheme.typography.titleMedium)
                            Text(
                                StudioStrings.presetManagerSubtitle(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Compact live bank stats
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatBadge("$userCount ${StudioStrings.customBadge(lang)}")
                    StatBadge("$factoryCount ${StudioStrings.factoryBadge(lang)}")
                    StatBadge("$favCount ${StudioStrings.favoritesFilter(lang)}")
                }

                // Primary Action Buttons
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            editingBundle = null
                            showSaveDialog = true
                        },
                        modifier = Modifier.testTag("preset_mgr_save_btn"),
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(StudioStrings.saveCurrentPreset(lang))
                    }
                    OutlinedButton(
                        onClick = {
                            importTextDraft = ""
                            showImportDialog = true
                        },
                        modifier = Modifier.testTag("preset_mgr_import_btn"),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(StudioStrings.importPresetBtn(lang))
                    }
                    OutlinedButton(
                        onClick = {
                            exportAllLauncher.launch("melody_lab_sound_presets.json")
                        },
                        modifier = Modifier.testTag("preset_mgr_export_all_btn"),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(StudioStrings.exportAllPresetsBtn(lang))
                    }
                    OutlinedButton(
                        onClick = {
                            val chooser = Intent.createChooser(onShareAllIntent(), StudioStrings.shareBankBtn(lang))
                            context.startActivity(chooser)
                        },
                        modifier = Modifier.testTag("preset_mgr_share_bank_btn"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(StudioStrings.shareBankBtn(lang))
                    }
                }
            }
        }

        // Target Track Picker + Search + Filter Chips
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (lang == AppLanguage.FR) "Piste synthé cible (sauvegarde / chargement) :" else "Target synth track (save / load):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    melodicTracks.forEach { trk ->
                        FilterChip(
                            selected = targetTrackType == trk.type,
                            onClick = { targetTrackType = trk.type },
                            label = { Text(trk.type.shortName, maxLines = 1) },
                            modifier = Modifier.testTag("preset_target_${trk.type.name.lowercase()}"),
                        )
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    label = { Text(StudioStrings.searchPresetsHint(lang)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_mgr_search"),
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val chips = listOf(
                        PresetFilterChip.ALL to StudioStrings.allFilter(lang),
                        PresetFilterChip.COMBINED to if (lang == AppLanguage.FR) SoundPresetKind.COMBINED.labelFr else SoundPresetKind.COMBINED.labelEn,
                        PresetFilterChip.SYNTH to if (lang == AppLanguage.FR) SoundPresetKind.SYNTH.labelFr else SoundPresetKind.SYNTH.labelEn,
                        PresetFilterChip.DSP_FX to if (lang == AppLanguage.FR) SoundPresetKind.DSP_FX.labelFr else SoundPresetKind.DSP_FX.labelEn,
                        PresetFilterChip.FAVORITES to StudioStrings.favoritesFilter(lang),
                        PresetFilterChip.MINE to StudioStrings.mineFilter(lang),
                    )
                    chips.forEach { (chip, label) ->
                        FilterChip(
                            selected = activeFilter == chip,
                            onClick = { activeFilter = chip },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("preset_filter_${chip.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // Preset Cards List
        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (lang == AppLanguage.FR) "Aucun preset ne correspond à ce filtre." else "No presets match this filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            filtered.forEach { bundle ->
                val isFav = bundle.id in favoriteIds
                SoundPresetCard(
                    bundle = bundle,
                    isFavorite = isFav,
                    lang = lang,
                    onToggleFavorite = { onToggleFavorite(bundle.id) },
                    onAudition = {
                        val wf = bundle.synthPreset?.waveform
                            ?: project.tracks.firstOrNull { it.type == targetTrackType }?.preset?.waveform
                            ?: OscillatorWaveform.SAW
                        val chord = MusicTheory.buildChordMidi(project.rootKey, project.scale, 0, octave = 3, useSeventh = true)
                        onAuditionChord(chord, wf)
                    },
                    onLoad = { onLoadPreset(bundle, targetTrackType) },
                    onShare = {
                        val chooser = Intent.createChooser(onSharePresetIntent(bundle), "${StudioStrings.sharePresetBtn(lang)} — ${bundle.name}")
                        context.startActivity(chooser)
                    },
                    onCopyJson = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText(bundle.name, onExportSingleJson(bundle)))
                        onNotify(if (lang == AppLanguage.FR) "JSON de « ${bundle.name} » copié." else "Copied JSON for \"${bundle.name}\".")
                    },
                    onExportFile = {
                        pendingExportSingle = bundle
                        val safeName = bundle.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "preset" }
                        exportSingleLauncher.launch("${safeName}_preset.json")
                    },
                    onDuplicate = { onDuplicatePreset(bundle) },
                    onEdit = {
                        editingBundle = bundle
                        showSaveDialog = true
                    },
                    onDelete = { onDeletePreset(bundle.id) },
                )
            }
        }
    }

    if (showSaveDialog) {
        val editing = editingBundle
        val sourceTrack = project.tracks.firstOrNull { it.type == targetTrackType }
        var nameDraft by remember(editing) {
            mutableStateOf(
                editing?.name ?: "${sourceTrack?.preset?.name ?: "Studio"} + FX"
            )
        }
        var descDraft by remember(editing) { mutableStateOf(editing?.description.orEmpty()) }
        var catDraft by remember(editing) { mutableStateOf(editing?.category ?: "Custom") }
        var kindDraft by remember(editing) { mutableStateOf(editing?.kind ?: SoundPresetKind.COMBINED) }

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = {
                Text(
                    if (editing != null) {
                        if (lang == AppLanguage.FR) "Modifier le preset" else "Edit Preset"
                    } else {
                        StudioStrings.saveCurrentPreset(lang)
                    }
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SoundPresetKind.entries.forEachIndexed { idx, k ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(idx, SoundPresetKind.entries.size),
                                onClick = { kindDraft = k },
                                selected = kindDraft == k,
                                modifier = Modifier.testTag("save_kind_${k.name.lowercase()}"),
                            ) {
                                Text(if (lang == AppLanguage.FR) k.labelFr else k.labelEn, maxLines = 1)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it },
                        label = { Text(if (lang == AppLanguage.FR) "Nom du preset" else "Preset name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_preset_name_input"),
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OfflineSoundPresetStore.categories.forEach { cat ->
                            FilterChip(
                                selected = catDraft == cat,
                                onClick = { catDraft = cat },
                                label = { Text(cat, maxLines = 1) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = descDraft,
                        onValueChange = { descDraft = it },
                        label = { Text(if (lang == AppLanguage.FR) "Notes / Description (optionnel)" else "Notes / Description (optional)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Live snapshot summary
                    val summary = buildString {
                        if (kindDraft != SoundPresetKind.DSP_FX && sourceTrack != null) {
                            append("Synth (${sourceTrack.type.shortName}): ${sourceTrack.preset.waveform.label} • ${sourceTrack.preset.filterCutoffHz.toInt()} Hz")
                        }
                        if (kindDraft == SoundPresetKind.COMBINED) append("\n")
                        if (kindDraft != SoundPresetKind.SYNTH) {
                            append("DSP: Rev ${(project.mix.reverbMix * 100).toInt()}% • Delay ${project.mix.delayDivision} ${(project.mix.delayMix * 100).toInt()}% • EQ ${project.mix.masterEqLowDb.toInt()}/${project.mix.masterEqMidDb.toInt()}/${project.mix.masterEqHighDb.toInt()} dB")
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePreset(nameDraft, catDraft, descDraft, kindDraft, targetTrackType, editing?.id)
                        showSaveDialog = false
                    },
                    modifier = Modifier.testTag("save_preset_confirm_btn"),
                ) {
                    Text(if (lang == AppLanguage.FR) "Enregistrer" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text(if (lang == AppLanguage.FR) "Annuler" else "Cancel")
                }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(if (lang == AppLanguage.FR) "Importer des presets (hors ligne)" else "Import Presets (Offline)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (lang == AppLanguage.FR) {
                            "Sélectionnez un fichier .json ou collez le texte partagé par un autre studio."
                        } else {
                            "Pick a .json file or paste shared preset text from another studio."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = { importFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (lang == AppLanguage.FR) "Choisir fichier .json" else "Pick .json file")
                    }
                    OutlinedTextField(
                        value = importTextDraft,
                        onValueChange = { importTextDraft = it },
                        label = { Text(if (lang == AppLanguage.FR) "Coller JSON ou texte partagé" else "Paste JSON or shared text") },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_preset_text_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (importTextDraft.isNotBlank()) {
                            onImportJson(importTextDraft)
                            showImportDialog = false
                        }
                    },
                    enabled = importTextDraft.isNotBlank(),
                    modifier = Modifier.testTag("import_preset_confirm_btn"),
                ) {
                    Text(StudioStrings.importPresetBtn(lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(if (lang == AppLanguage.FR) "Fermer" else "Close")
                }
            },
        )
    }
}

@Composable
private fun StatBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun SoundPresetCard(
    bundle: SoundPresetBundle,
    isFavorite: Boolean,
    lang: AppLanguage,
    onToggleFavorite: () -> Unit,
    onAudition: () -> Unit,
    onLoad: () -> Unit,
    onShare: () -> Unit,
    onCopyJson: () -> Unit,
    onExportFile: () -> Unit,
    onDuplicate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val kindLabel = if (lang == AppLanguage.FR) bundle.kind.labelFr else bundle.kind.labelEn
    val originLabel = if (bundle.isFactory) StudioStrings.factoryBadge(lang) else StudioStrings.customBadge(lang)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = 1.dp,
            color = if (isFavorite) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sound_preset_card_${bundle.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = bundle.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                kindLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                bundle.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        ) {
                            Text(
                                originLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.testTag("preset_fav_${bundle.id}"),
                ) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = StudioStrings.favoritesFilter(lang),
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (bundle.description.isNotBlank()) {
                Text(
                    bundle.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Parameter readout chips
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                bundle.synthPreset?.let { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "${s.waveform.label} • ${s.filterType.label} ${s.filterCutoffHz.toInt()} Hz • Res ${(s.resonance * 100).toInt()}% • ADSR ${s.attackMs}/${s.decayMs}/${(s.sustain * 100).toInt()}%/${s.releaseMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                bundle.mixSettings?.let { m ->
                    Text(
                        "DSP: Rev ${(m.reverbMix * 100).toInt()}% • Delay ${m.delayDivision} ${(m.delayMix * 100).toInt()}% • SC ${(m.sidechainAmount * 100).toInt()}% • Width ${(m.stereoWidth * 100).toInt()}% • EQ ${m.masterEqLowDb.toInt()}/${m.masterEqMidDb.toInt()}/${m.masterEqHighDb.toInt()} dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Action bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onLoad,
                    modifier = Modifier.testTag("preset_load_${bundle.id}"),
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(StudioStrings.loadPresetBtn(lang))
                }
                IconButton(
                    onClick = onAudition,
                    modifier = Modifier.testTag("preset_audition_${bundle.id}"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Audition")
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("preset_share_${bundle.id}"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = StudioStrings.sharePresetBtn(lang))
                }
                IconButton(
                    onClick = onCopyJson,
                    modifier = Modifier.testTag("preset_copy_${bundle.id}"),
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = StudioStrings.copyJsonBtn(lang))
                }
                IconButton(
                    onClick = onExportFile,
                    modifier = Modifier.testTag("preset_export_${bundle.id}"),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = ".json")
                }
                TextButton(
                    onClick = onDuplicate,
                    modifier = Modifier.testTag("preset_dup_${bundle.id}"),
                ) {
                    Text(StudioStrings.duplicateBtn(lang))
                }
                if (!bundle.isFactory) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("preset_edit_${bundle.id}"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("preset_delete_${bundle.id}"),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = StudioStrings.deleteBtn(lang),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}
