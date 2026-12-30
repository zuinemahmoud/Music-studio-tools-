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
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.example.data.preferences.AppLanguage
import com.example.domain.model.MusicProject
import com.example.ui.StudioUiState
import com.example.ui.components.AiStatusChip
import com.example.ui.components.CompactTransportBar
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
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
    onExportProjectBundleJson: () -> String = { "{}" },
    onShareProjectBundleIntent: () -> Intent = { Intent(Intent.ACTION_SEND) },
    onImportProjectBundleJson: (String) -> Unit = {},
    onDuplicateProject: (MusicProject) -> Unit = {},
    onDeleteProject: (String) -> Unit = {},
    onToggleProjectFavoriteById: (String) -> Unit = {},
    onRenameProjectById: (String, String) -> Unit = { _, _ -> },
    onUpdateProjectTagsById: (String, List<String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val lang = LocalAppLanguage.current
    val context = LocalContext.current
    var projectSearchQuery by remember { mutableStateOf("") }
    var projectFilter by remember { mutableStateOf("ALL") } // ALL, FAVORITES, or tag string
    var projectToRename by remember { mutableStateOf<MusicProject?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var projectToTag by remember { mutableStateOf<MusicProject?>(null) }
    var tagsDraft by remember { mutableStateOf("") }
    val exportBundleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(onExportProjectBundleJson().toByteArray(Charsets.UTF_8))
                }
            }
        }
    }
    val importBundleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { raw ->
                onImportProjectBundleJson(raw)
            }
        }
    }
    val activeModel = localModels.firstOrNull { it.status == LocalModelDownloadStatus.ACTIVE }
    val installedCount = localModels.count {
        it.status == LocalModelDownloadStatus.INSTALLED || it.status == LocalModelDownloadStatus.ACTIVE
    }
    val allTags = remember(projects) { projects.flatMap { it.tags }.distinct().take(8) }
    val filteredProjects = remember(projects, projectSearchQuery, projectFilter) {
        val query = projectSearchQuery.trim()
        projects.filter { proj ->
            val matchesSearch = query.isEmpty() ||
                proj.title.contains(query, ignoreCase = true) ||
                proj.genre.contains(query, ignoreCase = true) ||
                proj.tags.any { it.contains(query, ignoreCase = true) }
            val matchesFilter = when (projectFilter) {
                "ALL" -> true
                "FAVORITES" -> proj.favorite
                else -> proj.tags.any { it.equals(projectFilter, ignoreCase = true) }
            }
            matchesSearch && matchesFilter
        }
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
                    text = if (lang == AppLanguage.FR) "Démarrage rapide" else "Launch Workflow",
                    style = MaterialTheme.typography.titleLarge,
                )
                ActionHeroCard(
                    title = StudioStrings.homeCreateWithAi(lang),
                    subtitle = if (lang == AppLanguage.FR) {
                        "Décrivez votre morceau & lancez l'Autopilot 17 étapes"
                    } else {
                        "Describe a track brief & launch 17-step Autopilot"
                    },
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
                        title = StudioStrings.homeRandomTrack(lang),
                        subtitle = if (lang == AppLanguage.FR) "Groove intelligent" else "Seeded smart groove",
                        icon = Icons.Rounded.Casino,
                        tag = "home_generate_random",
                        onClick = onGenerateRandomly,
                        modifier = Modifier.weight(1f),
                    )
                    ActionCompactCard(
                        title = StudioStrings.homeContinueProject(lang),
                        subtitle = if (lang == AppLanguage.FR) {
                            "${uiState.currentProject.tracks.size} pistes éditables"
                        } else {
                            "${uiState.currentProject.tracks.size} editable tracks"
                        },
                        icon = Icons.Rounded.GraphicEq,
                        tag = "home_continue_project",
                        onClick = onContinueProject,
                        modifier = Modifier.weight(1f),
                    )
                }
                // Offline Full Project Bundle (.json) Export / Import / Share
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_project_bundle_card"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = StudioStrings.homeBundleTitle(lang),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    val safeTitle = uiState.currentProject.title
                                        .lowercase()
                                        .replace(Regex("[^a-z0-9]+"), "_")
                                        .trim('_')
                                        .ifBlank { "project" }
                                    exportBundleLauncher.launch("${safeTitle}_bundle.json")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("home_bundle_export"),
                            ) {
                                Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(StudioStrings.homeBundleExport(lang), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    importBundleLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("home_bundle_import"),
                            ) {
                                Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(StudioStrings.homeBundleImport(lang), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val intent = Intent.createChooser(
                                    onShareProjectBundleIntent(),
                                    StudioStrings.homeBundleShare(lang),
                                )
                                context.startActivity(intent)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("home_bundle_share"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(StudioStrings.homeBundleShare(lang))
                        }
                    }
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

        // Recent Projects with Search, Favorites & Genre Tags
        if (projects.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text = StudioStrings.homeProjectsTitle(lang), style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = projectSearchQuery,
                        onValueChange = { projectSearchQuery = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (projectSearchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { projectSearchQuery = "" },
                                    modifier = Modifier.testTag("home_project_search_clear"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = if (lang == AppLanguage.FR) "Effacer la recherche" else "Clear search",
                                    )
                                }
                            }
                        },
                        label = {
                            Text(if (lang == AppLanguage.FR) "Rechercher projet, genre ou tag..." else "Search project, genre, or tag...")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_project_search_input"),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = projectFilter == "ALL",
                            onClick = { projectFilter = "ALL" },
                            label = { Text(StudioStrings.allFilter(lang)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_filter_all"),
                        )
                        FilterChip(
                            selected = projectFilter == "FAVORITES",
                            onClick = { projectFilter = "FAVORITES" },
                            label = { Text("★ ${StudioStrings.favoritesFilter(lang)}") },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("home_filter_favorites"),
                        )
                        allTags.forEach { tag ->
                            FilterChip(
                                selected = projectFilter.equals(tag, ignoreCase = true),
                                onClick = { projectFilter = tag },
                                label = { Text("#$tag") },
                                modifier = Modifier.heightIn(min = 48.dp),
                            )
                        }
                    }
                }
            }

            if (filteredProjects.isEmpty()) {
                item {
                    Text(
                        text = if (lang == AppLanguage.FR) "Aucun projet ne correspond à ce filtre." else "No projects match this filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(filteredProjects, key = { it.id }) { proj ->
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
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayCircle,
                                    contentDescription = "Open project",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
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
                                IconButton(
                                    onClick = { onToggleProjectFavoriteById(proj.id) },
                                    modifier = Modifier.testTag("home_favorite_${proj.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (proj.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                        contentDescription = if (lang == AppLanguage.FR) "Favori" else "Favorite",
                                        tint = if (proj.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            if (proj.tags.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    proj.tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = {
                                        projectToRename = proj
                                        renameDraft = proj.title
                                    },
                                    modifier = Modifier.testTag("home_rename_${proj.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = if (lang == AppLanguage.FR) "Renommer" else "Rename",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        projectToTag = proj
                                        tagsDraft = proj.tags.joinToString(", ")
                                    },
                                    modifier = Modifier.testTag("home_tags_${proj.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Label,
                                        contentDescription = "Tags",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDuplicateProject(proj) },
                                    modifier = Modifier.testTag("home_duplicate_${proj.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = StudioStrings.duplicateBtn(lang),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteProject(proj.id) },
                                    enabled = projects.size > 1,
                                    modifier = Modifier.testTag("home_delete_${proj.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = StudioStrings.deleteBtn(lang),
                                        tint = if (projects.size > 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    projectToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToRename = null },
            title = { Text(if (lang == AppLanguage.FR) "Renommer le projet" else "Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text(if (lang == AppLanguage.FR) "Nouveau nom" else "New title") },
                    singleLine = true,
                    modifier = Modifier.testTag("home_rename_dialog_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRenameProjectById(target.id, renameDraft)
                        projectToRename = null
                    },
                    modifier = Modifier.testTag("home_rename_dialog_confirm"),
                ) {
                    Text(StudioStrings.saveBtn(lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToRename = null }) { Text(StudioStrings.cancelBtn(lang)) }
            },
        )
    }

    projectToTag?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToTag = null },
            title = { Text(if (lang == AppLanguage.FR) "Tags du projet" else "Project Tags") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (lang == AppLanguage.FR) "Séparez les tags par des virgules (ex: Club, Live, Draft)." else "Separate tags with commas (e.g. Club, Live, Draft).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = tagsDraft,
                        onValueChange = { tagsDraft = it },
                        label = { Text("Tags") },
                        singleLine = true,
                        modifier = Modifier.testTag("home_tags_dialog_input"),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val parsed = tagsDraft.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        onUpdateProjectTagsById(target.id, parsed)
                        projectToTag = null
                    },
                    modifier = Modifier.testTag("home_tags_dialog_confirm"),
                ) {
                    Text(StudioStrings.saveBtn(lang))
                }
            },
            dismissButton = {
                TextButton(onClick = { projectToTag = null }) { Text(StudioStrings.cancelBtn(lang)) }
            },
        )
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
