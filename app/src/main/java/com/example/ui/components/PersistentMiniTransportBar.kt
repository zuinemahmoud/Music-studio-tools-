package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.MusicProject
import com.example.domain.model.PatternSlot
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.ui.theme.StatusErrorDark
import com.example.ui.theme.StatusSuccessDark

@Composable
fun PersistentMiniTransportBar(
    project: MusicProject,
    isPlaying: Boolean,
    currentStep: Int,
    activeChainSlot: PatternSlot,
    peakLevel: Float,
    isClipping: Boolean,
    canUndo: Boolean,
    canRedo: Boolean,
    undoCount: Int,
    backgroundPlaybackActive: Boolean,
    onTogglePlay: () -> Unit,
    onBpmChange: (Int) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenUndoHistory: () -> Unit,
    onToggleBackgroundPlayback: () -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val animPeak by animateFloatAsState(
        targetValue = if (isPlaying) peakLevel.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 80),
        label = "mini_transport_peak",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("persistent_mini_transport_bar"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(
            width = 1.dp,
            color = if (isPlaying) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        tonalElevation = 3.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Micro peak meter bar along the top edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animPeak)
                        .height(3.dp)
                        .background(
                            if (isClipping) StatusErrorDark
                            else if (isPlaying) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilledIconButton(
                    onClick = onTogglePlay,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                        contentColor = if (isPlaying) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("mini_transport_play_btn"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) {
                            if (lang == AppLanguage.FR) "Pause" else "Pause"
                        } else {
                            if (lang == AppLanguage.FR) "Lecture" else "Play"
                        },
                    )
                }

                // Project + Live Step / Pattern badge (tap to jump to Studio)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenStudio)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("mini_transport_project_info"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = project.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "PAT ${activeChainSlot.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isPlaying) StatusSuccessDark else MaterialTheme.colorScheme.outline),
                        )
                        Text(
                            text = "${project.bpm} BPM • STEP ${(currentStep + 1).toString().padStart(2, '0')}/${project.sequencerStepCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Quick BPM steppers
                IconButton(
                    onClick = { onBpmChange((project.bpm - 1).coerceIn(60, 200)) },
                    modifier = Modifier.testTag("mini_transport_bpm_minus"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = if (lang == AppLanguage.FR) "Diminuer BPM" else "Decrease BPM",
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = { onBpmChange((project.bpm + 1).coerceIn(60, 200)) },
                    modifier = Modifier.testTag("mini_transport_bpm_plus"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = if (lang == AppLanguage.FR) "Augmenter BPM" else "Increase BPM",
                        modifier = Modifier.size(18.dp),
                    )
                }

                // Undo / Redo / History
                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("mini_transport_undo_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = StudioStrings.undoBtn(lang),
                        modifier = Modifier.size(19.dp),
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("mini_transport_redo_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = StudioStrings.redoBtn(lang),
                        modifier = Modifier.size(19.dp),
                    )
                }
                FilledTonalIconButton(
                    onClick = onOpenUndoHistory,
                    modifier = Modifier.testTag("mini_transport_history_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = StudioStrings.undoHistoryTitle(lang),
                            modifier = Modifier.size(19.dp),
                        )
                        if (undoCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(1.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }

                // Background / Lockscreen Playback toggle
                FilledTonalIconButton(
                    onClick = onToggleBackgroundPlayback,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (backgroundPlaybackActive) MaterialTheme.colorScheme.tertiaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (backgroundPlaybackActive) MaterialTheme.colorScheme.onTertiaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.testTag("mini_transport_bg_audio_btn"),
                ) {
                    Icon(
                        imageVector = if (backgroundPlaybackActive) Icons.Rounded.Lock else Icons.Rounded.Headphones,
                        contentDescription = StudioStrings.backgroundAudioLabel(lang),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UndoHistoryBottomSheet(
    undoLabels: List<String>,
    redoLabels: List<String>,
    onUndoSteps: (Int) -> Unit,
    onRedoSteps: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp)
                .testTag("undo_history_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(StudioStrings.undoHistoryTitle(lang), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (lang == AppLanguage.FR) "${undoLabels.size}/40 étapes Annuler • ${redoLabels.size} Rétablir"
                            else "${undoLabels.size}/40 Undo steps • ${redoLabels.size} Redo",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(StudioStrings.closeBtn(lang))
                }
            }

            if (undoLabels.isEmpty() && redoLabels.isEmpty()) {
                Text(
                    text = StudioStrings.undoHistoryEmpty(lang),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (redoLabels.isNotEmpty()) {
                        item {
                            Text(
                                text = if (lang == AppLanguage.FR) "Actions prêtes à rétablir" else "Redo Stack",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                        itemsIndexed(redoLabels) { index, label ->
                            Surface(
                                onClick = {
                                    onRedoSteps(index + 1)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("redo_history_item_$index"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "+${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                        item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)) }
                    }

                    if (undoLabels.isNotEmpty()) {
                        item {
                            Text(
                                text = if (lang == AppLanguage.FR) "Éditions récentes (touchez pour revenir à l'état)" else "Recent Edits (tap to restore)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        itemsIndexed(undoLabels) { index, label ->
                            Surface(
                                onClick = {
                                    onUndoSteps(index + 1)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("undo_history_item_$index"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "-${index + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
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
