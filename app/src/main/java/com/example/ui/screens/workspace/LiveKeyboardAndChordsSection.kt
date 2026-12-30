package com.example.ui.screens.workspace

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import com.example.ui.theme.StatusErrorDark
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.ChordEvent
import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.OscillatorWaveform
import com.example.domain.music.ChordProgressionGenerator
import com.example.domain.music.MusicTheory
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun LiveKeyboardAndChordsSection(
    rootKey: MusicalKey,
    scale: MusicalScale,
    waveform: OscillatorWaveform,
    currentStep: Int,
    onAuditionNote: (Int, OscillatorWaveform) -> Unit,
    onAuditionChord: (List<Int>, OscillatorWaveform) -> Unit,
    onStampChordAtStep: (List<Int>, Int, String) -> Unit,
    onApplyChordProgression: (List<ChordEvent>, String) -> Unit,
    onRecordLiveNote: ((midiNote: Int, step: Int, quantize: Boolean, overdub: Boolean) -> Unit)? = null,
    onRecordLiveChord: ((midiNotes: List<Int>, step: Int, quantize: Boolean, overdub: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    var baseOctave by remember { mutableIntStateOf(3) }
    var useSeventh by remember { mutableStateOf(true) }
    var stampOnTap by remember { mutableStateOf(false) }
    var recArmed by remember { mutableStateOf(false) }
    var recQuantize by remember { mutableStateOf(true) }
    var recOverdub by remember { mutableStateOf(true) }
    var selectedStyle by remember { mutableStateOf("Deep House") }
    var progressionSeed by remember { mutableLongStateOf(42L) }

    val romanLabels = listOf("I", "II", "III", "IV", "V", "VI", "VII")
    val blackSemitones = remember { setOf(1, 3, 6, 8, 10) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Larger Ergonomic Virtual Live Keyboard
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Piano, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(StudioStrings.liveKeyboardTitle(lang), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${rootKey.displayName} ${scale.displayName} • C$baseOctave–B${baseOctave + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = { baseOctave = (baseOctave - 1).coerceAtLeast(1) },
                            modifier = Modifier.testTag("kbd_oct_down"),
                        ) { Text("Oct −") }
                        OutlinedButton(
                            onClick = { baseOctave = (baseOctave + 1).coerceAtMost(5) },
                            modifier = Modifier.testTag("kbd_oct_up"),
                        ) { Text("Oct +") }
                    }
                }

                // Live REC toolbar synced to sequencer playhead
                if (onRecordLiveNote != null || onRecordLiveChord != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = recArmed,
                            onClick = { recArmed = !recArmed },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.FiberManualRecord,
                                    contentDescription = null,
                                    tint = if (recArmed) StatusErrorDark else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(if (recArmed) StudioStrings.recArmed(lang) else StudioStrings.recLabel(lang)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("live_rec_toggle"),
                        )
                        FilterChip(
                            selected = recQuantize,
                            onClick = { recQuantize = !recQuantize },
                            label = { Text(StudioStrings.recQuantize(lang)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("live_rec_quantize"),
                        )
                        FilterChip(
                            selected = recOverdub,
                            onClick = { recOverdub = !recOverdub },
                            label = { Text(StudioStrings.recOverdub(lang)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("live_rec_overdub"),
                        )
                    }
                }

                // 2 full chromatic octaves with large comfortable keys (52.dp x 108.dp)
                val startMidi = (baseOctave + 1) * 12
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    for (offset in 0..23) {
                        val midi = startMidi + offset
                        val semi = ((midi % 12) + 12) % 12
                        val isBlack = semi in blackSemitones
                        val inScale = MusicTheory.isInScale(midi, rootKey, scale)
                        val label = MusicTheory.midiToName(midi)
                        val bgColor = when {
                            isBlack && inScale -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                            isBlack -> Color(0xFF1F242D)
                            inScale -> MaterialTheme.colorScheme.primaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLowest
                        }
                        val fgColor = when {
                            isBlack -> Color.White
                            inScale -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            onClick = {
                                onAuditionNote(midi, waveform)
                                if (recArmed && onRecordLiveNote != null) {
                                    onRecordLiveNote(midi, currentStep, recQuantize, recOverdub)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = bgColor,
                            border = BorderStroke(
                                width = if (inScale) 1.5.dp else 1.dp,
                                color = if (inScale) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .width(if (isBlack) 48.dp else 54.dp)
                                .height(if (isBlack) 90.dp else 112.dp)
                                .testTag("live_key_$midi"),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (inScale) {
                                    Icon(
                                        Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = fgColor.copy(alpha = 0.7f),
                                        modifier = Modifier.size(14.dp),
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(14.dp))
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (inScale) FontWeight.Bold else FontWeight.Medium,
                                    color = fgColor,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Diatonic Chord Pads (I–VII)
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
                    Text(
                        StudioStrings.chordPadsTitle(lang),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(StudioStrings.seventhLabel(lang), style = MaterialTheme.typography.labelSmall)
                        Switch(
                            checked = useSeventh,
                            onCheckedChange = { useSeventh = it },
                            modifier = Modifier.testTag("chord_pads_7th_toggle"),
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !stampOnTap,
                        onClick = { stampOnTap = false },
                        label = { Text(StudioStrings.auditionOnly(lang)) },
                    )
                    FilterChip(
                        selected = stampOnTap,
                        onClick = { stampOnTap = true },
                        label = { Text(StudioStrings.stampChord(lang)) },
                    )
                }

                val degreeCount = scale.intervals.size.coerceAtMost(7)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (deg in 0 until degreeCount) {
                        val symbol = MusicTheory.chordSymbolForDegree(rootKey, scale, deg, useSeventh = useSeventh)
                        val midiNotes = MusicTheory.buildChordMidi(rootKey, scale, deg, octave = baseOctave, useSeventh = useSeventh)
                        val roman = romanLabels.getOrElse(deg) { "${deg + 1}" }
                        Surface(
                            onClick = {
                                onAuditionChord(midiNotes, waveform)
                                if (recArmed && onRecordLiveChord != null) {
                                    onRecordLiveChord(midiNotes, currentStep, recQuantize, recOverdub)
                                } else if (stampOnTap) {
                                    onStampChordAtStep(midiNotes, currentStep, symbol)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .width(84.dp)
                                .height(68.dp)
                                .testTag("chord_pad_$deg"),
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = roman,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = symbol,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interactive Chord Progression Generator
        val ideas = remember(rootKey, scale, selectedStyle, useSeventh, progressionSeed) {
            ChordProgressionGenerator.generateIdeas(
                rootKey = rootKey,
                scale = scale,
                styleFilter = selectedStyle,
                useSeventh = useSeventh,
                seed = progressionSeed,
            )
        }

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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(StudioStrings.progressionGenTitle(lang), style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedButton(
                        onClick = { progressionSeed += 7L },
                        modifier = Modifier.testTag("progression_shuffle_btn"),
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(StudioStrings.shuffle(lang))
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ChordProgressionGenerator.styles.forEach { style ->
                        FilterChip(
                            selected = selectedStyle == style,
                            onClick = { selectedStyle = style },
                            label = { Text(style) },
                            modifier = Modifier.testTag("prog_style_${style.lowercase().replace(" ", "_")}"),
                        )
                    }
                }

                ideas.forEach { idea ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(idea.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (lang == AppLanguage.FR) idea.descriptionFr else idea.descriptionEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                idea.chords.forEach { chord ->
                                                    onAuditionChord(chord.midiNotes, waveform)
                                                    delay(560L)
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("prog_preview_${idea.id}"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = StudioStrings.previewProgression(lang))
                                    }
                                    Button(
                                        onClick = { onApplyChordProgression(idea.chords, idea.name) },
                                        modifier = Modifier.testTag("prog_apply_${idea.id}"),
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(StudioStrings.applyProgression(lang))
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                idea.chords.forEach { chord ->
                                    Surface(
                                        onClick = { onAuditionChord(chord.midiNotes, waveform) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    ) {
                                        Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                            Text(
                                                text = chord.symbol,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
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
    }
}
