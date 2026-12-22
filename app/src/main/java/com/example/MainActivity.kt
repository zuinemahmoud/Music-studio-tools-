package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.ai.configureAppCheck
import com.example.domain.model.IntelligenceMode
import com.example.ui.MainViewModel
import com.example.ui.screens.AiDirectorScreen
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
    HOME("home", "Studio", Icons.Rounded.Home, Icons.Outlined.Home),
    DIRECTOR("director", "AI Director", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    WORKSPACE("workspace", "Mixer & Roll", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    SETTINGS("settings", "AI & Theme", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Initialize Firebase App Check with launch intent before Compose/ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Full-bleed edge-to-edge UI
        enableEdgeToEdge()

        setContent {
            val vm: MainViewModel = viewModel()
            val prefs by vm.prefsState.collectAsStateWithLifecycle()

            MelodyLabTheme(
                themeMode = prefs.themeMode,
                accentPalette = prefs.accentPalette,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MelodyLabRootApp(vm = vm)
                }
            }
        }
    }
}

@Composable
private fun MelodyLabRootApp(vm: MainViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: StudioDestination.HOME.route

    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val prefs by vm.prefsState.collectAsStateWithLifecycle()
    val projects by vm.projects.collectAsStateWithLifecycle()
    val memories by vm.memories.collectAsStateWithLifecycle()
    val activities by vm.activities.collectAsStateWithLifecycle()
    val snapshots by vm.snapshots.collectAsStateWithLifecycle()
    val localModels by vm.localModels.collectAsStateWithLifecycle()
    val memoryTelemetry by vm.memoryTelemetry.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val currentStep by vm.currentStep.collectAsStateWithLifecycle()
    val waveform by vm.waveform.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.bannerMessage) {
        val msg = uiState.bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.dismissBanner()
        }
    }

    fun navigateTo(dest: StudioDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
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
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        StudioDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}"),
                            )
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
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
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
                            .widthIn(max = 840.dp),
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
                            )
                        }

                        composable(StudioDestination.WORKSPACE.route) {
                            StudioWorkspaceScreen(
                                uiState = uiState,
                                isPlaying = isPlaying,
                                currentStep = currentStep,
                                waveform = waveform,
                                onTogglePlay = vm::togglePlayback,
                                onBpmChange = vm::updateBpm,
                                onToggleDrumStep = vm::toggleDrumStep,
                                onTogglePianoRollNote = vm::togglePianoRollNote,
                                onAuditionNote = vm::auditionNote,
                                onUpdateWaveform = vm::updateTrackWaveform,
                                onUpdateCutoff = vm::updateTrackCutoff,
                                onUpdateTrackVolume = vm::updateTrackVolume,
                                onToggleTrackMute = vm::toggleTrackMute,
                                onToggleTrackSolo = vm::toggleTrackSolo,
                                onToggleTrackLock = vm::toggleTrackLock,
                                onUpdateMixSidechain = vm::updateMixSidechain,
                                onUpdateMixReverb = vm::updateMixReverb,
                                onUpdateMasteringLufs = vm::updateMasteringTargetLufs,
                                onExportMidi = vm::exportMidi,
                                onExportWav = vm::exportWav,
                                onShareScript = vm::shareScriptIntent,
                            )
                        }

                        composable(StudioDestination.SETTINGS.route) {
                            LocalAiSettingsScreen(
                                prefs = prefs,
                                models = localModels,
                                memoryTelemetry = memoryTelemetry,
                                memories = memories,
                                onThemeModeChange = vm::setThemeMode,
                                onAccentChange = vm::setAccentPalette,
                                onProviderChange = vm::setPreferredProvider,
                                onLowRamChange = vm::setLowRamMode,
                                onAiMemoryToggle = vm::setAiMemoryEnabled,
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
                            )
                        }
                    }
                }
            }
        }
    }
}
