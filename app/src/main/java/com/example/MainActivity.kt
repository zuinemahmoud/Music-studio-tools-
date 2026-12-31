package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.ai.SmartAction
import com.example.domain.ai.SmartContextAdvisor
import com.example.domain.ai.configureAppCheck
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.LocalModelDownloadStatus
import com.example.domain.model.SectionType
import com.example.ui.MainViewModel
import com.example.ui.components.AboutStudioDialog
import com.example.ui.components.AiQuickActionsDialog
import com.example.ui.components.FirstLaunchOnboardingDialog
import com.example.ui.components.MfthSplashOverlay
import com.example.ui.components.PersistentMiniTransportBar
import com.example.ui.components.QuickThemePickerDialog
import com.example.ui.components.ScriptPreviewDialog
import com.example.ui.components.SmartContextPopupDialog
import com.example.ui.components.StudioHelpDialog
import com.example.ui.components.StudioQuickHubDialog
import com.example.ui.components.UndoHistoryBottomSheet
import com.example.ui.components.WikiAssistantDialog
import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.ui.screens.AiDirectorScreen
import com.example.ui.screens.CreativeStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LocalAiSettingsScreen
import com.example.ui.screens.StudioWorkspaceScreen
import com.example.ui.theme.MelodyLabTheme

