package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.audio.FreesoundSampleResult
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.FilterType
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.SynthPreset
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import com.example.domain.music.SynthPresetLibrary
import com.example.ui.StudioUiState
import com.example.ui.components.CompactTransportBar
import com.example.ui.screens.workspace.DrumSequencerV2Section
import com.example.ui.screens.workspace.PianoRollV2Section
import com.example.ui.screens.workspace.SampleLibrarySection

private enum class WorkspaceTab(val label: String) {
    DRUMS("Drums V2"),
    PIANO_ROLL("Piano Roll"),
    SYNTH("Synth"),
    ARRANGE("Arrange"),
    MIX_EXPORT("Mix & Export"),
    SAMPLES("Samples"),
}

@Composable
fun StudioWorkspaceScreen(
    uiState: StudioUiState,
    isPlaying: Boolean,
    currentStep: Int,
    activeChainSlot: PatternSlot,
    activeArrangementLabel: String?,
    peakLevel: Float,
    isClipping: Boolean,
    sidechainGainReduction: Float = 0f,
    sidechainGainReductionDb: Float = 0f,
    samples: List<AudioSampleItem> = emptyList(),
    waveform: FloatArray,
    onTogglePlay: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onDuplicateProject: () -> Unit,
    onToggleFavorite: () -> Unit,
    onBpmChange: (Int) -> Unit,
    // Sequencer V2 callbacks
    onSetStepCount: (Int) -> Unit,
    onSelectPatternSlot: (PatternSlot) -> Unit,
    onApplyGroovePreset: (String) -> Unit,
    onToggleDrumStep: (DrumVoice, Int) -> Unit,
    onUpdateStepDetail: (DrumVoice, Int, DrumStepDetail) -> Unit,
    onApplyEuclidean: (DrumVoice, Int, Int) -> Unit,
    onReverseRow: (DrumVoice) -> Unit,
    onShiftRow: (DrumVoice, Int) -> Unit,
    onDuplicateFirstBar: (DrumVoice) -> Unit,
    onClearRow: (DrumVoice) -> Unit,
    onToggleRowMute: (DrumVoice) -> Unit,
    onToggleRowSolo: (DrumVoice) -> Unit,
    onToggleRowLock: (DrumVoice) -> Unit,
    onHumanizeBank: () -> Unit,
    onApplyFill: () -> Unit,
    onSaveDrumPreset: (String) -> Unit,
    onAuditionDrum: (DrumVoice) -> Unit,
    onUpdatePatternChain: (List<PatternSlot>) -> Unit,
    onSetPatternChainEnabled: (Boolean) -> Unit,
    onSetPatternChainRepeats: (Int) -> Unit,
    onSetArrangementMode: (Boolean) -> Unit,
    onSetMasterGain: (Float) -> Unit,
    onCopySlot: () -> Unit,
    onPasteSlot: () -> Unit,
    // Piano Roll V2 callbacks
    onTogglePianoRollNote: (TrackType, Int, Int, Int) -> Unit,
    onUpdateNoteVelocity: (TrackType, Int, Float) -> Unit,
    onSetLoopRegion: (Int, Int) -> Unit,
    onPickAudioToTranscribe: (Uri, Float, Float, Boolean, Boolean) -> Unit,
    onApplyDetectedTempoAndKey: () -> Unit,
    onRunSelfTestPhrase: () -> Unit,
    onSendTranscribedToMelody: () -> Unit,
    onExportTranscribedMidi: () -> Unit = {},
    // Sample library callbacks (persistent Room v3 + SAF)
    onImportSampleUri: (Uri) -> Unit = {},
    onUpdateSample: (AudioSampleItem) -> Unit = {},
    onDeleteSample: (String) -> Unit = {},
    onShowError: (String) -> Unit = {},
    // Synth / Mix / Export callbacks
    onAuditionNote: (Int, OscillatorWaveform) -> Unit,
    onUpdateWaveform: (TrackType, OscillatorWaveform) -> Unit,
    onUpdateCutoff: (TrackType, Float) -> Unit,
    onUpdateTrackVolume: (String, Float) -> Unit,
    onUpdateTrackPan: (String, Float) -> Unit = { _, _ -> },
    onUpdateTrackEq: (String, Float, Float, Float) -> Unit = { _, _, _, _ -> },
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onUpdateMixSidechain: (Float) -> Unit,
    onUpdateMixReverb: (Float) -> Unit,
    onUpdateMixChorus: (Float) -> Unit,
    onUpdateMixDistortion: (Float) -> Unit,
    onUpdateMasteringLufs: (Float) -> Unit,
    onExportMidi: () -> Unit,
    onExportWav: (Int) -> Unit = {},
    onSetExportBitDepth: (Int) -> Unit = {},
    onExportArrangementWav: (Int) -> Unit = {},
    onExportTrackStems: (Int) -> Unit = {},
    onExportFlac: (Int) -> Unit = {},
    onExportCompressedAudio: () -> Unit = {},
    onApplySynthPreset: (TrackType, SynthPreset) -> Unit = { _, _ -> },
    onUpdateFilterType: (TrackType, FilterType) -> Unit = { _, _ -> },
    onUpdateResonance: (TrackType, Float) -> Unit = { _, _ -> },
    onUpdateDetune: (TrackType, Float, Int) -> Unit = { _, _, _ -> },
    onUpdateLfo: (TrackType, Float, Float) -> Unit = { _, _, _ -> },
    onUpdateAdsr: (TrackType, Int, Int, Float, Int) -> Unit = { _, _, _, _, _ -> },
    onAssignSampleToVoice: (AudioSampleItem, com.example.domain.model.DrumVoice) -> Unit = { _, _ -> },
    onSaveFreesoundKey: (String) -> Unit = {},
    onSearchFreesound: (String, String) -> Unit = { _, _ -> },
    onCacheFreesoundSample: (FreesoundSampleResult) -> Unit = {},
    onClearSampleCache: () -> Unit = {},
    onShareScript: () -> Intent,
    onOpenSmartPopup: () -> Unit = {},
    onOpenThemePicker: () -> Unit = {},
    onApplyQuickDirective: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val project = uiState.currentProject
    var selectedTab by remember { mutableStateOf(WorkspaceTab.DRUMS) }
    var selectedSynthTrack by remember { mutableStateOf(TrackType.MAIN_MELODY) }
    var keyboardOctave by remember { mutableStateOf(4) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            CompactTransportBar(
                project = project,
                isPlaying = isPlaying,
                currentStep = currentStep,
                waveform = waveform,
                onTogglePlay = onTogglePlay,
            )
        }

        // Quick Actions Bar: Undo / Redo / Duplicate / Favorite + BPM
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onUndo,
                            enabled = uiState.canUndo,
                            modifier = Modifier.testTag("workspace_undo_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = uiState.canRedo,
                            modifier = Modifier.testTag("workspace_redo_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                        }
                        IconButton(
                            onClick = onDuplicateProject,
                            modifier = Modifier.testTag("workspace_duplicate_btn"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate project")
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("workspace_favorite_btn"),
                        ) {
                            Icon(
                                if (project.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "Toggle favorite",
                                tint = if (project.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${project.bpm} BPM • ${project.rootKey.displayName} ${project.scale.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = uiState.autoSaveLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { onBpmChange((project.bpm - 1).coerceIn(60, 200)) },
                            modifier = Modifier.testTag("workspace_bpm_minus"),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Diminuer le BPM")
                        }
                        Slider(
                            value = project.bpm.toFloat(),
                            onValueChange = { onBpmChange(it.toInt()) },
                            valueRange = 60f..200f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workspace_bpm_slider"),
                        )
                        IconButton(
                            onClick = { onBpmChange((project.bpm + 1).coerceIn(60, 200)) },
                            modifier = Modifier.testTag("workspace_bpm_plus"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Augmenter le BPM")
                        }
                    }
                }
            }
        }

        // One-Tap Comfort & Sound Quick Strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onOpenSmartPopup,
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Popup IA") },
                    modifier = Modifier.testTag("workspace_open_smart_popup"),
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("BALANCE_MIX", "Équilibrer Mix") },
                    label = { Text("Équilibrer Mix") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("MASTER_WARM", "Warm Tape") },
                    label = { Text("Warm Tape") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("MASTER_CLUB", "Club Punch") },
                    label = { Text("Club Punch") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("MASTER_CINEMA", "Wide Cinema") },
                    label = { Text("Wide Cinema") },
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenThemePicker,
                    leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Thèmes") },
                )
            }
        }

        // Workspace Module Tabs
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WorkspaceTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.testTag("workspace_tab_${tab.name.lowercase()}"),
                    )
                }
            }
        }

        when (selectedTab) {
            WorkspaceTab.DRUMS -> {
                item {
                    DrumSequencerV2Section(
                        project = project,
                        isPlaying = isPlaying,
                        currentStep = currentStep,
                        activeChainSlot = activeChainSlot,
                        activeArrangementLabel = activeArrangementLabel,
                        peakLevel = peakLevel,
                        isClipping = isClipping,
                        patternClipboardLabel = uiState.patternClipboardLabel,
                        onSetStepCount = onSetStepCount,
                        onSelectPatternSlot = onSelectPatternSlot,
                        onApplyGroovePreset = onApplyGroovePreset,
                        onToggleDrumStep = onToggleDrumStep,
                        onUpdateStepDetail = onUpdateStepDetail,
                        onApplyEuclidean = onApplyEuclidean,
                        onReverseRow = onReverseRow,
                        onShiftRow = onShiftRow,
                        onDuplicateFirstBar = onDuplicateFirstBar,
                        onClearRow = onClearRow,
                        onToggleRowMute = onToggleRowMute,
                        onToggleRowSolo = onToggleRowSolo,
                        onToggleRowLock = onToggleRowLock,
                        onHumanizeBank = onHumanizeBank,
                        onApplyFill = onApplyFill,
                        onSaveDrumPreset = onSaveDrumPreset,
                        onAuditionDrum = onAuditionDrum,
                        onUpdatePatternChain = onUpdatePatternChain,
                        onSetPatternChainEnabled = onSetPatternChainEnabled,
                        onSetPatternChainRepeats = onSetPatternChainRepeats,
                        onSetArrangementMode = onSetArrangementMode,
                        onSetMasterGain = onSetMasterGain,
                        onCopySlot = onCopySlot,
                        onPasteSlot = onPasteSlot,
                    )
                }
            }

            WorkspaceTab.PIANO_ROLL -> {
                item {
                    PianoRollV2Section(
                        project = project,
                        selectedSynthTrack = selectedSynthTrack,
                        transcribedNotes = uiState.transcribedNotes,
                        audioAnalysisReport = uiState.audioAnalysisReport,
                        isTranscribingAudio = uiState.isTranscribingAudio,
                        isPlaying = isPlaying,
                        currentStep = currentStep,
                        onSelectSynthTrack = { selectedSynthTrack = it },
                        onToggleNote = onTogglePianoRollNote,
                        onUpdateStepVelocity = onUpdateNoteVelocity,
                        onSetLoopRegion = onSetLoopRegion,
                        onPickAudioToTranscribe = onPickAudioToTranscribe,
                        onApplyDetectedTempoAndKey = onApplyDetectedTempoAndKey,
                        onRunSelfTestPhrase = onRunSelfTestPhrase,
                        onSendTranscribedToMelody = onSendTranscribedToMelody,
                        onExportTranscribedMidi = onExportTranscribedMidi,
                    )
                }
            }

            WorkspaceTab.SYNTH -> {
                val track = project.tracks.firstOrNull { it.type == selectedSynthTrack }
                    ?: project.tracks.first { !it.type.isPercussive }
                val pianoNotes = MusicTheory.scaleNotes(project.rootKey, project.scale, keyboardOctave) +
                    listOf(MusicTheory.scaleNotes(project.rootKey, project.scale, (keyboardOctave + 1).coerceAtMost(6)).first())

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
                            Text("Oscillator Synthesizer • ${track.name}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Preset: ${track.preset.name} • ${track.preset.filterType.label} ${track.preset.filterCutoffHz.toInt()} Hz • ADSR ${track.preset.attackMs}/${track.preset.decayMs}/${(track.preset.sustain * 100).toInt()}%/${track.preset.releaseMs}ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("16 Instrument Presets", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SynthPresetLibrary.allPresets.forEach { preset ->
                                    FilterChip(
                                        selected = track.preset.id == preset.id,
                                        onClick = { onApplySynthPreset(track.type, preset) },
                                        label = { Text(preset.name, maxLines = 1) },
                                    )
                                }
                            }
                            Text("Oscillator Waveform", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OscillatorWaveform.entries.forEach { wf ->
                                    FilterChip(
                                        selected = track.preset.waveform == wf,
                                        onClick = { onUpdateWaveform(track.type, wf) },
                                        label = { Text(wf.label, maxLines = 1) },
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("SVF Filter", style = MaterialTheme.typography.labelMedium)
                                FilterType.entries.forEach { ft ->
                                    FilterChip(
                                        selected = track.preset.filterType == ft,
                                        onClick = { onUpdateFilterType(track.type, ft) },
                                        label = { Text(ft.label) },
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Cutoff: ${track.preset.filterCutoffHz.toInt()} Hz", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = track.preset.filterCutoffHz,
                                    onValueChange = { onUpdateCutoff(track.type, it) },
                                    valueRange = 80f..8500f,
                                )
                                Text("Resonance: ${(track.preset.resonance * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = track.preset.resonance,
                                    onValueChange = { onUpdateResonance(track.type, it) },
                                    valueRange = 0f..0.86f,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Unison & Detune (${track.preset.unisonVoices}x • ${track.preset.detuneCents.toInt()} ct)",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                FilterChip(
                                    selected = track.preset.unisonVoices >= 2,
                                    onClick = {
                                        val nextVoices = if (track.preset.unisonVoices >= 2) 1 else 2
                                        onUpdateDetune(track.type, if (nextVoices == 2) 12f else 0f, nextVoices)
                                    },
                                    label = { Text(if (track.preset.unisonVoices >= 2) "2x Unison" else "1x Mono") },
                                )
                            }
                            Slider(
                                value = track.preset.detuneCents,
                                onValueChange = { onUpdateDetune(track.type, it, track.preset.unisonVoices) },
                                valueRange = 0f..45f,
                            )
                            Text("LFO Vibrato / Tremolo", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Rate: ${"%.1f".format(track.preset.lfoRateHz)} Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.lfoRateHz,
                                        onValueChange = { onUpdateLfo(track.type, it, track.preset.lfoDepth) },
                                        valueRange = 0f..12f,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Depth: ${(track.preset.lfoDepth * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.lfoDepth,
                                        onValueChange = { onUpdateLfo(track.type, track.preset.lfoRateHz, it) },
                                        valueRange = 0f..1f,
                                    )
                                }
                            }
                            Text("Enveloppe ADSR", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Attack: ${track.preset.attackMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.attackMs.toFloat(),
                                        onValueChange = { onUpdateAdsr(track.type, it.toInt(), track.preset.decayMs, track.preset.sustain, track.preset.releaseMs) },
                                        valueRange = 4f..600f,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Decay: ${track.preset.decayMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.decayMs.toFloat(),
                                        onValueChange = { onUpdateAdsr(track.type, track.preset.attackMs, it.toInt(), track.preset.sustain, track.preset.releaseMs) },
                                        valueRange = 10f..1200f,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sustain: ${(track.preset.sustain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.sustain,
                                        onValueChange = { onUpdateAdsr(track.type, track.preset.attackMs, track.preset.decayMs, it, track.preset.releaseMs) },
                                        valueRange = 0.05f..1f,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Release: ${track.preset.releaseMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.releaseMs.toFloat(),
                                        onValueChange = { onUpdateAdsr(track.type, track.preset.attackMs, track.preset.decayMs, track.preset.sustain, it.toInt()) },
                                        valueRange = 25f..1500f,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Clavier (${project.rootKey.displayName} ${project.scale.displayName} • Oct $keyboardOctave)",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { keyboardOctave = (keyboardOctave - 1).coerceAtLeast(2) }) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Octave inférieure")
                                    }
                                    Text("C$keyboardOctave", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    IconButton(onClick = { keyboardOctave = (keyboardOctave + 1).coerceAtMost(5) }) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Octave supérieure")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                pianoNotes.forEach { midi ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(92.dp)
                                            .clickable { onAuditionNote(midi, track.preset.waveform) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.BottomCenter,
                                            modifier = Modifier.padding(bottom = 10.dp),
                                        ) {
                                            Text(
                                                text = MusicTheory.midiToName(midi),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            WorkspaceTab.ARRANGE -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Arrangement Timeline (${project.totalBars} bars • ~${project.durationSeconds}s)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Chords: ${project.chords.joinToString("  |  ") { it.symbol }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            project.arrangement.forEach { sec ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(sec.label, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${sec.bars} bars • ${(sec.energy * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(sec.energy.coerceIn(0.05f, 1f))
                                                    .height(6.dp)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                        Text(
                                            sec.activeTracks.joinToString(" • ") { it.shortName },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            WorkspaceTab.MIX_EXPORT -> {
                items(project.tracks, key = { it.id }) { trk ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(trk.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${trk.preset.name} • ${(trk.volume * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onToggleTrackMute(trk.id) }) {
                                    Icon(
                                        if (trk.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (trk.muted) "Unmute ${trk.name}" else "Mute ${trk.name}",
                                        tint = if (trk.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(onClick = { onToggleTrackSolo(trk.id) }) {
                                    Text(
                                        "S",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (trk.solo) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onToggleTrackLock(trk.id) }) {
                                    Icon(
                                        if (trk.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = if (trk.locked) "Unlock ${trk.name}" else "Lock ${trk.name}",
                                        tint = if (trk.locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Slider(
                                value = trk.volume,
                                onValueChange = { onUpdateTrackVolume(trk.id, it) },
                                valueRange = 0f..1f,
                            )
                            val panText = when {
                                trk.pan < -0.05f -> "L ${(kotlin.math.abs(trk.pan) * 100).toInt()}"
                                trk.pan > 0.05f -> "R ${(trk.pan * 100).toInt()}"
                                else -> "C"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Pan $panText", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = trk.pan,
                                    onValueChange = { onUpdateTrackPan(trk.id, it) },
                                    valueRange = -1f..1f,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("EQ 3 bandes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    TextButton(
                                        onClick = { onUpdateTrackEq(trk.id, 0f, 0f, 0f) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("Reset EQ", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Low ${trk.eqLowDb.toInt()} dB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                                    Slider(
                                        value = trk.eqLowDb,
                                        onValueChange = { onUpdateTrackEq(trk.id, it, trk.eqMidDb, trk.eqHighDb) },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Mid ${trk.eqMidDb.toInt()} dB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                                    Slider(
                                        value = trk.eqMidDb,
                                        onValueChange = { onUpdateTrackEq(trk.id, trk.eqLowDb, it, trk.eqHighDb) },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("High ${trk.eqHighDb.toInt()} dB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                                    Slider(
                                        value = trk.eqHighDb,
                                        onValueChange = { onUpdateTrackEq(trk.id, trk.eqLowDb, trk.eqMidDb, it) },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // Master & Export
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Mastering, FX & Render", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Sidechain Depth: ${(project.mix.sidechainAmount * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (sidechainGainReduction > 0.005f) {
                                        "GR ${"%.1f".format(sidechainGainReductionDb)} dB (-${(sidechainGainReduction * 100).toInt()}%)"
                                    } else "GR 0.0 dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sidechainGainReduction > 0.005f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(sidechainGainReduction.coerceIn(0f, 1f))
                                        .height(6.dp)
                                        .background(MaterialTheme.colorScheme.secondary),
                                )
                            }
                            Slider(value = project.mix.sidechainAmount, onValueChange = onUpdateMixSidechain, valueRange = 0f..0.9f)
                            Text("Reverb Mix: ${(project.mix.reverbMix * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.reverbMix, onValueChange = onUpdateMixReverb, valueRange = 0.05f..0.75f)
                            Text("Chorus Depth: ${(project.mix.chorusDepth * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.chorusDepth, onValueChange = onUpdateMixChorus, valueRange = 0f..1f)
                            Text("Warm Drive / Saturation: ${(project.mix.distortionDrive * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.distortionDrive, onValueChange = onUpdateMixDistortion, valueRange = 0f..1f)
                            Text("Master Loudness Target: ${"%.1f".format(project.mastering.targetLufs)} LUFS", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mastering.targetLufs, onValueChange = onUpdateMasteringLufs, valueRange = -18f..-7f)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("WAV / FLAC Depth:", style = MaterialTheme.typography.labelMedium)
                                listOf(16, 24).forEach { bits ->
                                    FilterChip(
                                        selected = uiState.exportBitDepth == bits,
                                        onClick = { onSetExportBitDepth(bits) },
                                        label = { Text("$bits-bit") },
                                        modifier = Modifier.testTag("export_depth_${bits}"),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onExportMidi,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_midi_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export .MID")
                                }
                                Button(
                                    onClick = { onExportWav(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_wav_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Loop WAV")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onExportArrangementWav(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_arrangement_wav_button"),
                                ) {
                                    Text("Full Arrange WAV")
                                }
                                OutlinedButton(
                                    onClick = { onExportTrackStems(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_stems_button"),
                                ) {
                                    Text("Export Stems")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onExportFlac(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_flac_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lossless FLAC")
                                }
                                Button(
                                    onClick = onExportCompressedAudio,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_compressed_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Compressed M4A")
                                }
                            }
                            if (uiState.lastStemExports.isNotEmpty()) {
                                Text(
                                    "Stems exported: ${uiState.lastStemExports.size} files (${uiState.lastStemExports.joinToString { it.fileName }})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            uiState.lastExport?.let { exp ->
                                Text(
                                    "Saved ${exp.format}: ${exp.fileName} (${exp.sizeBytes} B)\nSHA-256: ${exp.sha256.take(24)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }

                // AI Music Script preview
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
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
                                Text("Structured Music Script", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = {
                                    val share = Intent.createChooser(onShareScript(), "Share Music Script")
                                    context.startActivity(share)
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share TXT")
                                }
                            }
                            Text(
                                text = uiState.scriptBundle.structuredScript,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            WorkspaceTab.SAMPLES -> {
                item {
                    SampleLibrarySection(
                        samples = samples,
                        onImportSampleUri = onImportSampleUri,
                        onUpdateSample = onUpdateSample,
                        onDeleteSample = onDeleteSample,
                        onError = onShowError,
                        freesoundKeyConfigured = uiState.freesoundKeyConfigured,
                        freesoundResults = uiState.freesoundResults,
                        freesoundSearching = uiState.freesoundSearching,
                        freesoundStatus = uiState.freesoundStatus,
                        sampleCacheSizeBytes = uiState.sampleCacheSizeBytes,
                        onSaveFreesoundKey = onSaveFreesoundKey,
                        onSearchFreesound = onSearchFreesound,
                        onCacheFreesoundSample = onCacheFreesoundSample,
                        onClearSampleCache = onClearSampleCache,
                        onAssignSampleToVoice = onAssignSampleToVoice,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}
