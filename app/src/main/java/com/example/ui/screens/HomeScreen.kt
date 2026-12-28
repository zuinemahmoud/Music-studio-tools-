package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiActivityEntry
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.LocalModelDownloadStatus
import com.example.domain.model.LocalModelRuntimeState
import com.example.domain.model.MusicProject
import com.example.ui.StudioUiState
import com.example.ui.components.AiStatusChip
import com.example.ui.components.CompactTransportBar
import com.example.ui.theme.AccentPalette

@Composable
fun HomeScreen(
    uiState: StudioUiState,
    projects: List<MusicProject>,
    localModels: List<LocalModelRuntimeState>,
    memoryTelemetry: DeviceMemoryTelemetry,
    activities: List<AiActivityEntry>,
    isPlaying: Boolean,
    currentStep: Int,
    waveform: FloatArray,
    onTogglePlay: () -> Unit,
    onCreateWithAi: () -> Unit,
    onGenerateRandomly: () -> Unit,
    onContinueProject: () -> Unit,
    onOpenProject: (MusicProject) -> Unit,
    onOpenLocalAiManager: () -> Unit,
    onOpenQuickHub: () -> Unit = {},
    onOpenSmartPopup: () -> Unit = {},
    onOpenThemePicker: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    quickActionsOrder: List<String> = emptyList(),
    onQuickAction: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val activeModel = localModels.firstOrNull { it.status == LocalModelDownloadStatus.ACTIVE }
    val installedCount = localModels.count {
        it.status == LocalModelDownloadStatus.INSTALLED || it.status == LocalModelDownloadStatus.ACTIVE
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Editorial Hero Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(192.dp)
                    .clip(RoundedCornerShape(22.dp)),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero),
                    contentDescription = "Melody Lab Studio console",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color(0xF0080B10),
                                    Color(0xBD080B10),
                                    Color(0x45080B10),
                                )
                            )
                        ),
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    AiStatusChip(status = uiState.aiStatus)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "AI CREATION STUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Melody Lab Studio",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White,
                        )
                        Text(
                            text = "Autonomous AI Music Director • Local LLM + real-time DSP",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f),
                        )
                    }
                }
            }
        }

        // Compact Live Transport & Oscilloscope
        item {
            CompactTransportBar(
                project = uiState.currentProject,
                isPlaying = isPlaying,
                currentStep = currentStep,
                waveform = waveform,
                onTogglePlay = onTogglePlay,
            )
        }

        // One-Tap Quick Actions & Pop-Up Strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onOpenSmartPopup,
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Popup IA") },
                    modifier = Modifier.testTag("home_open_smart_popup"),
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenQuickHub,
                    leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Accès Rapide") },
                    modifier = Modifier.testTag("home_open_quick_hub"),
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenThemePicker,
                    leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Thèmes (${AccentPalette.entries.size})") },
                    modifier = Modifier.testTag("home_open_themes"),
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenWiki,
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Wiki & Chat IA") },
                    modifier = Modifier.testTag("home_open_wiki"),
                )
                val catalogLabels = mapOf(
                    "BALANCE_MIX" to "Équilibrer",
                    "MASTER_CLUB" to "Master Club",
                    "INCREASE_ENERGY" to "+ Énergie",
                    "ADAPT_DURATION_120" to "Durée 2m",
                    "MORE_MELODIC" to "+ Mélodique",
                    "MORE_RHYTHMIC" to "+ Rythmique",
                )
                val orderedKeys = quickActionsOrder.filter { it in catalogLabels }
                    .ifEmpty { listOf("BALANCE_MIX", "MASTER_CLUB", "INCREASE_ENERGY", "ADAPT_DURATION_120") }
                orderedKeys.forEach { key ->
                    val label = catalogLabels[key] ?: key
                    FilterChip(
                        selected = false,
                        onClick = { onQuickAction(key, label) },
                        label = { Text(label) },
                    )
                }
                FilterChip(
                    selected = false,
                    onClick = onOpenHelp,
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Guide") },
                    modifier = Modifier.testTag("home_open_help"),
                )
            }
        }

        // Three Primary Studio Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Launch Workflow",
                    style = MaterialTheme.typography.titleLarge,
                )
                ActionHeroCard(
                    title = "Create With AI",
                    subtitle = "Describe a track brief & launch 17-step Autopilot",
                    icon = Icons.Rounded.AutoAwesome,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    tag = "home_create_with_ai",
                    onClick = onCreateWithAi,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ActionCompactCard(
                        title = "Generate Randomly",
                        subtitle = "Seeded smart groove",
                        icon = Icons.Rounded.Casino,
                        tag = "home_generate_random",
                        onClick = onGenerateRandomly,
                        modifier = Modifier.weight(1f),
                    )
                    ActionCompactCard(
                        title = "Continue Project",
                        subtitle = "${uiState.currentProject.tracks.size} editable tracks",
                        icon = Icons.Rounded.GraphicEq,
                        tag = "home_continue_project",
                        onClick = onContinueProject,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Local AI Manager Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenLocalAiManager)
                    .testTag("home_local_ai_manager_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_local_ai_core),
                        contentDescription = "Local AI processor core",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "LOCAL AI MANAGER",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = activeModel?.spec?.name ?: "No LLM Loaded (Offline Rules Active)",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (activeModel != null) {
                                "${"%.0f".format(activeModel.spec.sizeMb)} MB • ~${activeModel.measuredRamMb ?: activeModel.spec.estimatedRamMb} MB RAM • $installedCount installed"
                            } else {
                                "Cap: ≤900 MB target (1 GB max) • ${memoryTelemetry.availableRamMb} MB RAM free"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Manage local AI models",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Live AI Activity Feed (tied to real pipeline operations)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = "AI Activity", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "LIVE TELEMETRY",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    if (activities.isEmpty()) {
                        Text(
                            text = "No AI operations recorded yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp),
                        )
                    } else {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            activities.take(5).forEach { act ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(
                                                if (act.isWarning) MaterialTheme.colorScheme.error
                                                else MaterialTheme.colorScheme.primary
                                            ),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = act.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${act.role.title} • ${act.detail}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects
        if (projects.isNotEmpty()) {
            item {
                Text(text = "Recent Studio Sessions", style = MaterialTheme.typography.titleLarge)
            }
            items(projects.take(4), key = { it.id }) { proj ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onOpenProject(proj)
                            onContinueProject()
                        },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircle,
                            contentDescription = "Open project",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = proj.title,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${proj.genre} • ${proj.bpm} BPM • ${proj.rootKey.displayName} ${proj.scale.displayName} • v${proj.versionNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun ActionHeroCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = contentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = title, tint = contentColor)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = contentColor)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = contentColor.copy(alpha = 0.85f))
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = contentColor,
            )
        }
    }
}

@Composable
private fun ActionCompactCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
