package com.example.ui.screens.workspace

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DrumPatternBank
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.MusicProject
import com.example.domain.model.PatternSlot
import com.example.domain.music.SequencerEngine

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun DrumSequencerV2Section(
    project: MusicProject,
    isPlaying: Boolean,
    currentStep: Int,
    activeChainSlot: PatternSlot,
    activeArrangementLabel: String?,
    peakLevel: Float,
    isClipping: Boolean,
    patternClipboardLabel: String?,
    onSetStepCount: (Int) -> Unit,
    onSelectPatternSlot: (PatternSlot) -> Unit,
    onApplyGroovePreset: (String) -> Unit,
    onToggleDrumStep: (DrumVoice, Int) -> Unit,
    onUpdateStepDetail: (DrumVoice, Int, DrumStepDetail) -> Unit,
    onApplyEuclidean: (DrumVoice, Int, Int) -> Unit,
    onReverseRow: (DrumVoice) -> Unit,
    onShiftRow: (DrumVoice, Int) -> Unit,
    onDuplicateFirstBar: (DrumVoice) -> Unit,
    onClearRow: (DrumVoice) -> Unit,
    onToggleRowMute: (DrumVoice) -> Unit,
    onToggleRowSolo: (DrumVoice) -> Unit,
    onToggleRowLock: (DrumVoice) -> Unit,
    onHumanizeBank: () -> Unit,
    onApplyFill: () -> Unit,
    onSaveDrumPreset: (String) -> Unit,
    onAuditionDrum: (DrumVoice) -> Unit,
    onUpdatePatternChain: (List<PatternSlot>) -> Unit,
    onSetPatternChainEnabled: (Boolean) -> Unit,
    onSetPatternChainRepeats: (Int) -> Unit,
    onSetArrangementMode: (Boolean) -> Unit,
    onSetMasterGain: (Float) -> Unit,
    onCopySlot: () -> Unit,
    onPasteSlot: () -> Unit,
) {
    val activeBank: DrumPatternBank = remember(project.patternBanks, project.activePatternSlot, project.sequencerStepCount) {
        project.patternBanks.firstOrNull { it.slot == project.activePatternSlot }
            ?: SequencerEngine.buildPresetBank("Deep House", project.activePatternSlot, project.sequencerStepCount)
    }
    var inspectedCell by remember { mutableStateOf<Pair<DrumVoice, Int>?>(null) }
    var selectedRowVoice by remember { mutableStateOf(DrumVoice.KICK) }
    var showEuclideanDialog by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var euclideanPulses by remember { mutableIntStateOf(5) }
    var euclideanRotation by remember { mutableIntStateOf(0) }
    var presetNameInput by remember { mutableStateOf("My ${project.genre} Groove") }
    var presetSearchQuery by remember { mutableStateOf("") }
    val filteredPresets = remember(presetSearchQuery) {
        if (presetSearchQuery.isBlank()) SequencerEngine.groovePresetNames
        else SequencerEngine.groovePresetNames.filter { it.contains(presetSearchQuery.trim(), ignoreCase = true) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Controls: 16/32/64 Steps + Pattern A/B/C/D + Actions
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Drum Sequencer (${activeBank.stepCount} Steps • 13 Voices)",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        "Bank ${project.activePatternSlot.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }

                // Step resolution selector
                val stepOptions = listOf(16, 32, 64)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    stepOptions.forEachIndexed { idx, count ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, stepOptions.size),
                            onClick = { onSetStepCount(count) },
                            selected = project.sequencerStepCount == count,
                            modifier = Modifier.testTag("seq_steps_$count"),
                        ) {
                            Text("$count st")
                        }
                    }
                }

                // Pattern A/B/C/D bank switcher + chain readout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PatternSlot.entries.forEach { slot ->
                        val isActiveChain = isPlaying && project.patternChainEnabled && activeChainSlot == slot
                        FilterChip(
                            selected = project.activePatternSlot == slot || isActiveChain,
                            onClick = { onSelectPatternSlot(slot) },
                            label = { Text(if (isActiveChain) "${slot.label}*" else slot.label) },
                            modifier = Modifier.testTag("pattern_slot_${slot.label.lowercase()}"),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (isPlaying && project.patternChainEnabled) "Playing: ${activeChainSlot.label}"
                        else "Chain: ${project.patternChain.joinToString("-") { it.label }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlaying && project.patternChainEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Chain & Arrangement execution toggles + Repeats
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = project.patternChainEnabled,
                        onClick = { onSetPatternChainEnabled(!project.patternChainEnabled) },
                        label = { Text("Chain Play") },
                        modifier = Modifier.testTag("seq_chain_toggle"),
                    )
                    FilterChip(
                        selected = project.arrangementPlaybackEnabled,
                        onClick = { onSetArrangementMode(!project.arrangementPlaybackEnabled) },
                        label = { Text(activeArrangementLabel ?: "Arrange Mode") },
                        modifier = Modifier.testTag("seq_arrangement_toggle"),
                    )
                    if (project.patternChainEnabled) {
                        Text("×${project.patternChainRepeats}", style = MaterialTheme.typography.labelMedium)
                        OutlinedButton(onClick = { onSetPatternChainRepeats(if (project.patternChainRepeats >= 4) 1 else project.patternChainRepeats + 1) }) {
                            Text("Repeats")
                        }
                    }
                }

                // Master Gain & Live Stereo Peak/Clipping Telemetry
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("Gain ${(project.masterGain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = project.masterGain,
                        onValueChange = onSetMasterGain,
                        valueRange = 0.2f..1.6f,
                        modifier = Modifier.weight(1f).testTag("seq_master_gain_slider"),
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isClipping) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = if (isClipping) "CLIP!" else "Pk ${(peakLevel * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isClipping) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Groove Presets Search & Chips
                OutlinedTextField(
                    value = presetSearchQuery,
                    onValueChange = { presetSearchQuery = it },
                    label = { Text("Search groove presets") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("groove_preset_search"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    filteredPresets.forEach { preset ->
                        FilterChip(
                            selected = false,
                            onClick = { onApplyGroovePreset(preset) },
                            label = { Text(preset) },
                            modifier = Modifier.testTag("groove_preset_${preset.lowercase().replace(" ", "_")}"),
                        )
                    }
                }

                // Bank Actions: Humanize, Fill, Copy/Paste Slot, Chain rotate, Save Kit
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = onHumanizeBank, modifier = Modifier.testTag("seq_humanize_btn")) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Humanize")
                    }
                    OutlinedButton(onClick = onApplyFill, modifier = Modifier.testTag("seq_fill_btn")) {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Fill")
                    }
                    OutlinedButton(onClick = onCopySlot, modifier = Modifier.testTag("seq_copy_slot_btn")) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy ${project.activePatternSlot.label}")
                    }
                    OutlinedButton(
                        onClick = onPasteSlot,
                        enabled = patternClipboardLabel != null,
                        modifier = Modifier.testTag("seq_paste_slot_btn"),
                    ) {
                        Text(if (patternClipboardLabel != null) "Paste" else "Paste")
                    }
                    OutlinedButton(
                        onClick = {
                            val rotated = project.patternChain.drop(1) + project.patternChain.firstOrNull().let { listOfNotNull(it) }
                            onUpdatePatternChain(rotated)
                        },
                    ) {
                        Text("Rotate Chain")
                    }
                    OutlinedButton(onClick = { showSavePresetDialog = true }) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save Kit")
                    }
                }
            }
        }

        // Selected Row Tools
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Row Tools: ${selectedRowVoice.label} (Tap step = toggle • Long-press step = Velocity / Prob / Ratchet / Flam / Pan)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = false,
                        onClick = { showEuclideanDialog = true },
                        label = { Text("Euclidean") },
                        modifier = Modifier.testTag("row_euclidean_btn"),
                    )
                    IconButton(onClick = { onShiftRow(selectedRowVoice, -1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Shift left")
                    }
                    IconButton(onClick = { onShiftRow(selectedRowVoice, 1) }) {
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Shift right")
                    }
                    IconButton(onClick = { onReverseRow(selectedRowVoice) }) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Reverse row")
                    }
                    IconButton(onClick = { onDuplicateFirstBar(selectedRowVoice) }) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate first bar")
                    }
                    IconButton(onClick = { onClearRow(selectedRowVoice) }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear row")
                    }
                }
            }
        }

        // 13-Voice Step Matrix
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .padding(12.dp)
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeBank.rows.forEach { row ->
                    val isSelectedRow = row.voice == selectedRowVoice
                    val details = row.normalizedDetails(activeBank.stepCount)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        // Voice audition & selection label
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .width(84.dp)
                                .clickable {
                                    selectedRowVoice = row.voice
                                    onAuditionDrum(row.voice)
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelectedRow) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = row.voice.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isSelectedRow) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            )
                        }

                        // M / S / L controls
                        IconButton(onClick = { onToggleRowMute(row.voice) }) {
                            Icon(
                                if (row.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Mute ${row.voice.label}",
                                tint = if (row.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(onClick = { onToggleRowSolo(row.voice) }) {
                            Text(
                                "S",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (row.solo) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onToggleRowLock(row.voice) }) {
                            Icon(
                                if (row.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Lock ${row.voice.label}",
                                tint = if (row.locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }

                        // Steps 0..stepCount-1
                        details.forEachIndexed { stepIdx, detail ->
                            val isPlayhead = isPlaying && (currentStep % activeBank.stepCount) == stepIdx
                            val isBarBoundary = stepIdx % 16 == 0 && stepIdx > 0
                            if (isBarBoundary) Spacer(Modifier.width(6.dp))
                            val bg = when {
                                detail.active && isPlayhead -> MaterialTheme.colorScheme.secondary
                                detail.active -> MaterialTheme.colorScheme.primary.copy(alpha = (0.45f + detail.velocity * 0.55f).coerceIn(0.45f, 1f))
                                stepIdx % 4 == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                                else -> MaterialTheme.colorScheme.surfaceContainerLowest
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(bg)
                                    .border(
                                        width = if (isPlayhead) 2.dp else 1.dp,
                                        color = if (isPlayhead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(7.dp),
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            selectedRowVoice = row.voice
                                            onToggleDrumStep(row.voice, stepIdx)
                                        },
                                        onLongClick = {
                                            selectedRowVoice = row.voice
                                            inspectedCell = row.voice to stepIdx
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    detail.active && detail.ratchet > 1 -> Text(
                                        "×${detail.ratchet}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    detail.active && detail.flam -> Text(
                                        "F",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    detail.active && detail.probability < 100 -> Text(
                                        "${detail.probability}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    detail.active && kotlin.math.abs(detail.pan) > 0.25f -> Text(
                                        if (detail.pan < 0f) "L" else "R",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    detail.active && detail.microTimingMs != 0 -> Text(
                                        if (detail.microTimingMs > 0) ">" else "<",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    !detail.active && stepIdx % 4 == 0 -> Text(
                                        "${stepIdx / 4 + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Per-Step Inspector Dialog (Velocity, Probability, Ratchet, Flam, Accent, Micro-timing, Pan)
    inspectedCell?.let { (voice, stepIdx) ->
        val row = activeBank.rows.firstOrNull { it.voice == voice }
        val current = row?.detailAt(stepIdx) ?: DrumStepDetail()
        var active by remember(voice, stepIdx) { mutableStateOf(current.active) }
        var velocity by remember(voice, stepIdx) { mutableStateOf(current.velocity) }
        var probability by remember(voice, stepIdx) { mutableIntStateOf(current.probability) }
        var ratchet by remember(voice, stepIdx) { mutableIntStateOf(current.ratchet) }
        var flam by remember(voice, stepIdx) { mutableStateOf(current.flam) }
        var accent by remember(voice, stepIdx) { mutableStateOf(current.accent) }
        var microMs by remember(voice, stepIdx) { mutableIntStateOf(current.microTimingMs) }
        var pan by remember(voice, stepIdx) { mutableStateOf(current.pan) }

        AlertDialog(
            onDismissRequest = { inspectedCell = null },
            title = { Text("${voice.label} • Step ${stepIdx + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Step Active")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    Text("Velocity: ${(velocity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = velocity, onValueChange = { velocity = it }, valueRange = 0.1f..1f)
                    Text("Probability: $probability%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = probability.toFloat(), onValueChange = { probability = it.toInt() }, valueRange = 10f..100f)
                    Text("Ratchet Repeats: ×$ratchet", style = MaterialTheme.typography.labelMedium)
                    Slider(value = ratchet.toFloat(), onValueChange = { ratchet = it.toInt() }, valueRange = 1f..4f, steps = 2)
                    Text("Micro-Timing Offset: ${microMs} ms", style = MaterialTheme.typography.labelMedium)
                    Slider(value = microMs.toFloat(), onValueChange = { microMs = it.toInt() }, valueRange = -25f..25f)
                    Text("Stereo Pan: ${"%.2f".format(pan)}", style = MaterialTheme.typography.labelMedium)
                    Slider(value = pan, onValueChange = { pan = it }, valueRange = -1f..1f)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        FilterChip(selected = flam, onClick = { flam = !flam }, label = { Text("Flam") })
                        FilterChip(selected = accent, onClick = { accent = !accent }, label = { Text("Accent") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateStepDetail(
                        voice,
                        stepIdx,
                        DrumStepDetail(
                            active = active,
                            velocity = velocity,
                            probability = probability,
                            ratchet = ratchet,
                            flam = flam,
                            accent = accent,
                            microTimingMs = microMs,
                            pan = pan,
                        ),
                    )
                    inspectedCell = null
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { inspectedCell = null }) { Text("Cancel") }
            },
        )
    }

    // Euclidean Rhythm Dialog
    if (showEuclideanDialog) {
        AlertDialog(
            onDismissRequest = { showEuclideanDialog = false },
            title = { Text("Euclidean Rhythm • ${selectedRowVoice.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pulses: $euclideanPulses / ${activeBank.stepCount} steps")
                    Slider(
                        value = euclideanPulses.toFloat(),
                        onValueChange = { euclideanPulses = it.toInt() },
                        valueRange = 1f..activeBank.stepCount.toFloat(),
                    )
                    Text("Rotation: $euclideanRotation")
                    Slider(
                        value = euclideanRotation.toFloat(),
                        onValueChange = { euclideanRotation = it.toInt() },
                        valueRange = 0f..15f,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onApplyEuclidean(selectedRowVoice, euclideanPulses, euclideanRotation)
                    showEuclideanDialog = false
                }) { Text("Generate") }
            },
            dismissButton = {
                TextButton(onClick = { showEuclideanDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Save Drum Preset Dialog
    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save Custom Drum Kit") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveDrumPreset(presetNameInput)
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") }
            },
        )
    }
}
