package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import com.example.domain.model.DrumVoice
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import com.example.ui.StudioUiState
import com.example.ui.components.CompactTransportBar

private enum class WorkspaceTab(val label: String) {
    PIANO_ROLL("Piano Roll"),
    DRUMS("Drums"),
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
    waveform: FloatArray,
    onTogglePlay: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onToggleDrumStep: (DrumVoice, Int) -> Unit,
    onTogglePianoRollNote: (TrackType, Int, Int) -> Unit,
    onAuditionNote: (Int, OscillatorWaveform) -> Unit,
    onUpdateWaveform: (TrackType, OscillatorWaveform) -> Unit,
    onUpdateCutoff: (TrackType, Float) -> Unit,
    onUpdateTrackVolume: (String, Float) -> Unit,
    onToggleTrackMute: (String) -> Unit,
    onToggleTrackSolo: (String) -> Unit,
    onToggleTrackLock: (String) -> Unit,
    onUpdateMixSidechain: (Float) -> Unit,
    onUpdateMixReverb: (Float) -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(14.dp),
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

        // BPM Quick Slider
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${project.bpm} BPM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Slider(
                        value = project.bpm.toFloat(),
                        onValueChange = { onBpmChange(it.toInt()) },
                        valueRange = 60f..200f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workspace_bpm_slider"),
                    )
                    Text(
                        text = "${project.rootKey.displayName} ${project.scale.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                val drumRows = project.tracks.filter { it.type.isPercussive }.flatMap { it.drumRows }
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(14.dp)
                                .horizontalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("16-Step Drum Sequencer (Kick / Snare / Hat / Perc)", style = MaterialTheme.typography.titleSmall)
                            drumRows.forEach { row ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = row.voice.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.width(64.dp),
                                    )
                                    row.steps.forEachIndexed { stepIdx, active ->
                                        val isPlayhead = isPlaying && currentStep == stepIdx
                                        val bg = when {
                                            active && isPlayhead -> MaterialTheme.colorScheme.secondary
                                            active -> MaterialTheme.colorScheme.primary
                                            stepIdx % 4 == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                        }
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(bg)
                                                .border(
                                                    width = if (isPlayhead) 2.dp else 1.dp,
                                                    color = if (isPlayhead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = RoundedCornerShape(8.dp),
                                                )
                                                .clickable { onToggleDrumStep(row.voice, stepIdx) },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (stepIdx % 4 == 0 && !active) {
                                                Text(
                                                    "${stepIdx / 4 + 1}",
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
                }
            }

            WorkspaceTab.PIANO_ROLL -> {
                val melodyTrack = project.tracks.firstOrNull { it.type == selectedSynthTrack }
                    ?: project.tracks.first { !it.type.isPercussive }
                val scalePitches = (MusicTheory.scaleNotes(project.rootKey, project.scale, 4) +
                    MusicTheory.scaleNotes(project.rootKey, project.scale, 5).take(2)).reversed()

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(TrackType.MAIN_MELODY, TrackType.MAIN_BASS, TrackType.CHORDS, TrackType.ARPEGGIATOR).forEach { t ->
                                FilterChip(
                                    selected = selectedSynthTrack == t,
                                    onClick = { selectedSynthTrack = t },
                                    label = { Text(t.displayName) },
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .horizontalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "Tap cells to add/remove & audition ${melodyTrack.name} notes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                scalePitches.forEach { midi ->
                                    val pitch = if (selectedSynthTrack == TrackType.MAIN_BASS) midi - 12 else midi
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = MusicTheory.midiToName(pitch),
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.width(38.dp),
                                        )
                                        for (step in 0 until 16) {
                                            val active = melodyTrack.notes.any { it.midiNote == pitch && step in it.startStep until (it.startStep + it.durationSteps) }
                                            val isHead = isPlaying && currentStep == step
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(width = 30.dp, height = 28.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(
                                                        when {
                                                            active && isHead -> MaterialTheme.colorScheme.secondary
                                                            active -> MaterialTheme.colorScheme.primary
                                                            step % 4 == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                                                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                                        }
                                                    )
                                                    .clickable { onTogglePianoRollNote(melodyTrack.type, pitch, step) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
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
                                "Preset: ${track.preset.name} • Filter: ${track.preset.filterCutoffHz.toInt()} Hz",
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
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Mastering & Render", style = MaterialTheme.typography.titleMedium)
                            Text("Sidechain: ${(project.mix.sidechainAmount * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.sidechainAmount, onValueChange = onUpdateMixSidechain, valueRange = 0f..0.9f)
                            Text("Reverb Mix: ${(project.mix.reverbMix * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.reverbMix, onValueChange = onUpdateMixReverb, valueRange = 0.05f..0.75f)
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

                // AI Music Script Generator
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
                                Text("AI Music Script", style = MaterialTheme.typography.titleMedium)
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
                                text = project.script,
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
                                onClick = {
                                    samplePicker.launch(arrayOf("audio/*"))
                                },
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
                            "No external samples imported yet. Built-in analog DSP drum & synth voices are active.",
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
