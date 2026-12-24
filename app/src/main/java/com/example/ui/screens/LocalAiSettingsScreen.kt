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
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.PreferredAiProvider
import com.example.data.preferences.StudioPrefsState
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.LocalModelDownloadStatus
import com.example.domain.model.LocalModelRuntimeState
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import java.util.UUID

@Composable
fun LocalAiSettingsScreen(
    prefs: StudioPrefsState,
    models: List<LocalModelRuntimeState>,
    memoryTelemetry: DeviceMemoryTelemetry,
    memories: List<AiMemoryPreference>,
    customProviders: List<CustomAiProvider>,
    providerTestStatus: String?,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
    onRoutingModeChange: (AiRoutingMode) -> Unit,
    onProviderChange: (PreferredAiProvider) -> Unit,
    onLowRamChange: (Boolean) -> Unit,
    onAiMemoryToggle: (Boolean) -> Unit,
    onSaveCustomProvider: (CustomAiProvider, String?) -> Unit,
    onDeleteCustomProvider: (String) -> Unit,
    onToggleProviderEnabled: (CustomAiProvider, Boolean) -> Unit,
    onTestCustomProvider: (CustomAiProvider) -> Unit,
    onRunFailoverTest: () -> Unit,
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
    geminiDirectKeyConfigured: Boolean = false,
    geminiDirectModelId: String = "gemini-2.5-flash",
    geminiDiscoveredModels: List<String> = emptyList(),
    geminiTestStatus: String? = null,
    onSaveGeminiDirectKey: (String) -> Unit = {},
    onSelectGeminiModel: (String) -> Unit = {},
    onDiscoverGeminiModels: () -> Unit = {},
    onDiscoverProviderModels: (CustomAiProvider) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var geminiKeyDraft by remember { mutableStateOf("") }
    var memKey by remember { mutableStateOf("") }
    var memValue by remember { mutableStateOf("") }
    var showAddProviderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text("AI Providers & Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Hybrid AI Routing • Custom OpenAI-Compatible APIs (Keystore Encrypted) • Local LLMs ≤1 GB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Visual Theme Manager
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
                            ) { Text(mode.label) }
                        }
                    }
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
                                        .size(38.dp)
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

        // Hybrid AI Routing Mode (OFFLINE / ONLINE / HYBRID)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SyncAlt, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Hybrid AI Routing Mode", style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AiRoutingMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.routingMode == mode,
                                onClick = { onRoutingModeChange(mode) },
                                label = { Text(mode.label, maxLines = 1) },
                                modifier = Modifier.testTag("routing_${mode.name.lowercase()}"),
                            )
                        }
                    }
                    Text(prefs.routingMode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text("Single Active Model (RAM Guard)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "RAM: ${memoryTelemetry.availableRamMb} MB free / ${memoryTelemetry.totalRamMb} MB • LLM budget: ${memoryTelemetry.safeBudgetForLlmMb} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = prefs.lowRamMode, onCheckedChange = onLowRamChange)
                    }
                }
            }
        }

        // Direct Google Gemini REST API (No Firebase Required)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Google Gemini Direct API", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            if (geminiDirectKeyConfigured) "Key Saved" else "No Key",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (geminiDirectKeyConfigured) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "Connect directly to generativelanguage.googleapis.com with your own key (stored encrypted in Android Keystore, zero Firebase required). Free tiers may hit dynamic HTTP 429 limits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = geminiKeyDraft,
                        onValueChange = { geminiKeyDraft = it },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text("Paste Gemini API key (leave empty to clear)") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_direct_key_input"),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveGeminiDirectKey(geminiKeyDraft)
                                geminiKeyDraft = ""
                            },
                            modifier = Modifier.testTag("save_gemini_key_button"),
                        ) { Text("Save Key") }
                        OutlinedButton(
                            onClick = onDiscoverGeminiModels,
                            enabled = geminiDirectKeyConfigured,
                            modifier = Modifier.testTag("discover_gemini_models_button"),
                        ) { Text("Discover Models") }
                    }
                    Text("Active model: $geminiDirectModelId", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    geminiTestStatus?.let { st ->
                        Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (geminiDiscoveredModels.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            geminiDiscoveredModels.take(10).forEach { modelName ->
                                FilterChip(
                                    selected = geminiDirectModelId == modelName,
                                    onClick = { onSelectGeminiModel(modelName) },
                                    label = { Text(modelName, maxLines = 1) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Custom OpenAI-Compatible API Providers (Keystore AES-256-GCM Encrypted)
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
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Custom API Providers", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = { showAddProviderDialog = true },
                            modifier = Modifier.testTag("add_provider_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    Text(
                        "Connect OpenAI-compatible endpoints (OpenRouter, Groq, Ollama LAN, Together, custom). HTTPS enforced by default; cleartext http:// allowed ONLY for private LAN/localhost IPs. API keys are encrypted via Android Keystore (AES-256-GCM) and Test validates a structured MusicProjectPlan JSON response.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (customProviders.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onRunFailoverTest,
                            modifier = Modifier.testTag("test_failover_button"),
                        ) {
                            Text("Test Priority Failover Chain")
                        }
                    }
                    providerTestStatus?.let { st ->
                        Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (customProviders.isEmpty()) {
                        Text(
                            "No custom API providers configured yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        customProviders.forEach { p ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                "${p.name} ${if (p.isFallback) "(Fallback)" else "(P${p.priority})"}",
                                                style = MaterialTheme.typography.titleSmall,
                                            )
                                            Text(
                                                "${p.baseUrl}${p.endpoint} • ${p.modelId}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Switch(
                                            checked = p.enabled,
                                            onCheckedChange = { onToggleProviderEnabled(p, it) },
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (p.hasApiKeyStored) {
                                            Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                                            Text("Keystore Encrypted", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                        Text("• Status: ${p.lastTestStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = { onTestCustomProvider(p) }) {
                                            Text("Test")
                                        }
                                        OutlinedButton(onClick = { onDiscoverProviderModels(p) }) {
                                            Text("Models")
                                        }
                                        TextButton(onClick = { onDeleteCustomProvider(p.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    if (p.discoveredModels.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            p.discoveredModels.take(10).forEach { modelId ->
                                                FilterChip(
                                                    selected = p.modelId == modelId,
                                                    onClick = { onSaveCustomProvider(p.copy(modelId = modelId), null) },
                                                    label = { Text(modelId, maxLines = 1) },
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
        }

        // Honest Local LLM Runtime Notice
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Text(
                        "Honest Runtime Status: Local GGUF downloads, Resume, strict SHA-256 verification, and the 1 GB hard cap are operational. Official SHA-256 digests are NOT yet pinned in the catalog, and native C++ llama.cpp ARM64 inference is NOT bundled in this APK — activation is blocked honestly until both are present.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Local Small LLM Catalog
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Local AI Models Catalog", style = MaterialTheme.typography.titleLarge)
                    Text("Hard cap: 1 GB • Priority ≤900 MB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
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
                                "${spec.provider} • ${spec.quantization} • ${"%.1f".format(spec.sizeMb)} MB • ~${spec.estimatedRamMb} MB RAM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = modelState.integrityStatusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(spec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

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
                                Button(onClick = { onDownloadOrResume(spec.id) }, modifier = Modifier.testTag("download_${spec.id}")) {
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
                                OutlinedButton(onClick = { onCancelDownload(spec.id) }) { Text("Cancel") }
                            }
                            LocalModelDownloadStatus.INSTALLED -> {
                                Button(onClick = { onActivateModel(spec.id) }) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stage Active")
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
                                OutlinedButton(onClick = { onDeactivateModel(spec.id) }) { Text("Unstage") }
                                OutlinedButton(onClick = { onVerifyModel(spec.id) }) { Text("Verify") }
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

        // Local AI Memory Manager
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
                                Text("On-device only • Never uploaded", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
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

    if (showAddProviderDialog) {
        AddCustomProviderDialog(
            onDismiss = { showAddProviderDialog = false },
            onSave = { provider, apiKey ->
                onSaveCustomProvider(provider, apiKey)
                showAddProviderDialog = false
            },
        )
    }
}

@Composable
private fun AddCustomProviderDialog(
    onDismiss: () -> Unit,
    onSave: (CustomAiProvider, String?) -> Unit,
) {
    var name by remember { mutableStateOf("OpenRouter") }
    var baseUrl by remember { mutableStateOf("https://openrouter.ai/api") }
    var endpoint by remember { mutableStateOf("/v1/chat/completions") }
    var modelId by remember { mutableStateOf("meta-llama/llama-3.1-8b-instruct") }
    var apiKey by remember { mutableStateOf("") }
    var timeoutSec by remember { mutableIntStateOf(30) }
    var temperature by remember { mutableFloatStateOf(0.7f) }
    var priority by remember { mutableIntStateOf(1) }
    var isFallback by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add OpenAI-Compatible Provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Provider Name") }, singleLine = true)
                OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL (HTTPS, or HTTP for LAN)") }, singleLine = true)
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Endpoint") }, singleLine = true)
                OutlinedTextField(value = modelId, onValueChange = { modelId = it }, label = { Text("Model ID") }, singleLine = true)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key (Keystore encrypted)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Text("Priority: $priority • Timeout: ${timeoutSec}s • Temp: ${"%.1f".format(temperature)}", style = MaterialTheme.typography.labelSmall)
                Slider(value = temperature, onValueChange = { temperature = it }, valueRange = 0f..1.5f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Fallback Provider")
                    Switch(checked = isFallback, onCheckedChange = { isFallback = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank() && baseUrl.isNotBlank() && modelId.isNotBlank()) {
                    onSave(
                        CustomAiProvider(
                            id = "prov_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            baseUrl = baseUrl.trim(),
                            endpoint = endpoint.trim().ifBlank { "/v1/chat/completions" },
                            modelId = modelId.trim(),
                            timeoutSec = timeoutSec,
                            temperature = temperature,
                            enabled = true,
                            priority = priority,
                            isFallback = isFallback,
                            hasApiKeyStored = apiKey.isNotBlank(),
                        ),
                        apiKey.ifBlank { null },
                    )
                }
            }) { Text("Save Encrypted") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
