package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AutopilotStepStatus
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.ProjectSnapshot
import com.example.domain.model.TrackType
import com.example.domain.music.CompositionProposal
import com.example.ui.StudioUiState
import com.example.ui.components.AiStatusChip
import com.example.ui.components.SchemaAuditCard

@Composable
fun AiDirectorScreen(
    uiState: StudioUiState,
    snapshots: List<ProjectSnapshot>,
    onSelectMode: (IntelligenceMode) -> Unit,
    onPromptChange: (String) -> Unit,
    onLaunchAutopilot: (String?) -> Unit,
    onPauseAutopilot: () -> Unit,
    onResumeAutopilot: () -> Unit,
    onStopAutopilot: () -> Unit,
    onApplyDirective: (String, String) -> Unit,
    onKeepVersion: () -> Unit,
    onRestoreSnapshot: (ProjectSnapshot) -> Unit,
    onRandomnessChange: (Int) -> Unit,
    onSeedChange: (Long) -> Unit,
    onToggleLock: (String) -> Unit,
    onGenerateRandomTrack: (Long?) -> Unit,
    onRawJsonChange: (String) -> Unit,
    onValidateApplyJson: () -> Unit,
    onGenerateVariants: () -> Unit = {},
    onApplyProposal: (CompositionProposal) -> Unit = {},
    onFixKey: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var seedText by remember(uiState.randomConfig.seed) { mutableStateOf(uiState.randomConfig.seed.toString()) }
    var showSchemaInspector by remember { mutableStateOf(false) }

    val quickBriefs = listOf(
        "Deep House 124 F#m" to "Crée-moi un morceau Deep House hypnotique à 124 BPM, en F# minor, avec une basse profonde, des percussions organiques, des synthés analogiques et une progression mélodique évolutive.",
        "Synthwave 108 Am" to "Create a nostalgic Synthwave track at 108 BPM in A minor with warm analog pads, punchy retro drums, driving arpeggiator and cinematic drop.",
        "Afro House 122 Gm" to "Organic Afro House groove at 122 BPM in G minor with hypnotic percussion, warm sub bass, Rhodes chords and evolving flute melody.",
        "Ambient 76 C Maj" to "Wide atmospheric Ambient journey at 76 BPM in C major with lush tape pads, soft piano motif and subtle shimmer FX.",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Header + Mode Switcher
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("AI Music Director", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Orchestrates all 9 tracks via schema validation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AiStatusChip(status = uiState.aiStatus)
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    IntelligenceMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, IntelligenceMode.entries.size),
                            onClick = { onSelectMode(mode) },
                            selected = uiState.intelligenceMode == mode,
                            modifier = Modifier.testTag("mode_${mode.name.lowercase()}"),
                        ) {
                            Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Prompt Brief Box (shared across Autopilot & Copilot)
        if (uiState.intelligenceMode != IntelligenceMode.RANDOM_CREATIVE) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("Musical Brief", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = uiState.promptBrief,
                            onValueChange = onPromptChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("director_brief_input"),
                            minLines = 3,
                            maxLines = 5,
                            label = { Text("Describe genre, BPM, key, mood, instruments") },
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickBriefs.forEach { (label, fullPrompt) ->
                                FilterChip(
                                    selected = uiState.promptBrief == fullPrompt,
                                    onClick = { onPromptChange(fullPrompt) },
                                    label = { Text(label) },
                                )
                            }
                        }

                        if (uiState.intelligenceMode == IntelligenceMode.AUTOPILOT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (!uiState.autopilotRunning) {
                                    Button(
                                        onClick = { onLaunchAutopilot(null) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("autopilot_launch_button"),
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Create Complete Track")
                                    }
                                } else {
                                    Button(
                                        onClick = { if (uiState.autopilotPaused) onResumeAutopilot() else onPauseAutopilot() },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("autopilot_pause_resume_button"),
                                    ) {
                                        Icon(
                                            if (uiState.autopilotPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (uiState.autopilotPaused) "Resume AI" else "Pause AI")
                                    }
                                    OutlinedButton(
                                        onClick = onStopAutopilot,
                                        modifier = Modifier.testTag("autopilot_stop_button"),
                                    ) {
                                        Icon(Icons.Rounded.Stop, contentDescription = "Stop AI", modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Stop")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // V2.3.0 Harmonic Coherence + Multi-Variant Composition Proposals
        item {
            val report = uiState.harmonicReport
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Harmonic Coherence & Proposals", style = MaterialTheme.typography.titleMedium)
                            val scoreText = if (report != null) {
                                "${report.scorePercent}% in-key • ${report.outOfKeyNotes} out-of-scale note(s)"
                            } else {
                                "Key check ready"
                            }
                            Text(
                                scoreText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if ((report?.outOfKeyNotes ?: 0) == 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                            )
                        }
                        if ((report?.outOfKeyNotes ?: 0) > 0) {
                            OutlinedButton(
                                onClick = onFixKey,
                                modifier = Modifier.testTag("fix_key_button"),
                            ) { Text("Fix Key") }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${uiState.compositionProposals.size} playable variants (locked tracks preserved)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = onGenerateVariants,
                            modifier = Modifier.testTag("generate_variants_button"),
                        ) {
                            Text("New Variants")
                        }
                    }
                    if (uiState.compositionProposals.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            uiState.compositionProposals.forEach { proposal ->
                                Surface(
                                    modifier = Modifier.width(210.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            proposal.direction.label.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            proposal.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            proposal.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (proposal.lockedPreservedCount > 0) {
                                            Text(
                                                "Preserves ${proposal.lockedPreservedCount} locked track(s)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                        Button(
                                            onClick = { onApplyProposal(proposal) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("apply_proposal_${proposal.direction.name.lowercase()}"),
                                        ) {
                                            Text("Apply")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // MODE-SPECIFIC CONTENT
        when (uiState.intelligenceMode) {
            IntelligenceMode.COPILOT -> {
                item {
                    Text("Copilot Proposals", style = MaterialTheme.typography.titleLarge)
                }
                items(uiState.copilotSuggestions, key = { it.id }) { sug ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = sug.category.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(text = sug.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = sug.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(
                                onClick = { onApplyDirective(sug.actionKey, sug.title) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Text("Apply")
                            }
                        }
                    }
                }
            }

            IntelligenceMode.AUTOPILOT -> {
                // Steering Directives
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Live Steering Controls", style = MaterialTheme.typography.titleMedium)
                        val directives = listOf(
                            "MORE_CREATIVE" to "More Creative",
                            "MORE_MINIMAL" to "More Minimal",
                            "MORE_MELODIC" to "More Melodic",
                            "MORE_RHYTHMIC" to "More Rhythmic",
                            "RANDOM_ARRANGEMENT" to "Regenerate Section",
                            "RANDOM_CHORDS" to "Change Direction",
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            directives.forEach { (key, label) ->
                                OutlinedButton(
                                    onClick = { onApplyDirective(key, label) },
                                    modifier = Modifier.testTag("directive_${key.lowercase()}"),
                                ) {
                                    Text(label)
                                }
                            }
                            Button(
                                onClick = onKeepVersion,
                                modifier = Modifier.testTag("keep_version_button"),
                            ) {
                                Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Keep Version")
                            }
                        }
                    }
                }

                // 17-Step Workflow Progress
                item {
                    val doneCount = uiState.autopilotSteps.count { it.status == AutopilotStepStatus.DONE }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("17-Step Autopilot Pipeline", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "$doneCount / ${uiState.autopilotSteps.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (uiState.autopilotSteps.isEmpty()) 0f
                                    else doneCount.toFloat() / uiState.autopilotSteps.size
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                            )
                            uiState.autopilotSteps.forEach { step ->
                                val dotColor = when (step.status) {
                                    AutopilotStepStatus.DONE -> MaterialTheme.colorScheme.tertiary
                                    AutopilotStepStatus.RUNNING -> MaterialTheme.colorScheme.primary
                                    AutopilotStepStatus.PAUSED -> MaterialTheme.colorScheme.secondary
                                    AutopilotStepStatus.FAILED -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.outline
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(dotColor),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${step.index}. ${step.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (step.status == AutopilotStepStatus.RUNNING) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                        Text(
                                            text = if (step.detail.isNotBlank()) "${step.module} • ${step.detail}" else step.module,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    if (step.status == AutopilotStepStatus.DONE) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            IntelligenceMode.RANDOM_CREATIVE -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Creative Randomness", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${uiState.randomConfig.randomnessPercent}% • ${uiState.randomConfig.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Slider(
                                value = uiState.randomConfig.randomnessPercent.toFloat(),
                                onValueChange = { onRandomnessChange(it.toInt()) },
                                valueRange = 0f..100f,
                                steps = 3,
                                modifier = Modifier.testTag("randomness_slider"),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = seedText,
                                    onValueChange = { txt ->
                                        seedText = txt.filter { it.isDigit() }.take(10)
                                        seedText.toLongOrNull()?.let(onSeedChange)
                                    },
                                    label = { Text("Random Seed (reproducible)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onGenerateRandomTrack(seedText.toLongOrNull()) },
                                    modifier = Modifier.testTag("random_generate_seed_button"),
                                ) {
                                    Icon(Icons.Rounded.Casino, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Surprise Me")
                                }
                            }

                            Text("Lock Elements (preserve during regeneration)", style = MaterialTheme.typography.titleSmall)
                            val lockTargets = listOf("CHORDS", "MAIN_BASS", "SUB_BASS", "MAIN_MELODY", "DRUMS", "ARRANGEMENT")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                lockTargets.forEach { key ->
                                    val locked = key in uiState.randomConfig.lockedElements
                                    FilterChip(
                                        selected = locked,
                                        onClick = { onToggleLock(key) },
                                        leadingIcon = {
                                            Icon(
                                                if (locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        label = { Text(key.replace("_", " ")) },
                                    )
                                }
                            }

                            Text("Targeted Random Actions", style = MaterialTheme.typography.titleSmall)
                            val randomOps = listOf(
                                "RANDOM_MELODY" to "Random Melody",
                                "RANDOM_CHORDS" to "Random Chords",
                                "RANDOM_GROOVE" to "Random Groove",
                                "RANDOM_BASSLINE" to "Random Bass",
                                "RANDOM_PRESET" to "Random Preset",
                                "RANDOM_ARRANGEMENT" to "Random Arrange",
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                randomOps.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        pair.forEach { (opKey, label) ->
                                            OutlinedButton(
                                                onClick = { onApplyDirective(opKey, label) },
                                                modifier = Modifier.weight(1f),
                                            ) {
                                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

        // Schema Validation Engine Inspector (Security Gatekeeper)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showSchemaInspector = !showSchemaInspector },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Schema Validation Engine", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Zero-trust JSON gate before DSP execution",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        TextButton(onClick = { showSchemaInspector = !showSchemaInspector }) {
                            Text(if (showSchemaInspector) "Hide" else "Inspect")
                        }
                    }

                    uiState.lastValidationReport?.let { report ->
                        SchemaAuditCard(
                            report = report,
                            commandCount = uiState.compiledCommands.size,
                        )
                    }

                    if (showSchemaInspector) {
                        OutlinedTextField(
                            value = uiState.rawPlanJsonEditor,
                            onValueChange = onRawJsonChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .testTag("schema_json_editor"),
                            label = { Text("MusicProjectPlan JSON (editable, validated)") },
                            textStyle = MaterialTheme.typography.labelSmall,
                        )
                        Button(
                            onClick = onValidateApplyJson,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("validate_apply_json_button"),
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Validate & Execute Safe Commands")
                        }
                    }
                }
            }
        }

        // Snapshot History & Undo
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Version History & Undo (${snapshots.size})", style = MaterialTheme.typography.titleLarge)
            }
        }
        items(snapshots.take(8), key = { it.id }) { snap ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(snap.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${snap.sourceMode} • ${snap.project.bpm} BPM • ${snap.project.rootKey.displayName} ${snap.project.scale.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { onRestoreSnapshot(snap) }) {
                        Icon(Icons.Rounded.Restore, contentDescription = "Restore snapshot", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restore")
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
