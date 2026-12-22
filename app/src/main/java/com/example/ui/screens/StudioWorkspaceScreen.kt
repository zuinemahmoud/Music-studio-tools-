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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import com.example.ui.StudioUiState
import com.example.ui.components.CompactTransportBar
import com.example.ui.screens.workspace.DrumSequencerV2Section
import com.example.ui.screens.workspace.PianoRollV2Section

private enum class WorkspaceTab(val label: String) {
    DRUMS("Drums V2"),
    PIANO_ROLL("Piano Roll"),
    SYNTH("Synth"),
    ARRANGE("Arrange"),
    MIX_EXPORT("Mix & Export"),
    SAMPLES("Samples"),
}

private data class ImportedSample(
    val id: String,
    val name: String,
    val uriString: String,
    val mimeType: String,
    val sizeBytes: Long,
)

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
    onPickAudioToTranscribe: (Uri, Float, Float, Boolean) -> Unit,
    onApplyDetectedTempoAndKey: () -> Unit,
    onRunSelfTestPhrase: () -> Unit,
    onSendTranscribedToMelody: () -> Unit,
    // Synth / Mix / Export callbacks
    onAuditionNote: (Int, OscillatorWaveform) -> Unit,
    onUpdateWaveform: (TrackType, OscillatorWaveform) -> Unit,
    onUpdateCutoff: (TrackType, Float) -> Unit,
    onUpdateTrackVolume: (String, Float) -> Unit,
    onUpdateTrackPan: (String, Float) -> Unit = { _, _ -> },
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onUpdateMixSidechain: (Float) -> Unit,
    onUpdateMixReverb: (Float) -> Unit,
    onUpdateMixChorus: (Float) -> Unit,
    onUpdateMixDistortion: (Float) -> Unit,
    onUpdateMasteringLufs: (Float) -> Unit,
    onExportMidi: () -> Unit,
    onExportWav: () -> Unit,
    onShareScript: () -> Intent,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val project = uiState.currentProject
    var selectedTab by remember { mutableStateOf(WorkspaceTab.DRUMS) }
    var selectedSynthTrack by remember { mutableStateOf(TrackType.MAIN_MELODY) }
    val importedSamples = remember { mutableStateListOf<ImportedSample>() }

    // Android zero-permission Storage Access Framework (SAF) audio sample picker
    val samplePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            var displayName = "audio_sample.wav"
            var fileSize = 0L
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                }
            }
            val mime = context.contentResolver.getType(uri) ?: "audio/*"
            importedSamples.add(
                ImportedSample(
                    id = uri.toString(),
                    name = displayName,
                    uriString = uri.toString(),
                    mimeType = mime,
                    sizeBytes = fileSize,
                )
            )
        }
    }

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
                    Slider(
                        value = project.bpm.toFloat(),
                        onValueChange = { onBpmChange(it.toInt()) },
                        valueRange = 60f..200f,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("workspace_bpm_slider"),
                    )
                }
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
                    )
                }
            }

            WorkspaceTab.SYNTH -> {
                val track = project.tracks.firstOrNull { it.type == selectedSynthTrack }
                    ?: project.tracks.first { !it.type.isPercussive }
                val pianoNotes = MusicTheory.scaleNotes(project.rootKey, project.scale, 4) +
                    listOf(MusicTheory.scaleNotes(project.rootKey, project.scale, 5).first())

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
                                "Preset: ${track.preset.name} • Filter: ${track.preset.filterCutoffHz.toInt()} Hz • ADSR ${track.preset.attackMs}/${track.preset.decayMs}/${(track.preset.sustain * 100).toInt()}%/${track.preset.releaseMs}ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OscillatorWaveform.entries.forEach { wf ->
                                    FilterChip(
                                        selected = track.preset.waveform == wf,
                                        onClick = { onUpdateWaveform(track.type, wf) },
                                        label = { Text(wf.label) },
                                    )
                                }
                            }
                            Column {
                                Text(
                                    "Low-Pass Filter Cutoff: ${track.preset.filterCutoffHz.toInt()} Hz",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Slider(
                                    value = track.preset.filterCutoffHz,
                                    onValueChange = { onUpdateCutoff(track.type, it) },
                                    valueRange = 120f..8000f,
                                )
                            }
                            Text("Playable Virtual Keyboard (${project.rootKey.displayName} ${project.scale.displayName})", style = MaterialTheme.typography.titleSmall)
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
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.BottomCenter,
                                            modifier = Modifier.padding(bottom = 8.dp),
                                        ) {
                                            Text(
                                                text = MusicTheory.midiToName(midi),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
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
                                        if (trk.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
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
                                Text("Sidechain Ducking: ${(project.mix.sidechainAmount * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (sidechainGainReduction > 0.02f) "GR -${(sidechainGainReduction * 100).toInt()}%" else "GR 0%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sidechainGainReduction > 0.02f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                                    onClick = onExportWav,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_wav_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Render .WAV")
                                }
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
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Local Sample Library (SAF)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Zero-permission import via Android Storage Access Framework (WAV, MP3, FLAC, AIFF). Original files are never modified.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { samplePicker.launch(arrayOf("audio/*")) },
                                modifier = Modifier.testTag("import_sample_button"),
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Import Audio Sample")
                            }
                        }
                    }
                }
                if (importedSamples.isEmpty()) {
                    item {
                        Text(
                            "No external samples imported yet. 13 built-in analog DSP drum & synth voices are active.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                } else {
                    items(importedSamples, key = { it.id }) { smp ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Rounded.AudioFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(smp.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${smp.mimeType} • ${smp.sizeBytes / 1024} KB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { importedSamples.remove(smp) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove reference")
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
