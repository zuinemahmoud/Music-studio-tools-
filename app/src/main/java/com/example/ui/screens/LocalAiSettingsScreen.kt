package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.data.preferences.PreferredAiProvider
import com.example.data.preferences.StudioPrefsState
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.LocalModelDownloadStatus
import com.example.domain.model.LocalModelRuntimeState
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode

@Composable
fun LocalAiSettingsScreen(
    prefs: StudioPrefsState,
    models: List<LocalModelRuntimeState>,
    memoryTelemetry: DeviceMemoryTelemetry,
    memories: List<AiMemoryPreference>,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
    onProviderChange: (PreferredAiProvider) -> Unit,
    onLowRamChange: (Boolean) -> Unit,
    onAiMemoryToggle: (Boolean) -> Unit,
    onDownloadOrResume: (String) -> Unit,
    onPauseDownload: (String) -> Unit,
    onCancelDownload: (String) -> Unit,
    onVerifyModel: (String) -> Unit,
    onActivateModel: (String) -> Unit,
    onDeactivateModel: (String) -> Unit,
    onDeleteModel: (String) -> Unit,
    onAddMemory: (String, String, String) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearMemories: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var memKey by remember { mutableStateOf("") }
    var memValue by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("Settings & Local AI", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Theme Manager • Small LLM Downloads (≤1 GB) • On-Device Memory",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Theme Manager (Light / Dark / System + 4 Accents)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Visual Theme Manager", style = MaterialTheme.typography.titleMedium)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                onClick = { onThemeModeChange(mode) },
                                selected = prefs.themeMode == mode,
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}"),
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                    Text("Studio Accent Palette", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AccentPalette.entries.forEach { accent ->
                            val selected = prefs.accentPalette == accent
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clickable { onAccentChange(accent) }
                                    .padding(4.dp)
                                    .testTag("accent_${accent.name.lowercase()}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(accent.previewColor)
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape,
                                        ),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(accent.label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // AI Provider Routing & RAM Telemetry
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("AI Engine & RAM Telemetry", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PreferredAiProvider.entries.forEach { provider ->
                            FilterChip(
                                selected = prefs.preferredProvider == provider,
                                onClick = { onProviderChange(provider) },
                                label = { Text(provider.label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Single Active Model (4 GB RAM Guard)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "RAM: ${memoryTelemetry.availableRamMb} MB free / ${memoryTelemetry.totalRamMb} MB total • Safe LLM budget: ${memoryTelemetry.safeBudgetForLlmMb} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = prefs.lowRamMode, onCheckedChange = onLowRamChange)
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                            Text(
                                "Local downloads, Resume, SHA-256 verification, and 1 GB hard cap are fully live. Native C++ llama.cpp tensor inference is not yet bundled in this APK — active local models currently run alongside the deterministic music planner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Local Small LLM Catalog (<= 900 MB priority, 1 GB hard cap)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Local AI Models Catalog", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Hard cap: 1,000,000,000 bytes (1 GB) • Priority target: ≤900 MB • Zero arbitrary code execution",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        items(models, key = { it.spec.id }) { modelState ->
            val spec = modelState.spec
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    width = if (modelState.status == LocalModelDownloadStatus.ACTIVE) 2.dp else 1.dp,
                    color = if (modelState.status == LocalModelDownloadStatus.ACTIVE) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(spec.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${spec.provider} • v${spec.version} • ${spec.quantization} • ${spec.recommendedRole.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = modelState.deviceCompatibility,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Text(
                        spec.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Text(
                        "Size: ${"%.1f".format(spec.sizeMb)} MB (${spec.sizeBytes} B) • Est RAM: ~${spec.estimatedRamMb} MB • License: ${spec.license} • Langs: ${spec.supportedLanguages.joinToString("/")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Source: ${spec.officialSource}\nSHA-256: ${spec.expectedSha256.take(24)}...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    if (modelState.status == LocalModelDownloadStatus.DOWNLOADING ||
                        modelState.status == LocalModelDownloadStatus.PAUSED ||
                        modelState.status == LocalModelDownloadStatus.VERIFYING
                    ) {
                        LinearProgressIndicator(
                            progress = { modelState.progressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp)),
                        )
                        val speedKb = modelState.speedBytesPerSec / 1024
                        Text(
                            text = when (modelState.status) {
                                LocalModelDownloadStatus.VERIFYING -> "Verifying SHA-256 integrity..."
                                LocalModelDownloadStatus.PAUSED -> "Paused at ${modelState.downloadedBytes / 1_000_000} MB / ${"%.0f".format(spec.sizeMb)} MB"
                                else -> "Downloading ${modelState.downloadedBytes / 1_000_000} MB / ${"%.0f".format(spec.sizeMb)} MB ($speedKb KB/s)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    modelState.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (modelState.status) {
                            LocalModelDownloadStatus.NOT_DOWNLOADED,
                            LocalModelDownloadStatus.ERROR,
                            -> {
                                Button(
                                    onClick = { onDownloadOrResume(spec.id) },
                                    modifier = Modifier.testTag("download_${spec.id}"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Download")
                                }
                            }
                            LocalModelDownloadStatus.DOWNLOADING -> {
                                OutlinedButton(onClick = { onPauseDownload(spec.id) }) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Pause")
                                }
                                OutlinedButton(onClick = { onCancelDownload(spec.id) }) {
                                    Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel")
                                }
                            }
                            LocalModelDownloadStatus.PAUSED -> {
                                Button(onClick = { onDownloadOrResume(spec.id) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Resume")
                                }
                                OutlinedButton(onClick = { onCancelDownload(spec.id) }) {
                                    Text("Cancel")
                                }
                            }
                            LocalModelDownloadStatus.INSTALLED -> {
                                Button(onClick = { onActivateModel(spec.id) }) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Activate")
                                }
                                OutlinedButton(onClick = { onVerifyModel(spec.id) }) {
                                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Verify SHA-256")
                                }
                                TextButton(onClick = { onDeleteModel(spec.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            LocalModelDownloadStatus.ACTIVE -> {
                                OutlinedButton(onClick = { onDeactivateModel(spec.id) }) {
                                    Text("Unload")
                                }
                                OutlinedButton(onClick = { onVerifyModel(spec.id) }) {
                                    Text("Verify")
                                }
                                TextButton(onClick = { onDeleteModel(spec.id) }) {
                                    Text("Delete", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        // Local AI Memory Manager (Strictly On-Device)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                            Column {
                                Text("Local AI Memory", style = MaterialTheme.typography.titleMedium)
                                Text("Stored on-device only • Never uploaded", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        Switch(checked = prefs.aiMemoryEnabled, onCheckedChange = onAiMemoryToggle)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = memKey,
                            onValueChange = { memKey = it },
                            label = { Text("Preference") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = memValue,
                            onValueChange = { memValue = it },
                            label = { Text("Value") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                onAddMemory("Style", memKey, memValue)
                                memKey = ""
                                memValue = ""
                            },
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add preference")
                        }
                    }

                    memories.forEach { mem ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${mem.key}: ${mem.value}", style = MaterialTheme.typography.bodyMedium)
                                Text(mem.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onDeleteMemory(mem.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preference")
                            }
                        }
                    }

                    if (memories.isNotEmpty()) {
                        TextButton(onClick = onClearMemories) {
                            Text("Clear All Local Memory", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
