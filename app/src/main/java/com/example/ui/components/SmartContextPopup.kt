package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.ai.SmartAction
import com.example.domain.ai.SmartPopupSnapshot
import com.example.domain.ai.SmartSeverity
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.MusicProject
import com.example.domain.music.MusicTheory
import com.example.ui.theme.AccentPalette

@Composable
fun SmartContextPopupDialog(
    snapshot: SmartPopupSnapshot,
    project: MusicProject,
    harmonicReport: MusicTheory.HarmonicCoherenceReport?,
    isClipping: Boolean,
    intelligenceMode: IntelligenceMode,
    onDismiss: () -> Unit,
    onExecuteAction: (SmartAction) -> Unit,
    onBpmChange: (Int) -> Unit,
    onSelectMode: (IntelligenceMode) -> Unit,
    onOpenHelp: () -> Unit,
) {
    val healthColor by animateColorAsState(
        targetValue = when {
            snapshot.healthScore >= 85 -> MaterialTheme.colorScheme.tertiary
            snapshot.healthScore >= 65 -> MaterialTheme.colorScheme.secondary
            else -> MaterialTheme.colorScheme.error
        },
        label = "smart_health_color",
    )
    val quickBpms = listOf(84, 96, 108, 122, 124, 128, 140, 174)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .heightIn(max = 700.dp)
                .testTag("smart_context_popup_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 8.dp,
        ) {
            Column {
                // Smart Context Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(healthColor.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${snapshot.healthScore}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = healthColor,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "POPUP INTELLIGENT",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.75f),
                                    ) {
                                        Text(
                                            text = snapshot.routeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = snapshot.headline,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = snapshot.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        IconButton(onClick = onOpenHelp) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = "Aide Studio")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Fermer le popup intelligent")
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Live Telemetry Strip
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TelemetryBadge(
                            label = "Accord",
                            value = "${harmonicReport?.scorePercent ?: 100}%",
                            alert = (harmonicReport?.outOfKeyNotes ?: 0) > 0,
                        )
                        TelemetryBadge(
                            label = "Master",
                            value = if (isClipping) "CLIP!" else "${project.mastering.targetLufs} LUFS",
                            alert = isClipping,
                        )
                        TelemetryBadge(
                            label = "Tonalité",
                            value = "${project.rootKey.displayName} ${project.scale.displayName}",
                            alert = false,
                        )
                        TelemetryBadge(
                            label = "Durée",
                            value = "~${project.durationSeconds}s",
                            alert = false,
                        )
                        TelemetryBadge(
                            label = "Verrous",
                            value = "${project.tracks.count { it.locked }}/${project.tracks.size}",
                            alert = false,
                        )
                    }

                    // Prioritized Smart Recommendations
                    Text(
                        text = "Recommandations contextuelles",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    snapshot.recommendations.forEach { rec ->
                        val accentColor = when (rec.severity) {
                            SmartSeverity.CRITICAL -> MaterialTheme.colorScheme.error
                            SmartSeverity.RECOMMENDED -> MaterialTheme.colorScheme.primary
                            SmartSeverity.TIP -> MaterialTheme.colorScheme.tertiary
                        }
                        val icon = when (rec.severity) {
                            SmartSeverity.CRITICAL -> Icons.Rounded.Warning
                            SmartSeverity.RECOMMENDED -> Icons.Rounded.AutoAwesome
                            SmartSeverity.TIP -> Icons.Rounded.Lightbulb
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("smart_rec_${rec.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(
                                width = if (rec.severity == SmartSeverity.CRITICAL) 1.5.dp else 1.dp,
                                color = if (rec.severity == SmartSeverity.CRITICAL) accentColor.copy(alpha = 0.65f)
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = rec.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = rec.reason,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onExecuteAction(rec.action) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("smart_rec_btn_${rec.id}"),
                                ) {
                                    Text(rec.actionLabel, maxLines = 1)
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Instant BPM Nudger
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text("Tempo rapide", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "${project.bpm} BPM • ajustement en direct",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { onBpmChange((project.bpm - 5).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)) },
                                modifier = Modifier.testTag("smart_bpm_minus_5"),
                            ) { Text("-5") }
                            IconButton(
                                onClick = { onBpmChange((project.bpm - 1).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)) },
                                modifier = Modifier.testTag("smart_bpm_minus_1"),
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Diminuer le BPM de 1")
                            }
                            IconButton(
                                onClick = { onBpmChange((project.bpm + 1).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)) },
                                modifier = Modifier.testTag("smart_bpm_plus_1"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Augmenter le BPM de 1")
                            }
                            TextButton(
                                onClick = { onBpmChange((project.bpm + 5).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)) },
                                modifier = Modifier.testTag("smart_bpm_plus_5"),
                            ) { Text("+5") }
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickBpms.forEach { preset ->
                            FilterChip(
                                selected = project.bpm == preset,
                                onClick = { onBpmChange(preset) },
                                label = { Text("$preset") },
                            )
                        }
                    }

                    // Instant Intelligence Mode Switcher
                    Text("Mode de création IA", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        IntelligenceMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(idx, IntelligenceMode.entries.size),
                                onClick = { onSelectMode(mode) },
                                selected = intelligenceMode == mode,
                                modifier = Modifier.testTag("smart_mode_${mode.name.lowercase()}"),
                            ) {
                                Text(mode.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Direct Pop-Up Tools Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onExecuteAction(SmartAction.OpenTemplates) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Templates", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onExecuteAction(SmartAction.OpenScriptPreview) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Script", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onExecuteAction(SmartAction.OpenThemes) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("${AccentPalette.entries.size} Thèmes", maxLines = 1)
                        }
                    }

                    Button(
                        onClick = { onExecuteAction(SmartAction.OpenQuickHub) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("smart_open_full_hub"),
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ouvrir le Hub Complet (Transport, Exports, Actions)")
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryBadge(label: String, value: String, alert: Boolean) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (alert) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!alert) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(13.dp),
                )
            } else {
                Icon(
                    Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(13.dp),
                )
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (alert) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}
