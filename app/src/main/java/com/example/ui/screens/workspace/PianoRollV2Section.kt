package com.example.ui.screens.workspace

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
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.MusicProject
import com.example.domain.model.TrackType
import com.example.domain.model.TranscribedMidiNote
import com.example.domain.music.MusicTheory

@Composable
fun PianoRollV2Section(
    project: MusicProject,
    selectedSynthTrack: TrackType,
    transcribedNotes: List<TranscribedMidiNote>,
    isPlaying: Boolean,
    currentStep: Int,
    onSelectSynthTrack: (TrackType) -> Unit,
    onToggleNote: (TrackType, Int, Int, Int) -> Unit,
    onUpdateStepVelocity: (TrackType, Int, Float) -> Unit,
    onAnalyzeMonophonicAudio: () -> Unit,
    onSendTranscribedToMelody: () -> Unit,
) {
    val melodyTrack = project.tracks.firstOrNull { it.type == selectedSynthTrack }
        ?: project.tracks.first { !it.type.isPercussive }
    val scalePitches = (MusicTheory.scaleNotes(project.rootKey, project.scale, 4) +
        MusicTheory.scaleNotes(project.rootKey, project.scale, 5).take(3)).reversed()
    var cellWidthDp by remember { mutableFloatStateOf(32f) }
    var noteDurationSteps by remember { mutableIntStateOf(2) }
    val stepCount = project.sequencerStepCount.coerceIn(16, 32)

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
                    Text("Zoom", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = cellWidthDp,
                        onValueChange = { cellWidthDp = it },
                        valueRange = 26f..54f,
                        modifier = Modifier.weight(1f),
                    )
                }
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
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(width = cellW, height = 28.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(
                                        when {
                                            active && isHead -> MaterialTheme.colorScheme.secondary
                                            active -> MaterialTheme.colorScheme.primary.copy(alpha = (0.45f + (hit?.velocity ?: 0.8f) * 0.55f).coerceIn(0.45f, 1f))
                                            step % 4 == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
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

        // Honest Monophonic Audio-to-MIDI Analyzer Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("Monophonic Audio-to-MIDI (Autocorrelation)", style = MaterialTheme.typography.titleSmall)
                }
                Text(
                    "Lightweight offline pitch/onset detector for monophonic leads, basslines, or humming. Polyphonic chord transcription (e.g., Basic Pitch ML) is not bundled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onAnalyzeMonophonicAudio,
                        modifier = Modifier.testTag("audio_to_midi_analyze_btn"),
                    ) {
                        Text("Analyze Demo Phrase")
                    }
                    if (transcribedNotes.isNotEmpty()) {
                        Button(
                            onClick = onSendTranscribedToMelody,
                            modifier = Modifier.testTag("audio_to_midi_import_btn"),
                        ) {
                            Icon(Icons.Rounded.Input, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Send ${transcribedNotes.size} Notes")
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
