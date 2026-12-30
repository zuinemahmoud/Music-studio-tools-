package com.example.ui.screens.workspace

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.ArpMode
import com.example.domain.model.ArpRate
import com.example.domain.model.ArpSettings
import com.example.domain.model.TrackType
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import kotlin.math.roundToInt

@Composable
fun ArpAndStrumCard(
    trackType: TrackType,
    arp: ArpSettings,
    onUpdateArp: (TrackType, ArpSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("arp_strum_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = StudioStrings.arpTitle(lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = trackType.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Switch(
                    checked = arp.enabled,
                    onCheckedChange = { onUpdateArp(trackType, arp.copy(enabled = it)) },
                    modifier = Modifier.testTag("arp_enable_switch"),
                )
            }

            if (arp.enabled) {
                Text(
                    text = StudioStrings.arpMode(lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ArpMode.entries.forEach { mode ->
                        FilterChip(
                            selected = arp.mode == mode,
                            onClick = { onUpdateArp(trackType, arp.copy(mode = mode)) },
                            label = { Text(if (lang == AppLanguage.FR) mode.labelFr else mode.labelEn) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("arp_mode_${mode.name.lowercase()}"),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = StudioStrings.arpRate(lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ArpRate.entries.forEach { rate ->
                                FilterChip(
                                    selected = arp.rate == rate,
                                    onClick = { onUpdateArp(trackType, arp.copy(rate = rate)) },
                                    label = { Text(rate.label) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }
                }

                Column {
                    Text(
                        text = "${StudioStrings.arpOctaves(lang)}: ${arp.octaves}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3).forEach { oct ->
                            FilterChip(
                                selected = arp.octaves == oct,
                                onClick = { onUpdateArp(trackType, arp.copy(octaves = oct)) },
                                label = { Text("$oct Oct") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(StudioStrings.arpGate(lang), style = MaterialTheme.typography.labelMedium)
                        Text("${(arp.gate * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(
                        value = arp.gate,
                        onValueChange = { onUpdateArp(trackType, arp.copy(gate = it)) },
                        valueRange = 0.15f..1.0f,
                        modifier = Modifier.testTag("arp_gate_slider"),
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(StudioStrings.arpStrum(lang), style = MaterialTheme.typography.labelMedium)
                    Text("${arp.strumMs} ms", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                Slider(
                    value = arp.strumMs.toFloat(),
                    onValueChange = { onUpdateArp(trackType, arp.copy(strumMs = it.roundToInt())) },
                    valueRange = 0f..80f,
                    modifier = Modifier.testTag("arp_strum_slider"),
                )
            }
        }
    }
}
