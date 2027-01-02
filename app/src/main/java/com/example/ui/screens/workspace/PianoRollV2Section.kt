package com.example.ui.screens.workspace

import android.net.Uri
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
import androidx.compose.material.icons.automirrored.rounded.Input
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.audio.AudioAnalysisReport
import com.example.domain.model.MusicProject
import com.example.domain.model.TrackType
import com.example.domain.model.TranscribedMidiNote
import com.example.domain.music.MusicTheory

@Composable
fun PianoRollV2Section(
    project: MusicProject,
    selectedSynthTrack: TrackType,
    transcribedNotes: List<TranscribedMidiNote>,
    audioAnalysisReport: AudioAnalysisReport?,
    isTranscribingAudio: Boolean,
    isPlaying: Boolean,
    currentStep: Int,
    onSelectSynthTrack: (TrackType) -> Unit,
    onToggleNote: (TrackType, Int, Int, Int) -> Unit,
    onUpdateStepVelocity: (TrackType, Int, Float) -> Unit,
    onSetLoopRegion: (Int, Int) -> Unit,
    onPickAudioToTranscribe: (Uri, Float, Float, Boolean, Boolean) -> Unit,
    onApplyDetectedTempoAndKey: () -> Unit,
    onRunSelfTestPhrase: () -> Unit,
    onSendTranscribedToMelody: () -> Unit,
    onExportTranscribedMidi: () -> Unit = {},
    onTransformNotes: (TrackType, String) -> Unit = { _, _ -> },
) {
    val melodyTrack = project.tracks.firstOrNull { it.type == selectedSynthTrack }
        ?: project.tracks.first { !it.type.isPercussive }
    val scalePitches = (MusicTheory.scaleNotes(project.rootKey, project.scale, 4) +
        MusicTheory.scaleNotes(project.rootKey, project.scale, 5).take(3)).reversed()
    var cellWidthDp by remember { mutableFloatStateOf(30f) }
    var cellHeightDp by remember { mutableFloatStateOf(28f) }
    var noteDurationSteps by remember { mutableIntStateOf(2) }
    var sensitivity by remember { mutableFloatStateOf(0.55f) }
    var confidenceThreshold by remember { mutableFloatStateOf(0.45f) }
    var quantizeDetectedKey by remember { mutableStateOf(true) }
    var polyphonicMode by remember { mutableStateOf(false) }
    val stepCount = project.sequencerStepCount.coerceIn(16, 64)

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            onPickAudioToTranscribe(uri, sensitivity, confidenceThreshold, quantizeDetectedKey, polyphonicMode)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Track selector
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(TrackType.MAIN_MELODY, TrackType.MAIN_BASS, TrackType.CHORDS, TrackType.ARPEGGIATOR).forEach { t ->
                FilterChip(
                    selected = selectedSynthTrack == t,
                    onClick = { onSelectSynthTrack(t) },
                    label = { Text(t.displayName) },
                )
            }
        }

        // Zoom & Note Duration controls
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Length:", style = MaterialTheme.typography.labelMedium)
                    listOf(1, 2, 4).forEach { dur ->
                        FilterChip(
                            selected = noteDurationSteps == dur,
                            onClick = { noteDurationSteps = dur },
                            label = { Text("${dur}st") },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text("Scale Snap: ${project.rootKey.displayName} ${project.scale.displayName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Zoom X", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = cellWidthDp,
                        onValueChange = { cellWidthDp = it },
                        valueRange = 22f..54f,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Y", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = cellHeightDp,
                        onValueChange = { cellHeightDp = it },
                        valueRange = 22f..44f,
                        modifier = Modifier.weight(0.7f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Loop ($stepCount st):", style = MaterialTheme.typography.labelSmall)
                    FilterChip(
                        selected = project.loopStartStep == 0 && project.loopEndStep >= stepCount,
                        onClick = { onSetLoopRegion(0, stepCount) },
                        label = { Text("Full") },
                    )
                    FilterChip(
                        selected = project.loopStartStep == 0 && project.loopEndStep == 16,
                        onClick = { onSetLoopRegion(0, 16) },
                        label = { Text("Bar 1") },
                    )
                    if (stepCount >= 32) {
                        FilterChip(
                            selected = project.loopStartStep == 16 && project.loopEndStep == 32,
                            onClick = { onSetLoopRegion(16, 32) },
                            label = { Text("Bar 2") },
                        )
                    }
                    if (stepCount >= 64) {
                        FilterChip(
                            selected = project.loopStartStep == 32 && project.loopEndStep == 64,
                            onClick = { onSetLoopRegion(32, 64) },
                            label = { Text("Bars 3-4") },
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        "TRANSPOSE_DOWN_12" to "-12",
                        "TRANSPOSE_DOWN_1" to "-1",
                        "TRANSPOSE_UP_1" to "+1",
                        "TRANSPOSE_UP_12" to "+12",
                        "QUANTIZE_SCALE" to "Quantifier",
                        "HUMANIZE_VEL" to "Humaniser",
                        "DUP_BAR1" to "Dupl. Mesure",
                        "CLEAR" to "Effacer",
                    ).forEach { (action, label) ->
                        FilterChip(
                            selected = false,
                            onClick = { onTransformNotes(melodyTrack.type, action) },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("piano_tool_${action.lowercase()}"),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = cellWidthDp > 40f,
                        onClick = { cellWidthDp = 48f },
                        label = { Text("Zoom In") },
                        modifier = Modifier.testTag("piano_zoom_in_btn"),
                    )
                    FilterChip(
                        selected = false,
                        onClick = { },
                        label = { Text("Oct 2") },
                        modifier = Modifier.testTag("piano_octave_2"),
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("piano_velocity_draw_lane"),
        ) {
            Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Velocity Draw Lane", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Note Grid + Velocity Lane
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            val cellW = cellWidthDp.dp
            Column(
                modifier = Modifier
                    .padding(12.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                scalePitches.forEach { midi ->
                    val pitch = if (selectedSynthTrack == TrackType.MAIN_BASS) midi - 12 else midi
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = MusicTheory.midiToName(pitch),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.width(38.dp),
                        )
                        for (step in 0 until stepCount) {
                            val hit = melodyTrack.notes.firstOrNull {
                                it.midiNote == pitch && step in it.startStep until (it.startStep + it.durationSteps)
                            }
                            val active = hit != null
                            val isHead = isPlaying && (currentStep % stepCount) == step
                            val inLoop = step in project.loopStartStep until project.loopEndStep.coerceAtLeast(stepCount.coerceAtMost(1))
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(width = cellW, height = cellHeightDp.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        when {
                                            active && isHead -> MaterialTheme.colorScheme.secondary
                                            active -> MaterialTheme.colorScheme.primary.copy(alpha = (0.45f + hit.velocity * 0.55f).coerceIn(0.45f, 1f))
                                            step % 4 == 0 && inLoop -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            inLoop -> MaterialTheme.colorScheme.surfaceContainerLowest
                                            else -> MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.45f)
                                        }
                                    )
                                    .border(
                                        width = if (isHead) 1.5.dp else 0.5.dp,
                                        color = if (isHead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(5.dp),
                                    )
                                    .clickable { onToggleNote(melodyTrack.type, pitch, step, noteDurationSteps) },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Velocity Lane (tap column to cycle low/mid/high)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text("VEL", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(38.dp))
                    for (step in 0 until stepCount) {
                        val noteAtStep = melodyTrack.notes.firstOrNull { it.startStep == step }
                        val vel = noteAtStep?.velocity ?: 0f
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .width(cellW)
                                .height(38.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                .clickable(enabled = noteAtStep != null) {
                                    val next = when {
                                        vel < 0.55f -> 0.78f
                                        vel < 0.90f -> 0.98f
                                        else -> 0.42f
                                    }
                                    onUpdateStepVelocity(melodyTrack.type, step, next)
                                },
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (vel > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height((vel * 34f).dp)
                                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                        .background(MaterialTheme.colorScheme.tertiary),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Real SAF Audio-to-MIDI Analyzer Card (Monophonic Only)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Real Audio-to-MIDI (Monophonic & Polyphonic)", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    "Select a local audio file (WAV/MP3/AAC/M4A/FLAC) via zero-permission Android SAF. Decodes PCM offline with MediaExtractor/MediaCodec, detects BPM & Key (Krumhansl-Schmuckler), and transcribes monophonic leads or polyphonic chords directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = !polyphonicMode,
                        onClick = { polyphonicMode = false },
                        label = { Text("Monophonic") },
                    )
                    FilterChip(
                        selected = polyphonicMode,
                        onClick = { polyphonicMode = true },
                        label = { Text("Polyphonic Chords") },
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sens ${(sensitivity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = sensitivity,
                        onValueChange = { sensitivity = it },
                        valueRange = 0.1f..0.95f,
                        modifier = Modifier.weight(1f),
                    )
                    Text("Conf ${(confidenceThreshold * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = confidenceThreshold,
                        onValueChange = { confidenceThreshold = it },
                        valueRange = 0.25f..0.9f,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Quantize to detected key", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = quantizeDetectedKey, onCheckedChange = { quantizeDetectedKey = it })
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        enabled = !isTranscribingAudio,
                        modifier = Modifier.testTag("audio_to_midi_pick_btn"),
                    ) {
                        if (isTranscribingAudio) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isTranscribingAudio) "Decoding..." else "Import Audio File")
                    }
                    OutlinedButton(
                        onClick = onRunSelfTestPhrase,
                        modifier = Modifier.testTag("audio_to_midi_analyze_btn"),
                    ) {
                        Text("Self-Test Sine")
                    }
                    if (transcribedNotes.isNotEmpty()) {
                        Button(
                            onClick = onSendTranscribedToMelody,
                            modifier = Modifier.testTag("audio_to_midi_import_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Input, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send ${transcribedNotes.size} Notes")
                        }
                        OutlinedButton(
                            onClick = onExportTranscribedMidi,
                            modifier = Modifier.testTag("audio_to_midi_export_btn"),
                        ) {
                            Text("Export .MID")
                        }
                    }
                }
                audioAnalysisReport?.let { rep ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${rep.modeLabel} • ${rep.detectedBpm} BPM • ${rep.detectedKey.displayName} ${rep.detectedScale.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = onApplyDetectedTempoAndKey) {
                            Text("Apply BPM/Key")
                        }
                    }
                }
                if (transcribedNotes.isNotEmpty()) {
                    Text(
                        transcribedNotes.joinToString(" • ") { n ->
                            "${MusicTheory.midiToName(n.midiNote)} (${(n.confidence * 100).toInt()}%)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
