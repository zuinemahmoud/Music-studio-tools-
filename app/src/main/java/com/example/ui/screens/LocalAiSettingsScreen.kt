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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Router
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.PreferredAiProvider
import com.example.data.preferences.StudioPrefsState
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.domain.ai.CustomApiProviderService
import com.example.domain.ai.DiscoveredLocalServer
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.FreeProviderTemplate
import com.example.domain.model.LocalModelDownloadStatus
import com.example.domain.model.LocalModelRuntimeState
import com.example.ui.components.ThemeModeAndAccentCompactPicker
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
    onAppLanguageChange: (AppLanguage) -> Unit = {},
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
    geminiFreeModels: List<String> = emptyList(),
    geminiTestStatus: String? = null,
    onSaveGeminiDirectKey: (String) -> Unit = {},
    onSelectGeminiModel: (String) -> Unit = {},
    onDiscoverGeminiModels: () -> Unit = {},
    onDiscoverProviderModels: (CustomAiProvider) -> Unit = {},
    onSelectBestFreeModel: (CustomAiProvider) -> Unit = {},
    onAddProviderFromTemplate: (FreeProviderTemplate, String?) -> Unit = { _, _ -> },
    // Phase 3/6/7 extensions
    discoveredLocalServers: List<DiscoveredLocalServer> = emptyList(),
    localScanInProgress: Boolean = false,
    onScanLocalServers: (String?) -> Unit = {},
    onConnectLocalServer: (DiscoveredLocalServer) -> Unit = {},
    onToggleBidirectionalFallback: (Boolean) -> Unit = {},
    onTextScaleChange: (Float) -> Unit = {},
    onEconomyModeChange: (Boolean) -> Unit = {},
    onExportPortableProfileJson: () -> String = { "{}" },
    onImportPortableProfileJson: (String) -> Unit = {},
    errorLogsCount: Int = 0,
    onOpenAbout: () -> Unit = {},
    onOpenWiki: () -> Unit = {},
    onNotify: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var geminiKeyDraft by remember { mutableStateOf("") }
    var memKey by remember { mutableStateOf("") }
    var memValue by remember { mutableStateOf("") }
    var customLanHost by remember { mutableStateOf("") }
    var showAddProviderDialog by remember { mutableStateOf(false) }
    var editingProvider by remember { mutableStateOf<CustomAiProvider?>(null) }
    var selectedTemplateForDialog by remember { mutableStateOf<FreeProviderTemplate?>(null) }
    var freeModelsOnlyFilter by remember { mutableStateOf(true) }
    var geminiFreeOnlyFilter by remember { mutableStateOf(true) }

    val exportProfileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = onExportPortableProfileJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onNotify("Profil portable MFTH Studio exporté.")
            }.onFailure { err ->
                onNotify("Échec export profil : ${err.localizedMessage}")
            }
        }
    }
    val importProfileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }.onSuccess { raw ->
                if (raw.isNotBlank()) onImportPortableProfileJson(raw)
            }.onFailure { err ->
                onNotify("Impossible de lire le profil : ${err.localizedMessage}")
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            val settingsLang = LocalAppLanguage.current
            Column {
                Text(StudioStrings.settingsTitle(settingsLang), style = MaterialTheme.typography.headlineMedium)
                Text(
                    StudioStrings.settingsSubtitle(settingsLang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Interface Language Selector (FR / EN)
        item {
            val currentLang = LocalAppLanguage.current
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(StudioStrings.languageTitle(currentLang), style = MaterialTheme.typography.titleMedium)
                    Text(
                        StudioStrings.languageSubtitle(currentLang),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AppLanguage.entries.forEachIndexed { idx, lang ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(idx, AppLanguage.entries.size),
                                onClick = { onAppLanguageChange(lang) },
                                selected = prefs.appLanguage == lang,
                                modifier = Modifier.testTag("lang_select_${lang.code}"),
                            ) {
                                Text(lang.label, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Visual Theme Manager (System / Dark / AMOLED / Light + 8 Curated Palettes)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Thèmes & Apparence (${AccentPalette.entries.size} palettes)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "${prefs.themeMode.label} • ${prefs.accentPalette.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    ThemeModeAndAccentCompactPicker(
                        themeMode = prefs.themeMode,
                        accentPalette = prefs.accentPalette,
                        onThemeModeChange = onThemeModeChange,
                        onAccentChange = onAccentChange,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.FormatSize, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("Taille texte (${"%.2f".format(prefs.textScale)}x)", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(0.9f to "Compact", 1.0f to "Standard", 1.15f to "Confort", 1.3f to "Grand").forEach { (scale, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(prefs.textScale - scale) < 0.04f,
                                onClick = { onTextScaleChange(scale) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("text_scale_${label.lowercase()}"),
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.BatterySaver, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Mode Économie (Batterie & RAM)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Réduit la fréquence de rafraîchissement oscilloscope DSP sans altérer le rendu audio.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Switch(checked = prefs.economyMode, onCheckedChange = onEconomyModeChange)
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
                            Text("Bascule Auto Mode A ↔ Mode B (Fallback)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Bascule automatiquement vers l'autre moteur (Cloud ↔ Local/Offline) en cas de panne ou timeout.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(checked = prefs.autoFallbackLocalToCloud, onCheckedChange = onToggleBidirectionalFallback)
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
                        val effectiveGeminiFree = geminiFreeModels.ifEmpty {
                            geminiDiscoveredModels.filter {
                                CustomApiProviderService.isLikelyFreeModel(it, "https://generativelanguage.googleapis.com")
                            }
                        }
                        val shownGemini = if (geminiFreeOnlyFilter && effectiveGeminiFree.isNotEmpty()) {
                            effectiveGeminiFree
                        } else geminiDiscoveredModels
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = geminiFreeOnlyFilter,
                                onClick = { geminiFreeOnlyFilter = !geminiFreeOnlyFilter },
                                label = { Text("Gratuits (${effectiveGeminiFree.size}/${geminiDiscoveredModels.size})") },
                                modifier = Modifier.testTag("gemini_free_filter_chip"),
                            )
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            shownGemini.take(15).forEach { modelName ->
                                val isFree = modelName in effectiveGeminiFree
                                FilterChip(
                                    selected = geminiDirectModelId == modelName,
                                    onClick = { onSelectGeminiModel(modelName) },
                                    label = { Text(if (isFree) "FREE • $modelName" else modelName, maxLines = 1) },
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
                            Text("Custom API & Modèles Gratuits", style = MaterialTheme.typography.titleMedium)
                        }
                        Button(
                            onClick = {
                                editingProvider = null
                                selectedTemplateForDialog = null
                                showAddProviderDialog = true
                            },
                            modifier = Modifier.testTag("add_provider_button"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    Text(
                        "Connectez n'importe quel endpoint OpenAI-compatible (OpenRouter :free, Groq, Mistral, HuggingFace, Ollama LAN 0€) avec découverte auto, filtre modèles gratuits et chaîne de fallback. Clés chiffrées Android Keystore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    // Quick 1-Tap Free Provider Templates
                    Text("Modèles & APIs Gratuits (Accès Rapide)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CustomApiProviderService.freeProviderTemplates.forEach { tpl ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    if (!tpl.requiresKey) {
                                        onAddProviderFromTemplate(tpl, null)
                                    } else {
                                        editingProvider = null
                                        selectedTemplateForDialog = tpl
                                        showAddProviderDialog = true
                                    }
                                },
                                label = { Text(tpl.name, maxLines = 1) },
                                modifier = Modifier.testTag("tpl_${tpl.id}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = freeModelsOnlyFilter,
                            onClick = { freeModelsOnlyFilter = !freeModelsOnlyFilter },
                            label = {
                                Text(if (freeModelsOnlyFilter) "Filtre: Gratuits uniquement" else "Filtre: Tous les modèles")
                            },
                            modifier = Modifier.testTag("custom_free_models_filter"),
                        )
                        if (customProviders.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onRunFailoverTest,
                                modifier = Modifier.testTag("test_failover_button"),
                            ) {
                                Text("Tester Fallback")
                            }
                        }
                    }

                    providerTestStatus?.let { st ->
                        Text(st, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (customProviders.isEmpty()) {
                        Text(
                            "Aucun fournisseur configuré. Choisissez un modèle gratuit ci-dessus (OpenRouter :free, Groq, Ollama LAN) ou appuyez sur Add.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        customProviders.sortedWith(compareBy({ it.isFallback }, { it.priority })).forEach { p ->
                            val freePool = p.freeModels.ifEmpty {
                                p.discoveredModels.filter { CustomApiProviderService.isLikelyFreeModel(it, p.baseUrl) }
                            }
                            val modelsToShow = if (freeModelsOnlyFilter && freePool.isNotEmpty()) freePool else p.discoveredModels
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
                                                "${p.name} • ${if (p.isFallback) "Fallback P${p.priority}" else "Principal P${p.priority}"}",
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
                                            Text("Keystore", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                        val isCurFree = p.modelId in freePool || CustomApiProviderService.isLikelyFreeModel(p.modelId, p.baseUrl)
                                        if (isCurFree) {
                                            Text("• GRATUIT", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                                        }
                                        Text("• ${p.lastTestStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(onClick = { onTestCustomProvider(p) }) {
                                            Text("Test")
                                        }
                                        OutlinedButton(onClick = { onDiscoverProviderModels(p) }) {
                                            Text("Découvrir")
                                        }
                                        if (freePool.isNotEmpty()) {
                                            OutlinedButton(onClick = { onSelectBestFreeModel(p) }) {
                                                Text("Gratuit (${freePool.size})")
                                            }
                                        }
                                        TextButton(onClick = {
                                            editingProvider = p
                                            selectedTemplateForDialog = null
                                            showAddProviderDialog = true
                                        }) {
                                            Text("Modifier")
                                        }
                                        TextButton(onClick = { onDeleteCustomProvider(p.id) }) {
                                            Text("Suppr", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    if (p.discoveredModels.isNotEmpty()) {
                                        Text(
                                            text = if (freeModelsOnlyFilter) {
                                                if (freePool.isNotEmpty()) "Modèles gratuits détectés (${freePool.size}/${p.discoveredModels.size}) :"
                                                else "Aucun modèle marqué gratuit trouvé (${p.discoveredModels.size} au total — désactivez le filtre pour tout voir)"
                                            } else {
                                                "Tous les modèles découverts (${p.discoveredModels.size}) :"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            modelsToShow.take(20).forEach { modelId ->
                                                val isFree = modelId in freePool || CustomApiProviderService.isLikelyFreeModel(modelId, p.baseUrl)
                                                FilterChip(
                                                    selected = p.modelId == modelId,
                                                    onClick = { onSaveCustomProvider(p.copy(modelId = modelId), null) },
                                                    label = { Text(if (isFree) "FREE • $modelId" else modelId, maxLines = 1) },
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

        // Mode B: Scanner Serveurs Locaux (Ollama / LM Studio / llama.cpp) + On-Device Status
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
                            Icon(Icons.Rounded.Router, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Mode B • Scanner Serveurs Locaux", style = MaterialTheme.typography.titleMedium)
                                Text("Ollama (:11434) • LM Studio (:1234) • llama.cpp (:8080)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = customLanHost,
                            onValueChange = { customLanHost = it },
                            label = { Text("IP LAN optionnelle (ex: 192.168.1.40)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { onScanLocalServers(customLanHost.ifBlank { null }) },
                            enabled = !localScanInProgress,
                            modifier = Modifier.testTag("scan_local_servers_btn"),
                        ) {
                            Text(if (localScanInProgress) "Scan..." else "Scanner")
                        }
                    }
                    if (localScanInProgress) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (discoveredLocalServers.isNotEmpty()) {
                        discoveredLocalServers.forEach { srv ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(srv.label, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${srv.latencyMs}ms • ${srv.models.size} modèle(s) (${srv.defaultModel})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    OutlinedButton(onClick = { onConnectLocalServer(srv) }) {
                                        Text("Connecter")
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            "On-Device Engine: GGUF download, verification SHA-256 et exécution hors-ligne intégrés pour modèles ≤ 1 Go.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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

        // Profil Portable MFTH Studio & À propos / Diagnostic
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Profil Portable JSON & Support MFTH Studio", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Sauvegardez ou restaurez thèmes, préférences, presets perso, mémoire IA et fournisseurs (sans clés privées).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { exportProfileLauncher.launch("mfth_studio_profile.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_portable_profile_btn"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Exporter Profil", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { importProfileLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_portable_profile_btn"),
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Importer Profil", maxLines = 1)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onOpenWiki,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Wiki & Assistant", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onOpenAbout,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_about_studio_btn"),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("À propos ($errorLogsCount log)", maxLines = 1)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showAddProviderDialog) {
        AddCustomProviderDialog(
            existingProvider = editingProvider,
            initialTemplate = selectedTemplateForDialog,
            onDismiss = {
                showAddProviderDialog = false
                editingProvider = null
                selectedTemplateForDialog = null
            },
            onSave = { provider, apiKey ->
                onSaveCustomProvider(provider, apiKey)
                showAddProviderDialog = false
                editingProvider = null
                selectedTemplateForDialog = null
            },
        )
    }
}

@Composable
private fun AddCustomProviderDialog(
    existingProvider: CustomAiProvider? = null,
    initialTemplate: FreeProviderTemplate? = null,
    onDismiss: () -> Unit,
    onSave: (CustomAiProvider, String?) -> Unit,
) {
    var name by remember(existingProvider, initialTemplate) {
        mutableStateOf(existingProvider?.name ?: initialTemplate?.name ?: "OpenRouter (Free Models)")
    }
    var baseUrl by remember(existingProvider, initialTemplate) {
        mutableStateOf(existingProvider?.baseUrl ?: initialTemplate?.baseUrl ?: "https://openrouter.ai/api")
    }
    var endpoint by remember(existingProvider, initialTemplate) {
        mutableStateOf(existingProvider?.endpoint ?: initialTemplate?.endpoint ?: "/v1/chat/completions")
    }
    var modelId by remember(existingProvider, initialTemplate) {
        mutableStateOf(existingProvider?.modelId ?: initialTemplate?.defaultFreeModel ?: "meta-llama/llama-3.3-70b-instruct:free")
    }
    var apiKey by remember(existingProvider) { mutableStateOf("") }
    var timeoutSec by remember(existingProvider) { mutableIntStateOf(existingProvider?.timeoutSec ?: 30) }
    var temperature by remember(existingProvider) { mutableFloatStateOf(existingProvider?.temperature ?: 0.7f) }
    var maxTokens by remember(existingProvider) { mutableIntStateOf(existingProvider?.maxTokens ?: 1024) }
    var priority by remember(existingProvider) { mutableIntStateOf(existingProvider?.priority ?: 1) }
    var isFallback by remember(existingProvider) { mutableStateOf(existingProvider?.isFallback ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingProvider != null) "Modifier Fournisseur API" else "Ajouter API OpenAI-Compatible") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingProvider == null) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CustomApiProviderService.freeProviderTemplates.forEach { tpl ->
                            FilterChip(
                                selected = baseUrl == tpl.baseUrl,
                                onClick = {
                                    name = tpl.name
                                    baseUrl = tpl.baseUrl
                                    endpoint = tpl.endpoint
                                    modelId = tpl.defaultFreeModel
                                },
                                label = { Text(tpl.name.substringBefore(" ("), maxLines = 1) },
                            )
                        }
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du fournisseur") }, singleLine = true)
                OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL (HTTPS ou HTTP LAN)") }, singleLine = true)
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("Endpoint (/v1/chat/completions)") }, singleLine = true)
                OutlinedTextField(value = modelId, onValueChange = { modelId = it }, label = { Text("Model ID (:free / local / etc.)") }, singleLine = true)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = {
                        Text(
                            if (existingProvider?.hasApiKeyStored == true) "Nouvelle clé API (laisser vide = garder)"
                            else "Clé API (optionnelle en LAN, chiffrée Keystore)"
                        )
                    },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Priorité chaîne: P$priority", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { if (priority > 1) priority-- }) { Text("-") }
                        OutlinedButton(onClick = { if (priority < 5) priority++ }) { Text("+") }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Timeout: ${timeoutSec}s", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { if (timeoutSec > 10) timeoutSec -= 5 }) { Text("-5s") }
                        OutlinedButton(onClick = { if (timeoutSec < 90) timeoutSec += 5 }) { Text("+5s") }
                    }
                }
                Text("Température: ${"%.1f".format(temperature)} • Longueur max: $maxTokens tokens", style = MaterialTheme.typography.labelSmall)
                Slider(value = temperature, onValueChange = { temperature = it }, valueRange = 0f..1.5f)
                Slider(
                    value = maxTokens.toFloat(),
                    onValueChange = { maxTokens = (it.toInt() / 64) * 64 },
                    valueRange = 128f..4096f,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Utiliser en Fallback (secours)")
                    Switch(checked = isFallback, onCheckedChange = { isFallback = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isNotBlank() && baseUrl.isNotBlank() && modelId.isNotBlank()) {
                    val base = existingProvider
                    onSave(
                        CustomAiProvider(
                            id = base?.id ?: "prov_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            baseUrl = baseUrl.trim(),
                            endpoint = endpoint.trim().ifBlank { "/v1/chat/completions" },
                            modelId = modelId.trim(),
                            timeoutSec = timeoutSec,
                            temperature = temperature,
                            maxTokens = maxTokens.coerceIn(128, 8192),
                            enabled = base?.enabled ?: true,
                            priority = priority,
                            isFallback = isFallback,
                            hasApiKeyStored = (base?.hasApiKeyStored == true) || apiKey.isNotBlank(),
                            lastTestStatus = base?.lastTestStatus ?: "Untested",
                            lastLatencyMs = base?.lastLatencyMs ?: 0L,
                            lastError = base?.lastError,
                            discoveredModels = base?.discoveredModels ?: emptyList(),
                            freeModels = base?.freeModels ?: emptyList(),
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
