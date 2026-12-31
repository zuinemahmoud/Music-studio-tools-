package com.example.ui.screens.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.ModMatrixRoute
import com.example.domain.model.ModSource
import com.example.domain.model.ModTarget
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.SynthPreset
import com.example.domain.model.TrackType
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import kotlin.math.roundToInt

@Composable
fun FmWavetableModMatrixCard(
    trackType: TrackType,
    preset: SynthPreset,
    onSelectWaveform: (TrackType, OscillatorWaveform) -> Unit,
    onUpdateFmAndWavetable: (TrackType, Float, Float, Float) -> Unit,
    onUpdateModMatrix: (TrackType, List<ModMatrixRoute>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val fmRatios = listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f, 4.0f)
    val wavetableFrames = if (lang == AppLanguage.FR) {
        listOf("Sinus pur", "Chaud", "Résonant", "Formant")
    } else {
        listOf("Pure Sine", "Warm", "Hollow", "Formant")
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("fm_wavetable_mod_card"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = StudioStrings.fmWavetableTitle(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = preset.waveform == OscillatorWaveform.WAVETABLE,
                        onClick = { onSelectWaveform(trackType, OscillatorWaveform.WAVETABLE) },
                        label = { Text("Wavetable") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("engine_mode_wavetable"),
                    )
                    FilterChip(
                        selected = preset.waveform == OscillatorWaveform.FM,
                        onClick = {
                            onSelectWaveform(trackType, OscillatorWaveform.FM)
                            if (preset.fmIndex < 0.6f) {
                                onUpdateFmAndWavetable(trackType, preset.wavetablePos, preset.fmRatio, 1.8f)
                            }
                        },
                        label = { Text("FM 2-Op") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("engine_mode_fm"),
                    )
                }
            }

            // Wavetable Morph Frame Position
            val frameIdx = (preset.wavetablePos * 3f).roundToInt().coerceIn(0, 3)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Position Wavetable (${wavetableFrames[frameIdx]})" else "Wavetable Morph (${wavetableFrames[frameIdx]})",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        text = "${(preset.wavetablePos * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = preset.wavetablePos,
                    onValueChange = { onUpdateFmAndWavetable(trackType, it, preset.fmRatio, preset.fmIndex) },
                    valueRange = 0f..1f,
                    modifier = Modifier.testTag("wavetable_pos_slider"),
                )
            }

            // 2-Op FM Carrier:Modulator Ratio & Depth
            Text(
                text = if (lang == AppLanguage.FR) {
                    "Synthèse FM • Ratio ${"%.2f".format(preset.fmRatio)}x • Index ${"%.2f".format(preset.fmIndex)}"
                } else {
                    "2-Op FM Engine • Ratio ${"%.2f".format(preset.fmRatio)}x • Index ${"%.2f".format(preset.fmIndex)}"
                },
                style = MaterialTheme.typography.labelMedium,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                fmRatios.forEach { ratio ->
                    val active = kotlin.math.abs(preset.fmRatio - ratio) < 0.08f
                    FilterChip(
                        selected = active,
                        onClick = { onUpdateFmAndWavetable(trackType, preset.wavetablePos, ratio, preset.fmIndex.coerceAtLeast(1.2f)) },
                        label = { Text("${ratio}x") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Ratio fin (${"%.2f".format(preset.fmRatio)})" else "Fine Ratio (${"%.2f".format(preset.fmRatio)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = preset.fmRatio,
                        onValueChange = { onUpdateFmAndWavetable(trackType, preset.wavetablePos, it, preset.fmIndex) },
                        valueRange = 0.25f..6.0f,
                        modifier = Modifier.testTag("fm_ratio_slider"),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "FM Index (${"%.2f".format(preset.fmIndex)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = preset.fmIndex,
                        onValueChange = { onUpdateFmAndWavetable(trackType, preset.wavetablePos, preset.fmRatio, it) },
                        valueRange = 0f..5.5f,
                        modifier = Modifier.testTag("fm_index_slider"),
                    )
                }
            }

            // 4-Slot Modulation Matrix
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(StudioStrings.modMatrixTitle(lang), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = {
                        if (preset.modMatrix.size < 4) {
                            val nextRoute = when (preset.modMatrix.size) {
                                0 -> ModMatrixRoute(ModSource.LFO, ModTarget.FILTER_CUTOFF, 0.45f)
                                1 -> ModMatrixRoute(ModSource.ENV_ADSR, ModTarget.FM_INDEX, 0.50f)
                                2 -> ModMatrixRoute(ModSource.LFO, ModTarget.WAVETABLE_POS, 0.40f)
                                else -> ModMatrixRoute(ModSource.RANDOM_STEP, ModTarget.PAN, 0.35f)
                            }
                            onUpdateModMatrix(trackType, preset.modMatrix + nextRoute)
                        }
                    },
                    enabled = preset.modMatrix.size < 4,
                    modifier = Modifier.testTag("mod_matrix_add_btn"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (lang == AppLanguage.FR) "Ajouter" else "Add")
                }
            }

            // One-tap Modulation Macro Presets
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateModMatrix(
                            trackType,
                            listOf(
                                ModMatrixRoute(ModSource.LFO, ModTarget.FILTER_CUTOFF, 0.58f),
                                ModMatrixRoute(ModSource.LFO, ModTarget.PAN, 0.28f),
                            ),
                        )
                    },
                    label = { Text(if (lang == AppLanguage.FR) "Macro: Wobble Filtre" else "Macro: Filter Wobble") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateModMatrix(
                            trackType,
                            listOf(
                                ModMatrixRoute(ModSource.LFO, ModTarget.WAVETABLE_POS, 0.65f),
                                ModMatrixRoute(ModSource.ENV_ADSR, ModTarget.FM_INDEX, 0.52f),
                            ),
                        )
                    },
                    label = { Text(if (lang == AppLanguage.FR) "Macro: Morph Évolutif" else "Macro: Evolving Morph") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
                FilterChip(
                    selected = false,
                    onClick = {
                        onUpdateModMatrix(
                            trackType,
                            listOf(
                                ModMatrixRoute(ModSource.VELOCITY, ModTarget.FM_INDEX, 0.60f),
                                ModMatrixRoute(ModSource.RANDOM_STEP, ModTarget.PAN, 0.40f),
                            ),
                        )
                    },
                    label = { Text(if (lang == AppLanguage.FR) "Macro: Pluck Dynamique" else "Macro: Dynamic Pluck") },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }

            if (preset.modMatrix.isEmpty()) {
                Text(
                    text = if (lang == AppLanguage.FR) "Aucune route active. Touchez + Ajouter ou une macro ci-dessus."
                    else "No active routes. Tap + Add or pick a macro preset above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                preset.modMatrix.forEachIndexed { idx, route ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mod_route_row_$idx"),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        val nextSrc = ModSource.entries[(route.source.ordinal + 1) % ModSource.entries.size]
                                        val updated = preset.modMatrix.toMutableList().apply {
                                            this[idx] = route.copy(source = nextSrc)
                                        }
                                        onUpdateModMatrix(trackType, updated)
                                    },
                                    label = {
                                        Text(if (lang == AppLanguage.FR) route.source.labelFr else route.source.label)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("mod_route_source_$idx"),
                                )
                                Text("→", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        val nextDst = ModTarget.entries[(route.target.ordinal + 1) % ModTarget.entries.size]
                                        val updated = preset.modMatrix.toMutableList().apply {
                                            this[idx] = route.copy(target = nextDst)
                                        }
                                        onUpdateModMatrix(trackType, updated)
                                    },
                                    label = {
                                        Text(if (lang == AppLanguage.FR) route.target.labelFr else route.target.label)
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("mod_route_target_$idx"),
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "${if (route.amount >= 0) "+" else ""}${(route.amount * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(
                                    onClick = {
                                        val updated = preset.modMatrix.toMutableList().apply { removeAt(idx) }
                                        onUpdateModMatrix(trackType, updated)
                                    },
                                    modifier = Modifier.testTag("mod_route_delete_$idx"),
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = StudioStrings.deleteBtn(lang),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Slider(
                                value = route.amount,
                                onValueChange = { amt ->
                                    val updated = preset.modMatrix.toMutableList().apply {
                                        this[idx] = route.copy(amount = amt)
                                    }
                                    onUpdateModMatrix(trackType, updated)
                                },
                                valueRange = -1f..1f,
                                modifier = Modifier.testTag("mod_route_amount_$idx"),
                            )
                        }
                    }
                }
            }
        }
    }
}