private enum class StudioDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    DIRECTOR("director", "AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    WORKSPACE("workspace", "Studio", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    CREATE("create", "Create", Icons.Rounded.Palette, Icons.Outlined.Palette),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    private var pendingShortcutRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent before Compose/ViewModels
        configureAppCheck(this, intent)
        pendingShortcutRoute = intent?.getStringExtra("shortcut_route")

        // STEP 2: Full-bleed edge-to-edge UI
        enableEdgeToEdge()

        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.prefsState.collectAsStateWithLifecycle()

            MelodyLabTheme(
                themeMode = prefs.themeMode,
                accentPalette = prefs.accentPalette,
                textScale = prefs.textScale,
            ) {
                CompositionLocalProvider(LocalAppLanguage provides prefs.appLanguage) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background,
                    ) {
                        MelodyLabRootApp(
                            vm = vm,
                            shortcutRoute = pendingShortcutRoute,
                            onConsumeShortcut = { pendingShortcutRoute = null },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val route = intent.getStringExtra("shortcut_route")
        if (!route.isNullOrBlank()) {
            pendingShortcutRoute = route
        }
    }
}

@Composable
private fun MelodyLabRootApp(
    vm: MainViewModel,
    shortcutRoute: String? = null,
    onConsumeShortcut: () -> Unit = {},
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: StudioDestination.HOME.route

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val prefs by vm.prefsState.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val activities by vm.activities.collectAsStateWithLifecycle()
    val snapshots by vm.snapshots.collectAsStateWithLifecycle()
    val savedLyrics by vm.savedLyrics.collectAsStateWithLifecycle()
    val savedCovers by vm.savedCovers.collectAsStateWithLifecycle()
    val customProviders by vm.customProviders.collectAsStateWithLifecycle()
    val localModels by vm.localModels.collectAsStateWithLifecycle()
    val memoryTelemetry by vm.memoryTelemetry.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val currentStep by vm.currentStep.collectAsStateWithLifecycle()
    val activeChainSlot by vm.activeChainSlot.collectAsStateWithLifecycle()
    val activeArrangementLabel by vm.activeArrangementLabel.collectAsStateWithLifecycle()
    val peakLevel by vm.peakLevel.collectAsStateWithLifecycle()
    val isClipping by vm.isClipping.collectAsStateWithLifecycle()
    val sidechainGainReduction by vm.sidechainGainReduction.collectAsStateWithLifecycle()
    val sidechainGainReductionDb by vm.sidechainGainReductionDb.collectAsStateWithLifecycle()
    val trackPeakLevels by vm.trackPeakLevels.collectAsStateWithLifecycle()
    val spectrumBands by vm.spectrumBands.collectAsStateWithLifecycle()
    val stereoCorrelation by vm.stereoCorrelation.collectAsStateWithLifecycle()
    val lufsEstimate by vm.lufsEstimate.collectAsStateWithLifecycle()
    val compGainReductionDb by vm.compGainReductionDb.collectAsStateWithLifecycle()
    val micIsRecording by vm.micIsRecording.collectAsStateWithLifecycle()
    val micInputLevel by vm.micInputLevel.collectAsStateWithLifecycle()
    val micRecordedMs by vm.micRecordedMs.collectAsStateWithLifecycle()
    val critiqueProfile by vm.critiqueProfile.collectAsStateWithLifecycle()
    val samples by vm.samples.collectAsStateWithLifecycle()
    val waveform by vm.waveform.collectAsStateWithLifecycle()
    val userPresets by vm.userPresets.collectAsStateWithLifecycle()
    val favoritePresetIds by vm.favoritePresetIds.collectAsStateWithLifecycle()
    val soundPresets by vm.soundPresets.collectAsStateWithLifecycle()
    val favoriteSoundPresetIds by vm.favoriteSoundPresetIds.collectAsStateWithLifecycle()
    val chatHistory by vm.chatHistory.collectAsStateWithLifecycle()
    val aiStreamingDraft by vm.aiStreamingDraft.collectAsStateWithLifecycle()
    val aiChatBusy by vm.aiChatBusy.collectAsStateWithLifecycle()
    val errorLogs by vm.errorLogs.collectAsStateWithLifecycle()
    val discoveredLocalServers by vm.discoveredLocalServers.collectAsStateWithLifecycle()
    val localScanInProgress by vm.localScanInProgress.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }
    var showSplash by remember { mutableStateOf(!isRobolectric) }
    var showSmartPopup by remember { mutableStateOf(false) }
    var showQuickHub by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showGlobalTemplates by remember { mutableStateOf(false) }
    var showGlobalScriptPreview by remember { mutableStateOf(false) }
    var showWikiDialog by remember { mutableStateOf(false) }
    var wikiInitialTab by remember { mutableIntStateOf(0) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showGlobalUndoHistory by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        // Proceed enabling background playback cleanly even if notifications were declined on pre-Android 14 policies
        vm.setBackgroundPlaybackEnabled(!uiState.backgroundPlaybackActive)
    }

    fun toggleBackgroundAudioWithPermission() {
        val enabling = !uiState.backgroundPlaybackActive
        if (enabling && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isRobolectric) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        vm.setBackgroundPlaybackEnabled(enabling)
    }

    val hasConfiguredApi = remember(customProviders, uiState.geminiDirectKeyConfigured) {
        uiState.geminiDirectKeyConfigured || customProviders.any { it.enabled }
    }
    val hasActiveLocalModel = remember(localModels) {
        localModels.any { it.status == LocalModelDownloadStatus.ACTIVE }
    }
    val smartSnapshot = remember(
        currentRoute,
        uiState.currentProject,
        uiState.harmonicReport,
        isClipping,
        snapshots.size,
        hasConfiguredApi,
        hasActiveLocalModel,
        uiState.promptBrief,
        uiState.compositionProposals.size,
    ) {
        SmartContextAdvisor.analyze(
            currentRoute = currentRoute,
            project = uiState.currentProject,
            harmonicReport = uiState.harmonicReport,
            isClipping = isClipping,
            hasSnapshots = snapshots.isNotEmpty(),
            hasConfiguredApi = hasConfiguredApi,
            hasActiveLocalModel = hasActiveLocalModel,
            promptBriefBlank = uiState.promptBrief.isBlank(),
            variantsCount = uiState.compositionProposals.size,
        )
    }

    fun launchShareScript() {
        try {
            val share = Intent.createChooser(vm.shareScriptIntent(), "Partager le Script Musical")
            context.startActivity(share)
        } catch (_: ActivityNotFoundException) {
            vm.showErrorBanner("Aucune application disponible pour partager le script.")
        }
    }

    fun navigateTo(dest: StudioDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(shortcutRoute) {
        val route = shortcutRoute
        if (!route.isNullOrBlank()) {
            when (route) {
                "wiki" -> {
                    wikiInitialTab = 1
                    showWikiDialog = true
                }
                else -> {
                    StudioDestination.entries.firstOrNull { it.route == route }?.let(::navigateTo)
                }
            }
            onConsumeShortcut()
        }
    }

    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.dismissBanner()
        }
    }

    fun handleSmartAction(action: SmartAction) {
        showSmartPopup = false
        when (action) {
            SmartAction.FixKey -> vm.fixProjectKey()
            is SmartAction.ApplyDirective -> vm.applyDirective(action.directiveKey, action.label)
            SmartAction.GenerateVariants -> {
                vm.generateCompositionVariants()
                navigateTo(StudioDestination.DIRECTOR)
            }
            SmartAction.SaveSnapshot -> vm.keepCurrentVersion()
            SmartAction.GenerateRandom -> vm.generateRandomTrack(null)
            SmartAction.LaunchAutopilot -> {
                vm.setIntelligenceMode(IntelligenceMode.AUTOPILOT)
                navigateTo(StudioDestination.DIRECTOR)
                vm.startAutopilotTrackCreation(null)
            }
            is SmartAction.Navigate -> {
                StudioDestination.entries.firstOrNull { it.route == action.route }?.let(::navigateTo)
            }
            SmartAction.GenerateTransitions ->
                vm.generateAiSection(SectionType.BUILD_UP)

            SmartAction.GenerateFullSongArc ->
                vm.generateFullAiSongArc()

            SmartAction.OpenTemplates -> showGlobalTemplates = true
            SmartAction.OpenScriptPreview -> showGlobalScriptPreview = true
            SmartAction.OpenThemes -> showThemePicker = true
            SmartAction.OpenQuickHub -> showQuickHub = true
        }
    }

    if (showSmartPopup) {
        SmartContextPopupDialog(
            snapshot = smartSnapshot,
            project = uiState.currentProject,
            harmonicReport = uiState.harmonicReport,
            isClipping = isClipping,
            intelligenceMode = uiState.intelligenceMode,
            onDismiss = { showSmartPopup = false },
            onExecuteAction = ::handleSmartAction,
            onBpmChange = vm::updateBpm,
            onSelectMode = vm::setIntelligenceMode,
            onOpenHelp = {
                showSmartPopup = false
                wikiInitialTab = 1
                showWikiDialog = true
            },
        )
    }

    if (showGlobalTemplates) {
        AiQuickActionsDialog(
            onDismiss = { showGlobalTemplates = false },
            onSelectTemplate = { tpl ->
                vm.updatePromptBrief(tpl.brief)
                vm.updateCriteriaSpec {
                    it.copy(
                        genre = tpl.genre,
                        mood = tpl.mood,
                        bpm = tpl.bpm,
                        rootKey = tpl.key,
                        scale = tpl.scale,
                        targetDurationSec = tpl.durationSec,
                    )
                }
                navigateTo(StudioDestination.DIRECTOR)
            },
            onApplyDirective = vm::applyDirective,
            onLaunchAutopilot = {
                vm.setIntelligenceMode(IntelligenceMode.AUTOPILOT)
                navigateTo(StudioDestination.DIRECTOR)
                vm.startAutopilotTrackCreation(null)
            },
        )
    }

    if (showGlobalScriptPreview) {
        ScriptPreviewDialog(
            title = uiState.currentProject.title,
            scriptText = uiState.currentProject.script.ifBlank { uiState.scriptBundle.structuredScript },
            onShare = ::launchShareScript,
            onDismiss = { showGlobalScriptPreview = false },
        )
    }

    if (showQuickHub) {
        StudioQuickHubDialog(
            project = uiState.currentProject,
            isPlaying = isPlaying,
            canUndo = uiState.canUndo,
            canRedo = uiState.canRedo,
            themeMode = prefs.themeMode,
            accentPalette = prefs.accentPalette,
            onDismiss = { showQuickHub = false },
            onTogglePlay = vm::togglePlayback,
            onUndo = vm::undo,
            onRedo = vm::redo,
            onKeepVersion = { vm.keepCurrentVersion() },
            onApplyDirective = vm::applyDirective,
            onGenerateRandom = { vm.generateRandomTrack(null) },
            onExportMidi = vm::exportMidi,
            onExportWav = vm::exportWav,
            onShareScript = ::launchShareScript,
            onNavigateRoute = { route ->
                StudioDestination.entries.firstOrNull { it.route == route }?.let(::navigateTo)
            },
            onThemeModeChange = vm::setThemeMode,
            onAccentChange = vm::setAccentPalette,
            onOpenHelp = { showQuickHub = false; showHelpDialog = true },
            onResetProject = vm::resetToDefaultProject,
            quickActionsOrder = prefs.quickActionsOrder,
            onUpdateQuickActionsOrder = vm::updateQuickActionsOrder,
            onOpenWiki = {
                wikiInitialTab = 0
                showWikiDialog = true
            },
            onOpenAbout = { showAboutDialog = true },
        )
    }

    if (showThemePicker) {
        QuickThemePickerDialog(
            themeMode = prefs.themeMode,
            accentPalette = prefs.accentPalette,
            onThemeModeChange = vm::setThemeMode,
            onAccentChange = vm::setAccentPalette,
            onDismiss = { showThemePicker = false },
        )
    }

    if (showHelpDialog) {
        StudioHelpDialog(
            onDismiss = { showHelpDialog = false },
            onOpenSettings = { navigateTo(StudioDestination.SETTINGS) },
            onOpenWiki = {
                wikiInitialTab = 1
                showWikiDialog = true
            },
        )
    }

    if (showWikiDialog) {
        WikiAssistantDialog(
            prefs = prefs,
            chatHistory = chatHistory,
            streamingDraft = aiStreamingDraft,
            isBusy = aiChatBusy,
            initialTabIndex = wikiInitialTab,
            onSendChat = vm::sendAiChatMessage,
            onRunQuickAction = vm::runAiQuickTextAction,
            onCancelChat = vm::cancelAiChat,
            onClearHistory = vm::clearAiChatHistory,
            onSystemPromptChange = vm::setAiSystemPrompt,
            onHistoryLimitChange = vm::setAiHistoryLimit,
            onToggleBidirectionalFallback = vm::setAutoFallbackLocalToCloud,
            onNavigateRoute = { route ->
                StudioDestination.entries.firstOrNull { it.route == route }?.let(::navigateTo)
            },
            onOpenSettings = { navigateTo(StudioDestination.SETTINGS) },
            onDismiss = { showWikiDialog = false },
        )
    }

    if (showAboutDialog) {
        AboutStudioDialog(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            errorLogs = errorLogs,
            logReportText = vm.getErrorLogReport(),
            onRelaunchTutorial = {
                showAboutDialog = false
                vm.reopenOnboarding()
            },
            onClearErrorLogs = vm::clearErrorLogs,
            onNotify = { msg -> vm.showBanner(msg) },
            onDismiss = { showAboutDialog = false },
        )
    }

    if (showGlobalUndoHistory) {
        UndoHistoryBottomSheet(
            undoLabels = uiState.undoHistoryLabels,
            redoLabels = uiState.redoHistoryLabels,
            onUndoSteps = vm::undoSteps,
            onRedoSteps = vm::redoSteps,
            onDismiss = { showGlobalUndoHistory = false },
        )
    }

    if (!showSplash && !prefs.hasCompletedOnboarding && !isRobolectric) {
        FirstLaunchOnboardingDialog(
            onComplete = vm::completeOnboarding,
            onOpenSettings = { navigateTo(StudioDestination.SETTINGS) },
            onOpenWiki = {
                wikiInitialTab = 1
                showWikiDialog = true
            },
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = { showSmartPopup = true },
                        containerColor = if (smartSnapshot.alertCount > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (smartSnapshot.alertCount > 0) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.testTag("global_quick_hub_fab"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (smartSnapshot.alertCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    ) {
                                        Text("${smartSnapshot.alertCount}")
                                    }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Popup Intelligent & Actions Rapides",
                            )
                        }
                    }
                },
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = if (uiState.isErrorBanner) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = if (uiState.isErrorBanner) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                },
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { if (useRail) it.navigationBarsPadding() else it },
                    ) {
                        PersistentMiniTransportBar(
                            project = uiState.currentProject,
                            isPlaying = isPlaying,
                            currentStep = currentStep,
                            activeChainSlot = activeChainSlot,
                            peakLevel = peakLevel,
                            isClipping = isClipping,
                            canUndo = uiState.canUndo,
                            canRedo = uiState.canRedo,
                            undoCount = uiState.undoHistoryLabels.size,
                            backgroundPlaybackActive = uiState.backgroundPlaybackActive,
                            onTogglePlay = vm::togglePlayback,
                            onBpmChange = vm::updateBpm,
                            onUndo = vm::undo,
                            onRedo = vm::redo,
                            onOpenUndoHistory = { showGlobalUndoHistory = true },
                            onToggleBackgroundPlayback = ::toggleBackgroundAudioWithPermission,
                            onOpenStudio = { navigateTo(StudioDestination.WORKSPACE) },
                        )
                        if (!useRail) {
                            NavigationBar(windowInsets = WindowInsets.navigationBars) {
                                StudioDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val localizedLabel = when (dest) {
                                        StudioDestination.HOME -> StudioStrings.navHome(prefs.appLanguage)
                                        StudioDestination.DIRECTOR -> StudioStrings.navDirector(prefs.appLanguage)
                                        StudioDestination.WORKSPACE -> StudioStrings.navStudio(prefs.appLanguage)
                                        StudioDestination.CREATE -> StudioStrings.navCreate(prefs.appLanguage)
                                        StudioDestination.SETTINGS -> StudioStrings.navSettings(prefs.appLanguage)
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = localizedLabel,
                                            )
                                        },
                                        label = { Text(localizedLabel, maxLines = 1) },
                                        modifier = Modifier.testTag("nav_${dest.route}"),
                                    )
                                }
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useRail) {
                        NavigationRail {
                            StudioDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                val localizedLabel = when (dest) {
                                    StudioDestination.HOME -> StudioStrings.navHome(prefs.appLanguage)
                                    StudioDestination.DIRECTOR -> StudioStrings.navDirector(prefs.appLanguage)
                                    StudioDestination.WORKSPACE -> StudioStrings.navStudio(prefs.appLanguage)
                                    StudioDestination.CREATE -> StudioStrings.navCreate(prefs.appLanguage)
                                    StudioDestination.SETTINGS -> StudioStrings.navSettings(prefs.appLanguage)
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = localizedLabel,
                                        )
                                    },
                                    label = { Text(localizedLabel, maxLines = 1) },
                                    modifier = Modifier.testTag("rail_${dest.route}"),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = StudioDestination.HOME.route,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 1320.dp),
                        ) {
                            composable(StudioDestination.HOME.route) {
                                HomeScreen(
                                    uiState = uiState,
                                    projects = projects,
                                    localModels = localModels,
                                    memoryTelemetry = memoryTelemetry,
                                    activities = activities,
                                    isPlaying = isPlaying,
                                    currentStep = currentStep,
                                    waveform = waveform,
                                    onTogglePlay = vm::togglePlayback,
                                    onCreateWithAi = {
                                        vm.setIntelligenceMode(IntelligenceMode.AUTOPILOT)
                                        navigateTo(StudioDestination.DIRECTOR)
                                    },
                                    onGenerateRandomly = {
                                        vm.setIntelligenceMode(IntelligenceMode.RANDOM_CREATIVE)
                                        navigateTo(StudioDestination.DIRECTOR)
                                    },
                                    onContinueProject = { navigateTo(StudioDestination.WORKSPACE) },
                                    onOpenProject = vm::openProject,
                                    onOpenLocalAiManager = { navigateTo(StudioDestination.SETTINGS) },
                                    onOpenQuickHub = { showQuickHub = true },
                                    onOpenSmartPopup = { showSmartPopup = true },
                                    onOpenThemePicker = { showThemePicker = true },
                                    onOpenHelp = { showHelpDialog = true },
                                    onOpenWiki = {
                                        wikiInitialTab = 1
                                        showWikiDialog = true
                                    },
                                    quickActionsOrder = prefs.quickActionsOrder,
                                    onQuickAction = vm::applyDirective,
                                    onExportProjectBundleJson = vm::exportProjectBundleJson,
                                    onShareProjectBundleIntent = vm::shareProjectBundleIntent,
                                    onImportProjectBundleJson = vm::importProjectBundleJson,
                                    onDuplicateProject = vm::duplicateProject,
                                    onDeleteProject = vm::deleteProject,
                                    onToggleProjectFavoriteById = vm::toggleProjectFavoriteById,
                                    onRenameProjectById = vm::renameProjectById,
                                    onUpdateProjectTagsById = vm::updateProjectTagsById,
                                )
                            }

                            composable(StudioDestination.DIRECTOR.route) {
                                AiDirectorScreen(
                                    uiState = uiState,
                                    snapshots = snapshots,
                                    onSelectMode = vm::setIntelligenceMode,
                                    onPromptChange = vm::updatePromptBrief,
                                    onLaunchAutopilot = vm::startAutopilotTrackCreation,
                                    onPauseAutopilot = vm::pauseAutopilot,
                                    onResumeAutopilot = vm::resumeAutopilot,
                                    onStopAutopilot = vm::stopAutopilot,
                                    onApplyDirective = vm::applyDirective,
                                    onKeepVersion = { vm.keepCurrentVersion() },
                                    onRestoreSnapshot = vm::restoreSnapshot,
                                    onRandomnessChange = vm::setRandomnessPercent,
                                    onSeedChange = vm::setRandomSeed,
                                    onToggleLock = vm::toggleLockElement,
                                    onGenerateRandomTrack = vm::generateRandomTrack,
                                    onRawJsonChange = vm::updateRawJsonEditor,
                                    onValidateApplyJson = vm::validateAndApplyJsonEditor,
                                    onGenerateVariants = vm::generateCompositionVariants,
                                    onApplyProposal = vm::applyProposal,
                                    onFixKey = vm::fixProjectKey,
                                    samples = samples,
                                    onUpdateCriteria = vm::updateCriteriaSpec,
                                    onLaunchFromCriteria = vm::applyCriteriaToCurrentProject,
                                    onOpenManualStudio = { navigateTo(StudioDestination.WORKSPACE) },
                                    onShareScript = ::launchShareScript,
                                    onOpenThemePicker = { showThemePicker = true },
                                    onOpenHelp = { showHelpDialog = true },
                                    onOpenSmartPopup = { showSmartPopup = true },
                                    onApplyCritiqueFix = { fixId -> vm.applyCritiqueFix(fixId, critiqueProfile) },
                                    onApplyAllSafeCritiqueFixes = { vm.applyAllSafeCritiqueFixes(critiqueProfile) },
                                    critiqueProfile = critiqueProfile,
                                    onSelectCritiqueProfile = vm::setCritiqueProfile,
                                    onGenerateAiSection = vm::generateAiSection,
                                    onGenerateFullSongArc = vm::generateFullAiSongArc,
                                )
                            }

                            composable(StudioDestination.WORKSPACE.route) {
                                StudioWorkspaceScreen(
                                    uiState = uiState,
                                    isPlaying = isPlaying,
                                    currentStep = currentStep,
                                    activeChainSlot = activeChainSlot,
                                    activeArrangementLabel = activeArrangementLabel,
                                    peakLevel = peakLevel,
                                    isClipping = isClipping,
                                    sidechainGainReduction = sidechainGainReduction,
                                    sidechainGainReductionDb = sidechainGainReductionDb,
                                    trackPeakLevels = trackPeakLevels,
                                    samples = samples,
                                    waveform = waveform,
                                    onTogglePlay = vm::togglePlayback,
                                    onUndo = vm::undo,
                                    onRedo = vm::redo,
                                    onDuplicateProject = vm::duplicateCurrentProject,
                                    onToggleFavorite = vm::toggleProjectFavorite,
                                    onBpmChange = vm::updateBpm,
                                    onSetStepCount = vm::setSequencerStepCount,
                                    onSelectPatternSlot = vm::selectPatternSlot,
                                    onApplyGroovePreset = vm::applyGroovePreset,
                                    onToggleDrumStep = vm::toggleDrumStep,
                                    onUpdateStepDetail = vm::updateStepDetail,
                                    onApplyEuclidean = vm::applyEuclidean,
                                    onReverseRow = vm::reverseDrumRow,
                                    onShiftRow = vm::shiftDrumRow,
                                    onDuplicateFirstBar = vm::duplicateFirstBar,
                                    onClearRow = vm::clearDrumRow,
                                    onToggleRowMute = vm::toggleDrumRowMute,
                                    onToggleRowSolo = vm::toggleDrumRowSolo,
                                    onToggleRowLock = vm::toggleDrumRowLock,
                                    onHumanizeBank = vm::humanizeBank,
                                    onApplyFill = vm::applyFillToBank,
                                    onSaveDrumPreset = vm::saveCurrentDrumPreset,
                                    onAuditionDrum = { voice -> vm.auditionDrum(voice) },
                                    onUpdatePatternChain = vm::updatePatternChain,
                                    onSetPatternChainEnabled = vm::setPatternChainEnabled,
                                    onSetPatternChainRepeats = vm::setPatternChainRepeats,
                                    onSetArrangementMode = vm::setArrangementPlaybackEnabled,
                                    onSetMasterGain = vm::setMasterGain,
                                    onCopySlot = vm::copyCurrentPatternSlot,
                                    onPasteSlot = vm::pasteClipboardToCurrentSlot,
                                    onTogglePianoRollNote = vm::togglePianoRollNote,
                                    onUpdateNoteVelocity = vm::updateNoteVelocityAtStep,
                                    onSetLoopRegion = vm::setLoopRegion,
                                    onPickAudioToTranscribe = vm::transcribeAudioUri,
                                    onApplyDetectedTempoAndKey = vm::applyDetectedTempoAndKey,
                                    onRunSelfTestPhrase = vm::runSyntheticAudioToMidiSelfTest,
                                    onSendTranscribedToMelody = vm::sendTranscribedNotesToMelody,
                                    onExportTranscribedMidi = vm::exportTranscribedNotesMidi,
                                    onImportSampleUri = vm::importSampleUri,
                                    onUpdateSample = vm::updateSample,
                                    onDeleteSample = vm::deleteSample,
                                    onShowError = vm::showErrorBanner,
                                    onAuditionNote = vm::auditionNote,
                                    onAuditionChord = vm::auditionChord,
                                    onStampChordAtStep = vm::stampChordAtStep,
                                    onApplyChordProgression = vm::applyChordProgression,
                                    onUpdateWaveform = vm::updateTrackWaveform,
                                    onUpdateCutoff = vm::updateTrackCutoff,
                                    onUpdateTrackVolume = vm::updateTrackVolume,
                                    onUpdateTrackPan = vm::updateTrackPan,
                                    onUpdateTrackEq = vm::updateTrackEq,
                                    onToggleTrackMute = vm::toggleTrackMute,
                                    onToggleTrackSolo = vm::toggleTrackSolo,
                                    onToggleTrackLock = vm::toggleTrackLock,
                                    onUpdateMixSidechain = vm::updateMixSidechain,
                                    onUpdateMixReverb = vm::updateMixReverb,
                                    onUpdateMixChorus = vm::updateMixChorus,
                                    onUpdateMixDistortion = vm::updateMixDistortion,
                                    onUpdateMixStereoWidth = vm::updateMixStereoWidth,
                                    onUpdateMixDelay = vm::updateMixDelay,
                                    onUpdateMasterEq = vm::updateMasterEq,
                                    onUpdateMasteringLufs = vm::updateMasteringTargetLufs,
                                    onExportMidi = vm::exportMidi,
                                    onExportWav = vm::exportWav,
                                    onSetExportBitDepth = vm::setExportBitDepth,
                                    onExportArrangementWav = vm::exportArrangementWav,
                                    onExportTrackStems = vm::exportTrackStems,
                                    onExportStemsZip = vm::exportStemsZip,
                                    onExportFlac = vm::exportFlac,
                                    onExportCompressedAudio = vm::exportCompressedAudio,
                                    onTransformTrackNotes = vm::transformTrackNotes,
                                    onApplySynthPreset = vm::applySynthPreset,
                                    onUpdateFilterType = vm::updateTrackFilterType,
                                    onUpdateResonance = vm::updateTrackResonance,
                                    onUpdateDetune = vm::updateTrackDetune,
                                    onUpdateLfo = vm::updateTrackLfo,
                                    onUpdateAdsr = vm::updateTrackAdsr,
                                    onAssignSampleToVoice = vm::assignSampleToDrumVoice,
                                    onSaveFreesoundKey = vm::saveFreesoundKey,
                                    onSearchFreesound = vm::searchFreesound,
                                    onCacheFreesoundSample = vm::cacheFreesoundSample,
                                    onClearSampleCache = vm::clearSampleCache,
                                    onShareScript = vm::shareScriptIntent,
                                    onOpenSmartPopup = { showSmartPopup = true },
                                    onOpenThemePicker = { showThemePicker = true },
                                    onApplyQuickDirective = vm::applyDirective,
                                    userPresets = userPresets,
                                    favoritePresetIds = favoritePresetIds,
                                    onSaveOrDuplicatePreset = vm::saveOrDuplicateUserPreset,
                                    onDeleteUserPreset = vm::deleteUserPreset,
                                    onTogglePresetFavorite = vm::togglePresetFavorite,
                                    onUpdateCutoffAutomationStep = vm::updateTrackCutoffAutomationStep,
                                    onApplyCutoffAutomationPreset = vm::applyCutoffAutomationPreset,
                                    onToggleSectionFilterSweep = vm::toggleSectionFilterSweep,
                                    onApplyArrangementPreset = vm::applyArrangementPreset,
                                    soundPresets = soundPresets,
                                    favoriteSoundPresetIds = favoriteSoundPresetIds,
                                    onSaveSoundPreset = vm::saveSoundPreset,
                                    onLoadSoundPreset = vm::loadSoundPreset,
                                    onDuplicateSoundPreset = vm::duplicateSoundPreset,
                                    onDeleteSoundPreset = vm::deleteSoundPreset,
                                    onToggleSoundPresetFavorite = vm::toggleSoundPresetFavorite,
                                    onImportSoundPresetsJson = vm::importSoundPresetsJson,
                                    onExportAllSoundPresetsJson = vm::exportAllSoundPresetsJson,
                                    onExportSingleSoundPresetJson = vm::exportSingleSoundPresetJson,
                                    onShareSoundPresetIntent = vm::shareSoundPresetIntent,
                                    onShareAllSoundPresetsIntent = vm::shareAllSoundPresetsIntent,
                                    onUpdateTrackArp = vm::updateTrackArp,
                                    onRecordLiveNote = vm::recordLiveNote,
                                    onRecordLiveChord = vm::recordLiveChord,
                                    onAddArrangementSection = vm::addArrangementSection,
                                    onDuplicateArrangementSection = vm::duplicateArrangementSection,
                                    onDeleteArrangementSection = vm::deleteArrangementSection,
                                    onMoveArrangementSection = vm::moveArrangementSection,
                                    onUpdateArrangementSectionBars = vm::updateArrangementSectionBars,
                                    onUpdateArrangementSectionEnergy = vm::updateArrangementSectionEnergy,
                                    onToggleArrangementSectionTrack = vm::toggleArrangementSectionTrack,
                                    onUpdateMixExtraFx = vm::updateMixExtraFx,
                                    onUpdateTrackAutomationStep = vm::updateTrackAutomationStep,
                                    onApplyTrackAutomationPreset = vm::applyTrackAutomationPreset,
                                    onTapTempo = { vm.tapTempo() },
                                    onResetMix = vm::resetMixToClean,
                                    spectrumBands = spectrumBands,
                                    stereoCorrelation = stereoCorrelation,
                                    lufsEstimate = lufsEstimate,
                                    compGainReductionDb = compGainReductionDb,
                                    micIsRecording = micIsRecording,
                                    micInputLevel = micInputLevel,
                                    micRecordedMs = micRecordedMs,
                                    onSetLiveXyFx = vm::setLiveXyFx,
                                    onResetLiveXyFx = vm::resetLiveXyFx,
                                    onUpdateMixCompressor = vm::updateMixCompressor,
                                    onStartMicRecording = vm::startMicRecording,
                                    onStopMicRecording = vm::stopMicRecording,
                                    onImportMidiBytes = vm::importMidiBytes,
                                    onUndoSteps = vm::undoSteps,
                                    onRedoSteps = vm::redoSteps,
                                    onUpdateFmAndWavetable = vm::updateTrackFmAndWavetable,
                                    onUpdateModMatrix = vm::updateTrackModMatrix,
                                    onSliceSample = vm::sliceAudioSample,
                                    onSliceDemoBreak = vm::sliceBuiltInBreakLoop,
                                    onAuditionSlice = vm::auditionAudioSlice,
                                    onAssignSliceToPad = vm::assignSliceToPad,
                                    onAutoMapSlices = vm::autoMapSlicesToPads,
                                    onGenerateAiSection = vm::generateAiSection,
                                    onGenerateFullSongArc = vm::generateFullAiSongArc,
                                    onNotify = { msg -> vm.showBanner(msg) },
                                )
                            }

                            composable(StudioDestination.CREATE.route) {
                                CreativeStudioScreen(
                                    project = uiState.currentProject,
                                    activeLyrics = uiState.activeLyrics,
                                    savedLyrics = savedLyrics,
                                    activeCover = uiState.activeCover,
                                    savedCovers = savedCovers,
                                    scriptBundle = uiState.scriptBundle,
                                    isGeneratingCreativeAi = uiState.isGeneratingCreativeAi,
                                    onGenerateLyrics = vm::generateLyrics,
                                    onRegenerateLyricsSection = vm::regenerateLyricsSection,
                                    onUpdateLyricsLine = vm::updateLyricsLine,
                                    onSaveLyrics = vm::saveActiveLyrics,
                                    onSelectSavedLyrics = vm::selectSavedLyrics,
                                    onRebuildScript = vm::rebuildScriptBundle,
                                    onUpdateCover = vm::updateCover,
                                    onToggleCoverFavorite = vm::toggleCoverFavorite,
                                    onExportCoverSvg = vm::exportCoverSvg,
                                    onExportCoverPng = vm::exportCoverPng,
                                    onNotify = { msg -> vm.showBanner(msg) },
                                )
                            }

                            composable(StudioDestination.SETTINGS.route) {
                                LocalAiSettingsScreen(
                                    prefs = prefs,
                                    models = localModels,
                                    memoryTelemetry = memoryTelemetry,
                                    memories = memories,
                                    customProviders = customProviders,
                                    providerTestStatus = uiState.providerTestStatus,
                                    onThemeModeChange = vm::setThemeMode,
                                    onAccentChange = vm::setAccentPalette,
                                    onAppLanguageChange = vm::setAppLanguage,
                                    onRoutingModeChange = vm::setRoutingMode,
                                    onProviderChange = vm::setPreferredProvider,
                                    onLowRamChange = vm::setLowRamMode,
                                    onAiMemoryToggle = vm::setAiMemoryEnabled,
                                    onSaveCustomProvider = vm::saveCustomProvider,
                                    onDeleteCustomProvider = vm::deleteCustomProvider,
                                    onToggleProviderEnabled = vm::toggleProviderEnabled,
                                    onTestCustomProvider = vm::testCustomProvider,
                                    onRunFailoverTest = vm::runFailoverTest,
                                    onDownloadOrResume = vm.modelManager::startOrResumeDownload,
                                    onPauseDownload = vm.modelManager::pauseDownload,
                                    onCancelDownload = vm.modelManager::cancelDownload,
                                    onVerifyModel = vm.modelManager::verifyInstalledModel,
                                    onActivateModel = vm::activateLocalModel,
                                    onDeactivateModel = vm::deactivateLocalModel,
                                    onDeleteModel = vm.modelManager::deleteModel,
                                    onAddMemory = vm::addMemory,
                                    onDeleteMemory = vm::deleteMemory,
                                    onClearMemories = vm::clearAllMemories,
                                    geminiDirectKeyConfigured = uiState.geminiDirectKeyConfigured,
                                    geminiDirectModelId = uiState.geminiDirectModelId,
                                    geminiDiscoveredModels = uiState.geminiDiscoveredModels,
                                    geminiFreeModels = uiState.geminiFreeModels,
                                    geminiTestStatus = uiState.geminiTestStatus,
                                    onSaveGeminiDirectKey = vm::saveGeminiDirectKey,
                                    onSelectGeminiModel = vm::setGeminiDirectModel,
                                    onDiscoverGeminiModels = vm::discoverGeminiModels,
                                    onDiscoverProviderModels = vm::discoverModelsForProvider,
                                    onSelectBestFreeModel = vm::selectBestFreeModel,
                                    onAddProviderFromTemplate = vm::addProviderFromTemplate,
                                    discoveredLocalServers = discoveredLocalServers,
                                    localScanInProgress = localScanInProgress,
                                    onScanLocalServers = vm::scanLocalAiServers,
                                    onConnectLocalServer = vm::connectDiscoveredLocalServer,
                                    onToggleBidirectionalFallback = vm::setAutoFallbackLocalToCloud,
                                    onTextScaleChange = vm::setTextScale,
                                    onEconomyModeChange = vm::setEconomyMode,
                                    onExportPortableProfileJson = vm::exportPortableProfileJson,
                                    onImportPortableProfileJson = vm::importPortableProfileJson,
                                    errorLogsCount = errorLogs.size,
                                    onOpenAbout = { showAboutDialog = true },
                                    onOpenWiki = {
                                        wikiInitialTab = 0
                                        showWikiDialog = true
                                    },
                                    onNotify = { msg -> vm.showBanner(msg) },
                                )
                            }
                        }
                    }
                }
            }
        }

        MfthSplashOverlay(
            visible = showSplash,
            versionName = BuildConfig.VERSION_NAME,
            onDismiss = { showSplash = false },
        )
    }
}
