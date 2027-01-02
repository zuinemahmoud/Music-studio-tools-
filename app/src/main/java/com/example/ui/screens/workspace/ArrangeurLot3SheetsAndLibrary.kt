package com.example.ui.screens.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.model.ArrangeBlock
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ArrangeGridSnap
import com.example.domain.model.MusicProject
import com.example.domain.model.PatternSlot
import com.example.domain.model.SnapMode
import com.example.domain.model.SongSampleClock
import com.example.domain.model.TrackType
import com.example.ui.i18n.LocalAppLanguage

sealed interface LibraryDragPayload {
    val label: String
    data class Pattern(val slot: PatternSlot, override val label: String = "Pattern ${slot.label}") : LibraryDragPayload
    data class TrackLoop(val trackType: TrackType, override val label: String = trackType.shortName) : LibraryDragPayload
    data class AudioClip(val clipId: String, override val label: String) : LibraryDragPayload
}

@Composable
internal fun ArrangeurProjectLibraryBar(
    project: MusicProject,
    onPlacePatternSlot: (PatternSlot) -> Unit,
    onPlaceTrackLoop: (TrackType) -> Unit,
    onPlaceAudioClip: (String) -> Unit,
    onImportWavMp3Midi: () -> Unit,
    onDragStart: (LibraryDragPayload, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
) {
    val lang = LocalAppLanguage.current
    val isFr = lang == AppLanguage.FR
    var libraryTab by remember { mutableStateOf(0) } // 0 = Patterns, 1 = Pistes/Boucles, 2 = Audio

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("arrange_library_card"),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isFr) "Bibliothèque projet (glisser ou toucher)" else "Project Library (drag or tap)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FilledTonalButton(
                    onClick = onImportWavMp3Midi,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("arrange_import_media_btn"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (isFr) "WAV / MP3 / MIDI" else "Import Audio/MIDI", maxLines = 1)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = libraryTab == 0,
                    onClick = { libraryTab = 0 },
                    label = { Text("Patterns A–D") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("arrange_lib_tab_patterns"),
                )
                FilterChip(
                    selected = libraryTab == 1,
                    onClick = { libraryTab = 1 },
                    label = { Text(if (isFr) "Boucles Pistes" else "Track Loops") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("arrange_lib_tab_tracks"),
                )
                FilterChip(
                    selected = libraryTab == 2,
                    onClick = { libraryTab = 2 },
                    label = { Text("Audio (${project.audioLoopClips.size})") },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("arrange_lib_tab_audio"),
                )
            }

            when (libraryTab) {
                0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PatternSlot.entries.forEach { slot ->
                            var chipOrigin by remember { mutableStateOf(Offset.Zero) }
                            val payload = remember(slot) { LibraryDragPayload.Pattern(slot) }
                            FilledTonalButton(
                                onClick = { onPlacePatternSlot(slot) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .onGloballyPositioned { chipOrigin = it.positionInRoot() }
                                    .pointerInput(payload) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { local -> onDragStart(payload, chipOrigin + local) },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                onDragMove(chipOrigin + change.position)
                                            },
                                            onDragEnd = { onDragEnd(Offset.Zero) },
                                            onDragCancel = { onDragEnd(Offset(-1f, -1f)) },
                                        )
                                    }
                                    .testTag("arrange_lib_pat_${slot.name.lowercase()}"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pattern ${slot.label}", maxLines = 1)
                            }
                        }
                    }
                }
                1 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        project.tracks.forEach { trk ->
                            var chipOrigin by remember { mutableStateOf(Offset.Zero) }
                            val payload = remember(trk.type) { LibraryDragPayload.TrackLoop(trk.type) }
                            FilledTonalButton(
                                onClick = { onPlaceTrackLoop(trk.type) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .onGloballyPositioned { chipOrigin = it.positionInRoot() }
                                    .pointerInput(payload) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { local -> onDragStart(payload, chipOrigin + local) },
                                            onDrag = { change, _ ->
                                                change.consume()
                                                onDragMove(chipOrigin + change.position)
                                            },
                                            onDragEnd = { onDragEnd(Offset.Zero) },
                                            onDragCancel = { onDragEnd(Offset(-1f, -1f)) },
                                        )
                                    }
                                    .testTag("arrange_lib_trk_${trk.type.name.lowercase()}"),
                            ) {
                                Text("+ ${trk.type.shortName}", maxLines = 1)
                            }
                        }
                    }
                }
                else -> {
                    if (project.audioLoopClips.isEmpty()) {
                        Text(
                            text = if (isFr) "Aucune prise audio. Importez un WAV/MP3 ci-dessus ou enregistrez une boucle dans Live."
                            else "No audio takes yet. Import WAV/MP3 above or record a loop in Live.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            project.audioLoopClips.forEachIndexed { idx, clip ->
                                var chipOrigin by remember { mutableStateOf(Offset.Zero) }
                                val payload = remember(clip.id) { LibraryDragPayload.AudioClip(clip.id, clip.label) }
                                FilledTonalButton(
                                    onClick = { onPlaceAudioClip(clip.id) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .onGloballyPositioned { chipOrigin = it.positionInRoot() }
                                        .pointerInput(payload) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { local -> onDragStart(payload, chipOrigin + local) },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    onDragMove(chipOrigin + change.position)
                                                },
                                                onDragEnd = { onDragEnd(Offset.Zero) },
                                                onDragCancel = { onDragEnd(Offset(-1f, -1f)) },
                                            )
                                        }
                                        .testTag("arrange_lib_clip_$idx"),
                                ) {
                                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("${clip.label} (${clip.bars}m)", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ArrangeBlockContextMenuDialog(
    block: ArrangeBlock,
    stepsPerBar: Int,
    snapMode: SnapMode,
    playheadBar: Int,
    onDismiss: () -> Unit,
    onOpenInStudio: () -> Unit,
    onMoveSteps: (Int) -> Unit,
    onResizeSteps: (Int) -> Unit,
    onSplitAtStep: (Int) -> Unit,
    onDuplicateLinked: () -> Unit,
    onDuplicateIndependent: () -> Unit,
    onUnlinkBlock: () -> Unit,
    onSetPatternSlot: (PatternSlot, Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onDelete: () -> Unit,
) {
    val lang = LocalAppLanguage.current
    val isFr = lang == AppLanguage.FR
    val stepInc = ArrangeGridSnap.snapIncrementSteps(stepsPerBar, snapMode)
    val startBar = (block.startStep / stepsPerBar) + 1
    val endBar = ((block.endStep + stepsPerBar - 1) / stepsPerBar).coerceAtLeast(startBar)
    val isLinked = block.linkedGroupId != null
    var applyPatternEverywhere by remember(block.id) { mutableStateOf(isLinked) }

    val splitCandidateStep = remember(block, playheadBar, stepsPerBar) {
        val phStep = playheadBar * stepsPerBar
        if (phStep > block.startStep && phStep < block.endStep) phStep
        else block.startStep + (block.lengthSteps / 2)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = block.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${block.kind.name} • Mes. $startBar–$endBar • " +
                        if (isLinked) (if (isFr) "Copie liée" else "Linked copy")
                        else (if (isFr) "Bloc indépendant" else "Independent"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = {
                        onOpenInStudio()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("arrange_blk_open_studio_btn"),
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isFr) "Ouvrir dans son studio" else "Open in source studio")
                }

                // Linked copies: apply everywhere vs here only
                if (block.kind == ArrangeBlockKind.PATTERN) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = applyPatternEverywhere,
                            onClick = { applyPatternEverywhere = true },
                            enabled = isLinked,
                            leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text(if (isFr) "Partout" else "Everywhere") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_scope_all"),
                        )
                        FilterChip(
                            selected = !applyPatternEverywhere,
                            onClick = { applyPatternEverywhere = false },
                            leadingIcon = { Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text(if (isFr) "Seulement ici" else "Here only") },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_scope_here"),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PatternSlot.entries.forEach { slot ->
                            FilterChip(
                                selected = block.sourcePatternSlot == slot,
                                onClick = {
                                    onSetPatternSlot(slot, applyPatternEverywhere)
                                    onDismiss()
                                },
                                label = { Text("Pat ${slot.label}") },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("arrange_blk_slot_${slot.name.lowercase()}"),
                            )
                        }
                    }
                }

                HorizontalDivider()

                // Move & Stretch row (snapped)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = { onMoveSteps((block.startStep - stepInc).coerceAtLeast(0)) },
                        enabled = block.startStep > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_move_left_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Déplacer gauche", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = { onMoveSteps(block.startStep + stepInc) },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_move_right_btn"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Déplacer droite", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = { onResizeSteps((block.lengthSteps - stepInc).coerceAtLeast(stepInc)) },
                        enabled = block.lengthSteps > stepInc,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_shrink_btn"),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Raccourcir", modifier = Modifier.size(16.dp))
                    }
                    OutlinedButton(
                        onClick = { onResizeSteps((block.lengthSteps + stepInc).coerceAtMost(2048)) },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_stretch_btn"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Étirer", modifier = Modifier.size(16.dp))
                    }
                }

                // Split & Duplicate actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onSplitAtStep(splitCandidateStep)
                            onDismiss()
                        },
                        enabled = block.lengthSteps > 1 && splitCandidateStep > block.startStep && splitCandidateStep < block.endStep,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_split_btn"),
                    ) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFr) "Couper" else "Split", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onDuplicateLinked()
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_dup_linked_btn"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFr) "Copier lié" else "Dup. Linked", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onDuplicateIndependent()
                            onDismiss()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_dup_unlinked_btn"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFr) "Copie unique" else "Unique copy", maxLines = 1)
                    }
                    if (isLinked) {
                        OutlinedButton(
                            onClick = {
                                onUnlinkBlock()
                                onDismiss()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_unlink_btn"),
                        ) {
                            Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isFr) "Seulement ici" else "Unlink", maxLines = 1)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            onToggleMute()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_mute_btn"),
                    ) {
                        Icon(
                            if (block.muted) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (block.muted) "Unmute" else "Mute", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("arrange_blk_delete_btn"),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isFr) "Supprimer" else "Delete", maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("arrange_blk_close_btn"),
            ) {
                Text(if (isFr) "Fermer" else "Close")
            }
        },
    )
}
