package com.example.ui.screens.workspace

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ArrangementSection
import com.example.domain.model.SectionType
import com.example.domain.model.TrackType
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import kotlin.math.roundToInt

@Composable
fun ArrangementEditorSection(
    sections: List<ArrangementSection>,
    availableTrackTypes: List<TrackType>,
    onAddSection: (SectionType) -> Unit,
    onDuplicateSection: (String) -> Unit,
    onDeleteSection: (String) -> Unit,
    onMoveSection: (String, Int) -> Unit,
    onUpdateBars: (String, Int) -> Unit,
    onUpdateEnergy: (String, Float) -> Unit,
    onToggleTrack: (String, TrackType) -> Unit,
    onToggleFilterSweep: (String) -> Unit,
    onGenerateAiSection: (SectionType) -> Unit = {},
    onGenerateFullSongArc: () -> Unit = {},
    onGenerateAiTransitions: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val totalBars = sections.sumOf { it.bars }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("arrangement_editor_section"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ViewTimeline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = StudioStrings.arrangeEditorTitle(lang),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "$totalBars ${StudioStrings.arrangeBars(lang)}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            // AI Section Generator row (Intro, Build-Up, Drop, Bridge, Full Arc)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = StudioStrings.aiSectionGenTitle(lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onGenerateFullSongArc,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("arrange_ai_full_arc_btn"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" " + if (lang == com.example.data.preferences.AppLanguage.FR) "Arc Complet IA" else "AI Full Arc")
                    }
                    FilledTonalButton(
                        onClick = onGenerateAiTransitions,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("arrange_ai_transitions_btn"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" " + if (lang == com.example.data.preferences.AppLanguage.FR) "Transitions IA" else "AI Transitions")
                    }
                    listOf(
                        SectionType.INTRO to "+ IA Intro",
                        SectionType.BUILD_UP to "+ IA Build",
                        SectionType.DROP to "+ IA Drop",
                        SectionType.BREAKDOWN to "+ IA Bridge",
                        SectionType.OUTRO to "+ IA Outro",
                    ).forEach { (secType, label) ->
                        FilterChip(
                            selected = false,
                            onClick = { onGenerateAiSection(secType) },
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("arrange_ai_${secType.name.lowercase()}"),
                        )
                    }
                }
            }

            // Quick add section type strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionType.entries.forEach { secType ->
                    FilterChip(
                        selected = false,
                        onClick = { onAddSection(secType) },
                        label = { Text("+ ${secType.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_section_${secType.name.lowercase()}"),
                    )
                }
            }

            // Interactive cards per section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                sections.forEachIndexed { idx, section ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("arrangement_section_card_$idx"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}. ${section.label}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "${section.type.name.replace('_', ' ')} • ${section.bars} ${StudioStrings.arrangeBars(lang)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onMoveSection(section.id, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.testTag("section_up_$idx"),
                                    ) {
                                        Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onMoveSection(section.id, 1) },
                                        enabled = idx < sections.lastIndex,
                                        modifier = Modifier.testTag("section_down_$idx"),
                                    ) {
                                        Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDuplicateSection(section.id) },
                                        modifier = Modifier.testTag("section_dup_$idx"),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = StudioStrings.duplicateBtn(lang), modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { onDeleteSection(section.id) },
                                        enabled = sections.size > 1,
                                        modifier = Modifier.testTag("section_del_$idx"),
                                    ) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = StudioStrings.deleteBtn(lang), modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            // Bars stepper + Filter Sweep toggle
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onUpdateBars(section.id, section.bars - 2) },
                                        enabled = section.bars > 2,
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease bars")
                                    }
                                    Text(
                                        text = "${section.bars} ${StudioStrings.arrangeBars(lang)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    IconButton(
                                        onClick = { onUpdateBars(section.id, section.bars + 2) },
                                        enabled = section.bars < 32,
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase bars")
                                    }
                                }
                                FilterChip(
                                    selected = section.filterSweep,
                                    onClick = { onToggleFilterSweep(section.id) },
                                    leadingIcon = { Icon(Icons.Rounded.Waves, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text("Sweep") },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }

                            // Energy slider
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(StudioStrings.arrangeEnergy(lang), style = MaterialTheme.typography.labelMedium)
                                    Text("${(section.energy * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                }
                                Slider(
                                    value = section.energy,
                                    onValueChange = { onUpdateEnergy(section.id, it) },
                                    valueRange = 0.15f..1.0f,
                                )
                            }

                            // Active tracks chips
                            Text(
                                text = StudioStrings.arrangeActiveTracks(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                availableTrackTypes.forEach { tType ->
                                    val active = tType in section.activeTracks
                                    FilterChip(
                                        selected = active,
                                        onClick = { onToggleTrack(section.id, tType) },
                                        label = { Text(tType.displayName) },
                                        modifier = Modifier.heightIn(min = 48.dp),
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
