package com.example.ui.screens.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.audio.AudioSlice
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.DrumVoice
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import kotlin.math.roundToInt

@Composable
fun SampleSlicerCard(
    samples: List<AudioSampleItem>,
    slicedAudioName: String?,
    audioSlices: List<AudioSlice>,
    waveformPeaks: List<Float>,
    isSlicing: Boolean,
    onSliceSample: (AudioSampleItem, Float, Int, Boolean) -> Unit,
    onSliceDemoBreak: (Float, Int, Boolean) -> Unit,
    onAuditionSlice: (AudioSlice) -> Unit,
    onAssignSliceToPad: (AudioSlice, DrumVoice) -> Unit,
    onAutoMapSlices: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    var sensitivity by remember { mutableFloatStateOf(0.55f) }
    var maxSlices by remember { mutableIntStateOf(6) }
    var equalGrid by remember { mutableStateOf(false) }
    var selectedSliceIdx by remember(audioSlices) { mutableIntStateOf(0) }
    var targetVoice by remember { mutableStateOf(DrumVoice.KICK) }

    val padVoices = listOf(
        DrumVoice.KICK,
        DrumVoice.SNARE,
        DrumVoice.HI_HAT,
        DrumVoice.CLAP,
        DrumVoice.PERC,
        DrumVoice.TOM,
        DrumVoice.RIM,
        DrumVoice.SHAKER,
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sample_slicer_card"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(StudioStrings.slicerTitle(lang), style = MaterialTheme.typography.titleMedium)
                    Text(
                        StudioStrings.slicerSubtitle(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Slicing settings: Mode + Sensitivity + Max Slices
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = !equalGrid,
                    onClick = { equalGrid = false },
                    label = { Text(if (lang == AppLanguage.FR) "Transitoires" else "Transients") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("slicer_mode_transient"),
                )
                FilterChip(
                    selected = equalGrid,
                    onClick = { equalGrid = true },
                    label = { Text(if (lang == AppLanguage.FR) "Grille égale" else "Equal Grid") },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("slicer_mode_grid"),
                )
                listOf(4, 6, 8).forEach { count ->
                    FilterChip(
                        selected = maxSlices == count,
                        onClick = { maxSlices = count },
                        label = { Text("$count ${if (lang == AppLanguage.FR) "tr." else "sl."}") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }

            if (!equalGrid) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Sensibilité transitoires : ${(sensitivity * 100).roundToInt()}%"
                        else "Transient Sensitivity: ${(sensitivity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = sensitivity,
                        onValueChange = { sensitivity = it },
                        valueRange = 0.1f..0.95f,
                        modifier = Modifier.testTag("slicer_sensitivity_slider"),
                    )
                }
            }

            // Source triggers: Built-in Studio Break OR User Samples
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onSliceDemoBreak(sensitivity, maxSlices, equalGrid) },
                    enabled = !isSlicing,
                    modifier = Modifier.testTag("slicer_demo_break_btn"),
                ) {
                    Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (lang == AppLanguage.FR) "Découper Break Démo" else "Chop Demo Break")
                }
                samples.take(8).forEach { sample ->
                    OutlinedButton(
                        onClick = { onSliceSample(sample, sensitivity, maxSlices, equalGrid) },
                        enabled = !isSlicing,
                    ) {
                        Text(
                            text = sample.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (isSlicing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (waveformPeaks.isNotEmpty() && audioSlices.isNotEmpty()) {
                val primary = MaterialTheme.colorScheme.primary
                val secondary = MaterialTheme.colorScheme.secondary
                val trackBg = MaterialTheme.colorScheme.surfaceContainerLowest
                val totalSamples = audioSlices.last().endSample.coerceAtLeast(1)

                Text(
                    text = "${slicedAudioName ?: "Audio"} • ${audioSlices.size} ${if (lang == AppLanguage.FR) "tranches" else "slices"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(trackBg),
                ) {
                    val barCount = waveformPeaks.size.coerceAtLeast(1)
                    val barW = (size.width / barCount).coerceAtLeast(2f)
                    waveformPeaks.forEachIndexed { idx, amp ->
                        val h = (amp.coerceIn(0.05f, 1f) * size.height * 0.85f)
                        drawRect(
                            color = primary.copy(alpha = 0.72f),
                            topLeft = Offset(idx * barW, (size.height - h) / 2f),
                            size = Size((barW - 1.5f).coerceAtLeast(1f), h),
                        )
                    }
                    audioSlices.forEachIndexed { idx, slice ->
                        if (idx > 0) {
                            val x = (slice.startSample.toFloat() / totalSamples) * size.width
                            drawLine(
                                color = secondary,
                                start = Offset(x, 0f),
                                end = Offset(x, size.height),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                    }
                }

                // Slice selector + immediate audition
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    audioSlices.forEachIndexed { idx, slice ->
                        FilterChip(
                            selected = selectedSliceIdx == idx,
                            onClick = {
                                selectedSliceIdx = idx
                                onAuditionSlice(slice)
                            },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("#${idx + 1} (${slice.durationMs}ms)") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("slicer_slice_chip_$idx"),
                        )
                    }
                }

                // Assign selected slice to single pad OR auto-map all
                val activeSlice = audioSlices.getOrNull(selectedSliceIdx) ?: audioSlices.first()
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    padVoices.forEach { voice ->
                        FilterChip(
                            selected = targetVoice == voice,
                            onClick = { targetVoice = voice },
                            label = { Text(voice.label) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onAssignSliceToPad(activeSlice, targetVoice) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slicer_assign_single_btn"),
                    ) {
                        Text(if (lang == AppLanguage.FR) "Envoyer → ${targetVoice.label}" else "Assign → ${targetVoice.label}")
                    }
                    Button(
                        onClick = { onAutoMapSlices(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("slicer_automap_btn"),
                    ) {
                        Icon(Icons.Rounded.GridView, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (lang == AppLanguage.FR) "Auto-Pad + Motif" else "Auto-Map + Groove")
                    }
                }
            }
        }
    }
}
