package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.db.MelodyLabDatabase
import com.example.data.db.StudioRepository
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.PreferredAiProvider
import com.example.data.preferences.StudioPreferences
import com.example.data.preferences.StudioPrefsState
import com.example.domain.ai.AiChatMessage
import com.example.domain.ai.AiCriteriaSpec
import com.example.domain.ai.AiMixCritiqueEngine
import com.example.domain.ai.AiMusicDirector
import com.example.domain.ai.AiSectionGenerator
import com.example.domain.ai.AiTextQuickAction
import com.example.domain.ai.BriefParser
import com.example.domain.ai.CritiqueFixId
import com.example.domain.ai.GenreCritiqueProfile
import com.example.domain.ai.CustomApiProviderService
import com.example.domain.ai.DiscoveredLocalServer
import com.example.domain.ai.GeminiDirectClient
import com.example.domain.ai.LocalModelManager
import com.example.domain.ai.LocalServerScanner
import com.example.domain.ai.MusicDirectorCommand
import com.example.domain.ai.AiTransitionGenerator
import com.example.domain.ai.UnifiedAiService
import com.example.domain.audio.ArrangeAudioAndMidiImporter
import com.example.domain.audio.AudioAnalysisReport
import com.example.domain.audio.AudioAndMidiExporter
import com.example.domain.audio.AudioFileDecoder
import com.example.domain.audio.AudioFocusBridge
import com.example.domain.audio.AudioSlice
import com.example.domain.audio.AudioToMidiAnalyzer
import com.example.domain.audio.DspAudioEngine
import com.example.domain.audio.ExportArtifact
import com.example.domain.audio.FreesoundCatalogClient
import com.example.domain.audio.FreesoundSampleResult
import com.example.domain.audio.MicRecorderManager
import com.example.domain.audio.MidiControllerInfo
import com.example.domain.audio.MidiFileImporter
import com.example.domain.audio.MidiHardwareBridge
import com.example.domain.audio.MidiInputCallbacks
import com.example.domain.audio.StudioPlaybackCoordinator
import com.example.domain.audio.TransientAudioSlicer
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.AudioLoopClip
import com.example.domain.model.SongSampleClock
import com.example.domain.creative.LyricsGenerator
import com.example.domain.creative.MusicScriptGenerator
import com.example.domain.creative.SvgCoverGenerator
import com.example.domain.model.AiActivityEntry
import com.example.domain.model.AiEngineStatus
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRole
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.ArpSettings
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.AutopilotStep
import com.example.domain.model.ArrangementSection
import com.example.domain.model.AutopilotStepStatus
import com.example.domain.model.ChordEvent
import com.example.domain.model.CopilotSuggestion
import com.example.domain.model.CoverDesign
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.DrumPatternBank
import com.example.domain.model.DrumPatternRow
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.FilterType
import com.example.domain.model.FreeProviderTemplate
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.LocalModelRuntimeState
import com.example.domain.model.LyricsDocument
import com.example.domain.model.ModMatrixRoute
import com.example.domain.model.MusicProject
import com.example.domain.model.MusicScriptBundle
import com.example.domain.model.NoteEvent
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.PlanValidationReport
import com.example.domain.model.ProjectSnapshot
import com.example.domain.model.RandomCreativeConfig
import com.example.domain.model.SectionType
import com.example.domain.model.SynthPreset
import com.example.domain.model.TrackType
import com.example.domain.model.TranscribedMidiNote
import com.example.domain.diagnostics.StudioErrorEntry
import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.music.AlgorithmicMusicEngine
import com.example.domain.music.CompositionProposal
import com.example.domain.music.CompositionVariantGenerator
import com.example.domain.music.MusicTheory
import com.example.domain.music.OfflineSoundPresetStore
import com.example.domain.arrange.ArrangeCommand
import com.example.domain.arrange.ArrangeCommandExecutor
import com.example.domain.model.ProjectSchemaMigrator
import com.example.domain.profile.CrashRecoveryManager
import com.example.domain.profile.ProjectBundleManager
import com.example.domain.music.SequencerEngine
import com.example.domain.music.SoundPresetBundle
import com.example.domain.music.SoundPresetKind
import com.example.domain.music.SynthPresetLibrary
import com.example.domain.music.UserPresetStore
import com.example.domain.profile.PortableProfileManager
import com.example.domain.security.KeystoreSecretVault
import com.example.domain.wiki.StudioWikiRepository
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.ArrayDeque
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin

data class StudioUiState(
    val currentProject: MusicProject = AlgorithmicMusicEngine.buildDefaultProject(),
    val aiStatus: AiEngineStatus = AiEngineStatus.OFFLINE_MODE,
    val intelligenceMode: IntelligenceMode = IntelligenceMode.AUTOPILOT,
    val promptBrief: String = "Crée-moi un morceau Deep House hypnotique à 124 BPM, en F# minor, avec une basse profonde, des percussions organiques, des synthés analogiques et une progression mélodique évolutive.",
    val autopilotSteps: List<AutopilotStep> = emptyList(),
    val autopilotRunning: Boolean = false,
    val autopilotPaused: Boolean = false,
    val copilotSuggestions: List<CopilotSuggestion> = emptyList(),
    val randomConfig: RandomCreativeConfig = RandomCreativeConfig(),
    val lastValidationReport: PlanValidationReport? = null,
    val compiledCommands: List<MusicDirectorCommand> = emptyList(),
    val rawPlanJsonEditor: String = "",
    val lastExport: ExportArtifact? = null,
    val bannerMessage: String? = null,
    val isErrorBanner: Boolean = false,
    // V2 Studio state
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val activeLyrics: LyricsDocument? = null,
    val activeCover: CoverDesign = CoverDesign(
        id = "cov_default",
        projectId = "proj_default",
        title = "Midnight Pulse",
        subtitle = "Deep House • 124 BPM",
        artist = "Melody Lab",
        album = "Studio Session 01",
    ),
    val scriptBundle: MusicScriptBundle = MusicScriptGenerator.buildBundle(AlgorithmicMusicEngine.buildDefaultProject()),
    val transcribedNotes: List<TranscribedMidiNote> = emptyList(),
    val audioAnalysisReport: AudioAnalysisReport? = null,
    val isTranscribingAudio: Boolean = false,
    val patternClipboardLabel: String? = null,
    val autoSaveLabel: String = "Synced locally",
    val isGeneratingCreativeAi: Boolean = false,
    val providerTestStatus: String? = null,
    // V2.3.0 Studio state
    val compositionProposals: List<CompositionProposal> = emptyList(),
    val harmonicReport: MusicTheory.HarmonicCoherenceReport? = null,
    val geminiDirectKeyConfigured: Boolean = false,
    val geminiDirectModelId: String = GeminiDirectClient.DEFAULT_MODEL,
    val geminiDiscoveredModels: List<String> = emptyList(),
    val geminiFreeModels: List<String> = emptyList(),
    val geminiTestStatus: String? = null,
    val freesoundKeyConfigured: Boolean = false,
    val freesoundResults: List<FreesoundSampleResult> = emptyList(),
    val freesoundSearching: Boolean = false,
    val freesoundStatus: String? = null,
    val sampleCacheSizeBytes: Long = 0L,
    val exportBitDepth: Int = 24,
    val lastStemExports: List<ExportArtifact> = emptyList(),
    // Suno-style Metric/Score/Script Criteria & AI Ideas
    val criteriaSpec: AiCriteriaSpec = AiCriteriaSpec(),
    val aiQuickIdeas: List<String> = emptyList(),
    val aiSuggestedActions: List<String> = emptyList(),
    // V2.6 Multi-step Undo Stack, Transient Audio Slicer & Background Media Service
    val undoHistoryLabels: List<String> = emptyList(),
    val redoHistoryLabels: List<String> = emptyList(),
    val slicedAudioName: String? = null,
    val slicedAudioRate: Int = DspAudioEngine.SAMPLE_RATE,
    val audioSlices: List<AudioSlice> = emptyList(),
    val slicedWaveformPeaks: List<Float> = emptyList(),
    val isSlicingAudio: Boolean = false,
    val backgroundPlaybackActive: Boolean = false,
    val crashRecoveryNotice: String? = null,
    // Lot 3 Arrangeur editing & BPM warning state
    val audioBpmWarningMessage: String? = null,
    val editingArrangeBlockId: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val prefs = StudioPreferences(context)
    private val repository = StudioRepository(MelodyLabDatabase.getInstance(context).dao())
    private val customApiService = CustomApiProviderService()
    private val geminiDirectClient = GeminiDirectClient()
    private val freesoundClient = FreesoundCatalogClient()
    private val director = AiMusicDirector(
        customApiService = customApiService,
        geminiDirectClient = geminiDirectClient,
    )
    val modelManager = LocalModelManager(context)
    val audioEngine = DspAudioEngine()
    val micRecorder = MicRecorderManager(context)
    val secretVault = KeystoreSecretVault(context)
    val userPresetStore = UserPresetStore(context)
    val soundPresetStore = OfflineSoundPresetStore(context)
    val crashRecovery = CrashRecoveryManager(context)
    private val localServerScanner = LocalServerScanner()
    val unifiedAiService = UnifiedAiService(customApiService, geminiDirectClient)
    private val audioFocusBridge = AudioFocusBridge(
        context = context,
        onPauseRequested = { audioEngine.stop() },
        onDuckChange = { ducked -> audioEngine.focusDuckGain = if (ducked) 0.28f else 1.0f },
    )
    private var patternClipboardBank: DrumPatternBank? = null

    private companion object {
        const val GEMINI_DIRECT_KEY_ALIAS = "gemini_direct_api_key"
        const val FREESOUND_KEY_ALIAS = "freesound_api_token"
    }

    private data class UndoRecord(
        val label: String,
        val project: MusicProject,
        val timestampMs: Long = System.currentTimeMillis(),
        val coalesceKey: String? = null,
    )

    private val undoStack = ArrayDeque<UndoRecord>()
    private val redoStack = ArrayDeque<UndoRecord>()
    private var autoSaveJob: Job? = null
    private var lastPersistedProjectId: String? = null
    private val tapTempoTimestamps = ArrayDeque<Long>()

    private val defaultProject = ProjectSchemaMigrator.migrateToLatest(AlgorithmicMusicEngine.buildDefaultProject())
    private val _uiState = MutableStateFlow(
        StudioUiState(
            currentProject = defaultProject,
            autopilotSteps = director.defaultAutopilotSteps(),
            activeCover = CoverDesign(
                id = "cov_${defaultProject.id}",
                projectId = defaultProject.id,
                title = defaultProject.title,
                subtitle = "${defaultProject.genre} • ${defaultProject.bpm} BPM • ${defaultProject.rootKey.displayName} ${defaultProject.scale.displayName}",
                artist = "Melody Lab",
                album = "V2 Session",
            ),
            scriptBundle = MusicScriptGenerator.buildBundle(defaultProject),
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val prefsState: StateFlow<StudioPrefsState> = prefs.prefsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = StudioPrefsState(),
    )

    val projects: StateFlow<List<MusicProject>> = repository.projectsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val memories: StateFlow<List<AiMemoryPreference>> = repository.memoriesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val activities: StateFlow<List<AiActivityEntry>> = repository.activitiesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val savedLyrics: StateFlow<List<LyricsDocument>> = repository.lyricsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val savedCovers: StateFlow<List<CoverDesign>> = repository.coversFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val customProviders: StateFlow<List<CustomAiProvider>> = repository.providersFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val samples: StateFlow<List<AudioSampleItem>> = repository.samplesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _activeProjectId = MutableStateFlow(_uiState.value.currentProject.id)
    val snapshots: StateFlow<List<ProjectSnapshot>> = _activeProjectId
        .flatMapLatest { id -> repository.observeSnapshots(id) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    val localModels: StateFlow<List<LocalModelRuntimeState>> = modelManager.models
    val memoryTelemetry: StateFlow<DeviceMemoryTelemetry> = modelManager.memoryTelemetry
    val isPlaying: StateFlow<Boolean> = audioEngine.isPlaying
    val currentStep: StateFlow<Int> = audioEngine.currentStep
    val activeChainSlot: StateFlow<PatternSlot> = audioEngine.activeChainSlot
    val activeArrangementLabel: StateFlow<String?> = audioEngine.activeArrangementLabel
    val playheadBar: StateFlow<Int> = audioEngine.playheadBar
    val playheadSample: StateFlow<Long> = audioEngine.playheadSample
    val waveform: StateFlow<FloatArray> = audioEngine.waveform
    val peakLevel: StateFlow<Float> = audioEngine.peakLevel
    val isClipping: StateFlow<Boolean> = audioEngine.isClipping
    val sidechainGainReduction: StateFlow<Float> = audioEngine.sidechainGainReduction
    val sidechainGainReductionDb: StateFlow<Float> = audioEngine.sidechainGainReductionDb
    val trackPeakLevels: StateFlow<Map<String, Float>> = audioEngine.trackPeakLevels
    val spectrumBands: StateFlow<FloatArray> = audioEngine.spectrumBands
    val stereoCorrelation: StateFlow<Float> = audioEngine.stereoCorrelation
    val lufsEstimate: StateFlow<Float> = audioEngine.lufsEstimate
    val compGainReductionDb: StateFlow<Float> = audioEngine.compGainReductionDb
    val micIsRecording: StateFlow<Boolean> = micRecorder.isRecording
    val micInputLevel: StateFlow<Float> = micRecorder.inputLevel
    val micRecordedMs: StateFlow<Int> = micRecorder.recordedMs

    private val _countInBeat = MutableStateFlow(0)
    val countInBeat: StateFlow<Int> = _countInBeat.asStateFlow()

    private val _isRecordingAudioLoop = MutableStateFlow(false)
    val isRecordingAudioLoop: StateFlow<Boolean> = _isRecordingAudioLoop.asStateFlow()

    private val midiBridge = MidiHardwareBridge(context, object : MidiInputCallbacks {
        override fun onNoteOn(midiNote: Int, velocity: Float) {
            val track = _uiState.value.currentProject.tracks.firstOrNull { it.type == _midiTargetTrack.value } ?: return
            val vel = velocity.coerceIn(0.1f, 1f)
            if (_midiArmLiveRecord.value) {
                recordLiveNote(_midiTargetTrack.value, midiNote, (vel * 127f).toInt(), true, true)
            } else {
                audioEngine.auditionNote(midiNote, track.preset.waveform)
            }
        }

        override fun onNoteOff(midiNote: Int) {}

        override fun onControlChange(controller: Int, valueNormalized: Float) {
            if (controller == 74) {
                val cutoff = (40.0 + valueNormalized * 9960.0).toFloat().coerceIn(40f, 10000f)
                updateTrackCutoff(_midiTargetTrack.value, cutoff)
            }
        }

        override fun onPitchBend(bendNormalized: Float) {}
    })

    val midiSupported: StateFlow<Boolean> = midiBridge.isSupported
    val midiDevices: StateFlow<List<MidiControllerInfo>> = midiBridge.devices
    val midiConnectedName: StateFlow<String?> = midiBridge.connectedDeviceName
    val midiLastActivity: StateFlow<String> = midiBridge.lastActivityLabel

    private val _midiTargetTrack = MutableStateFlow(TrackType.MAIN_MELODY)
    val midiTargetTrack: StateFlow<TrackType> = _midiTargetTrack.asStateFlow()

    private val _midiArmLiveRecord = MutableStateFlow(false)
    val midiArmLiveRecord: StateFlow<Boolean> = _midiArmLiveRecord.asStateFlow()

    private val _critiqueProfile = MutableStateFlow(GenreCritiqueProfile.AUTO)
    val critiqueProfile: StateFlow<GenreCritiqueProfile> = _critiqueProfile.asStateFlow()

    val userPresets: StateFlow<List<SynthPreset>> = userPresetStore.userPresets
    val favoritePresetIds: StateFlow<Set<String>> = userPresetStore.favoriteIds
    val soundPresets: StateFlow<List<SoundPresetBundle>> = soundPresetStore.presets
    val favoriteSoundPresetIds: StateFlow<Set<String>> = soundPresetStore.favoriteIds
    val chatHistory: StateFlow<List<AiChatMessage>> = unifiedAiService.history
    val aiStreamingDraft: StateFlow<String> = unifiedAiService.streamingDraft
    val aiChatBusy: StateFlow<Boolean> = unifiedAiService.isBusy
    val errorLogs: StateFlow<List<StudioErrorEntry>> = StudioErrorLogger.entries

    private val _discoveredLocalServers = MutableStateFlow<List<DiscoveredLocalServer>>(emptyList())
    val discoveredLocalServers: StateFlow<List<DiscoveredLocalServer>> = _discoveredLocalServers.asStateFlow()

    private val _localScanInProgress = MutableStateFlow(false)
    val localScanInProgress: StateFlow<Boolean> = _localScanInProgress.asStateFlow()

    private var autopilotJob: Job? = null
    private var aiChatJob: Job? = null

    init {
        viewModelScope.launch {
            val bootPrefs = runCatching { prefs.prefsFlow.first() }.getOrDefault(StudioPrefsState())
            val savedById = bootPrefs.lastProjectId?.takeIf { it.isNotBlank() }?.let { id ->
                runCatching { repository.getProjectById(id) }.getOrNull()
            }
            val latestStored = savedById ?: runCatching { repository.projectsFlow.first().firstOrNull() }.getOrNull()
            val recoveryCandidate = crashRecovery.inspectRecoveryCandidate()
            val useRecovered = recoveryCandidate != null && (latestStored == null || recoveryCandidate.savedAtMs >= latestStored.updatedAtMs)
            val restoredFromDb = latestStored != null || useRecovered
            val rawInitial = when {
                useRecovered -> recoveryCandidate.project
                latestStored != null -> latestStored
                else -> _uiState.value.currentProject
            }
            val initialProject = ProjectSchemaMigrator.migrateToLatest(rawInitial)

            if (restoredFromDb) {
                audioEngine.updateProject(initialProject)
                _activeProjectId.value = initialProject.id
                if (useRecovered) {
                    runCatching { repository.saveProject(initialProject) }
                }
            }

            val plan = BriefParser.parseToPlan(initialProject.promptBrief)
            val report = director.validator.validatePlanObject(plan, "Initial Studio Boot")
            val cmds = report.sanitizedPlan?.let { MusicDirectorCommand.compileFromValidatedPlan(it) }.orEmpty()
            val seedLyrics = LyricsGenerator.generate(
                projectId = initialProject.id,
                title = initialProject.title,
                language = "Français",
                topic = "la lumière nocturne",
                emotion = "Hypnotic",
                genre = initialProject.genre,
                rhymeScheme = "AABB",
                bpm = initialProject.bpm,
                complexity = "Balanced",
                seed = 42L,
            )
            _uiState.update {
                it.copy(
                    currentProject = initialProject,
                    promptBrief = initialProject.promptBrief.ifBlank { it.promptBrief },
                    copilotSuggestions = director.generateCopilotSuggestions(initialProject, samples.value),
                    lastValidationReport = report,
                    compiledCommands = cmds,
                    rawPlanJsonEditor = report.rawJsonPreview,
                    activeLyrics = seedLyrics,
                    scriptBundle = MusicScriptGenerator.buildBundle(initialProject),
                    activeCover = it.activeCover.copy(
                        projectId = initialProject.id,
                        title = initialProject.title,
                        subtitle = "${initialProject.genre} • ${initialProject.bpm} BPM • ${initialProject.rootKey.displayName} ${initialProject.scale.displayName}",
                    ),
                    harmonicReport = MusicTheory.validateHarmonicCoherence(initialProject),
                    compositionProposals = CompositionVariantGenerator.generateBatch(initialProject, initialProject.randomSeed),
                    geminiDirectKeyConfigured = secretVault.hasSecret(GEMINI_DIRECT_KEY_ALIAS),
                    freesoundKeyConfigured = secretVault.hasSecret(FREESOUND_KEY_ALIAS),
                    sampleCacheSizeBytes = freesoundClient.getCacheSizeBytes(context),
                    aiQuickIdeas = report.sanitizedPlan?.creativeIdeas ?: plan.creativeIdeas,
                    aiSuggestedActions = report.sanitizedPlan?.suggestedQuickActions ?: plan.suggestedQuickActions,
                    crashRecoveryNotice = if (useRecovered) {
                        "Session récupérée après fermeture inattendue : ${initialProject.title}"
                    } else null,
                )
            }
            if (!restoredFromDb) {
                repository.saveProject(initialProject)
                prefs.setLastProjectId(initialProject.id)
                repository.saveSnapshot(initialProject, "v2.3 Baseline", "Initial Melody Lab V2.3 Session", "Offline Engine")
            }
            repository.logActivity(
                AiActivityEntry(
                    id = "boot_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.DECISION_ENGINE,
                    title = if (restoredFromDb) "Session restaurée : ${initialProject.title}" else "AI Music Director V2 ready (Offline-First)",
                    detail = "13-voice 16/32/64-step sequencer • Schema validator • Creative Studio armed",
                    sourceLabel = "System",
                )
            )
            if (repository.memoriesFlow.first().isEmpty()) {
                repository.upsertMemory(AiMemoryPreference("mem_style", "Style", "Preferred Genre", "Deep House"))
                repository.upsertMemory(AiMemoryPreference("mem_bpm", "Tempo", "Target BPM", "124 BPM"))
                repository.upsertMemory(AiMemoryPreference("mem_key", "Harmony", "Favorite Key", "F# Minor"))
            }
        }
        viewModelScope.launch {
            prefs.prefsFlow.collect { p ->
                audioEngine.economyMode = p.economyMode
                modelManager.refreshCatalogState(p.activeLocalModelId)
                val effectiveStatus = computeAiStatus(p)
                _uiState.update { it.copy(aiStatus = effectiveStatus, intelligenceMode = p.intelligenceMode) }
            }
        }
        StudioPlaybackCoordinator.callbacks = object : StudioPlaybackCoordinator.TransportCallbacks {
            override fun onMediaPlay() {
                if (!audioEngine.isPlaying.value) togglePlayback()
            }

            override fun onMediaPause() {
                if (audioEngine.isPlaying.value) togglePlayback()
            }

            override fun onMediaStop() {
                audioEngine.stop()
                audioFocusBridge.abandonFocusAndUnregister()
                _uiState.update { it.copy(backgroundPlaybackActive = false) }
            }

            override fun onMediaNextPattern() {
                val slots = PatternSlot.entries
                val nextIdx = (slots.indexOf(_uiState.value.currentProject.activePatternSlot) + 1) % slots.size
                selectPatternSlot(slots[nextIdx])
            }

            override fun onMediaPrevPattern() {
                val slots = PatternSlot.entries
                val curIdx = slots.indexOf(_uiState.value.currentProject.activePatternSlot).coerceAtLeast(0)
                val prevIdx = (curIdx - 1 + slots.size) % slots.size
                selectPatternSlot(slots[prevIdx])
            }
        }
        viewModelScope.launch {
            audioEngine.isPlaying.collect { playing ->
                val proj = _uiState.value.currentProject
                StudioPlaybackCoordinator.updateMetadata(
                    title = proj.title,
                    genre = proj.genre,
                    bpm = proj.bpm,
                    slotLabel = audioEngine.activeChainSlot.value.label,
                    isPlaying = playing,
                )
                if (!playing) audioFocusBridge.abandonFocusAndUnregister()
            }
        }
    }

    private fun computeAiStatus(p: StudioPrefsState): AiEngineStatus {
        val hasEnabledCustom = customProviders.value.any { it.enabled }
        val hasGeminiKey = secretVault.hasSecret(GEMINI_DIRECT_KEY_ALIAS)
        return when {
            p.routingMode == AiRoutingMode.OFFLINE || p.preferredProvider == PreferredAiProvider.ALGORITHMIC_ONLY -> AiEngineStatus.OFFLINE_MODE
            (hasEnabledCustom || hasGeminiKey) && p.routingMode in listOf(
                AiRoutingMode.ONLINE,
                AiRoutingMode.HYBRID,
                AiRoutingMode.CLOUD_FIRST,
                AiRoutingMode.BEST_AVAILABLE,
            ) -> AiEngineStatus.CLOUD_AI_ACTIVE
            p.preferredProvider == PreferredAiProvider.CLOUD_GEMINI -> AiEngineStatus.CLOUD_AI_ACTIVE
            modelManager.isNativeRuntimeBundled && p.activeLocalModelId != null -> AiEngineStatus.LOCAL_AI_ACTIVE
            else -> AiEngineStatus.OFFLINE_MODE
        }
    }

    fun showBanner(message: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessage = message, isErrorBanner = isError) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null, isErrorBanner = false) }
    }

    // --- Multi-Step Coalescing Undo / Redo ---
    private fun currentUndoLabels(): List<String> = undoStack.toList().asReversed().map { it.label }
    private fun currentRedoLabels(): List<String> = redoStack.toList().asReversed().map { it.label }

    private fun pushUndo(
        snapshot: MusicProject,
        label: String = "Édition Studio",
        coalesceKey: String? = null,
    ) {
        val now = System.currentTimeMillis()
        if (coalesceKey != null && undoStack.isNotEmpty()) {
            val top = undoStack.last()
            if (top.coalesceKey == coalesceKey && (now - top.timestampMs) < 650L) {
                // Keep original pre-drag snapshot, refresh timestamp and label cleanly
                undoStack.removeLast()
                undoStack.addLast(top.copy(label = label, timestampMs = now))
                redoStack.clear()
                return
            }
        }
        // Unlimited undo history depth per Lot 3
        undoStack.addLast(UndoRecord(label = label, project = snapshot, timestampMs = now, coalesceKey = coalesceKey))
        redoStack.clear()
    }

    fun undo() = undoSteps(1)

    fun undoSteps(steps: Int) {
        if (undoStack.isEmpty() || steps <= 0) return
        val count = steps.coerceAtMost(undoStack.size)
        var target = _uiState.value.currentProject
        var lastLabel = ""
        repeat(count) {
            val popped = undoStack.removeLast()
            redoStack.addLast(UndoRecord(label = popped.label, project = target))
            target = popped.project
            lastLabel = popped.label
        }
        audioEngine.updateProject(target)
        val lang = prefsState.value.appLanguage
        _uiState.update {
            it.copy(
                currentProject = target,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoHistoryLabels = currentUndoLabels(),
                redoHistoryLabels = currentRedoLabels(),
                scriptBundle = MusicScriptGenerator.buildBundle(target),
                harmonicReport = MusicTheory.validateHarmonicCoherence(target),
                copilotSuggestions = director.generateCopilotSuggestions(target, samples.value),
                audioBpmWarningMessage = ArrangeAudioAndMidiImporter.detectAudioBpmMismatchMessage(target, lang == AppLanguage.FR),
                bannerMessage = if (count > 1) {
                    if (lang == AppLanguage.FR) "$count étapes annulées ($lastLabel)" else "Undid $count steps ($lastLabel)"
                } else {
                    if (lang == AppLanguage.FR) "Annulé : $lastLabel" else "Undid: $lastLabel"
                },
                isErrorBanner = false,
            )
        }
        viewModelScope.launch { repository.saveProject(target) }
    }

    fun redo() = redoSteps(1)

    fun redoSteps(steps: Int) {
        if (redoStack.isEmpty() || steps <= 0) return
        val count = steps.coerceAtMost(redoStack.size)
        var target = _uiState.value.currentProject
        var lastLabel = ""
        repeat(count) {
            val popped = redoStack.removeLast()
            undoStack.addLast(UndoRecord(label = popped.label, project = target))
            target = popped.project
            lastLabel = popped.label
        }
        audioEngine.updateProject(target)
        val lang = prefsState.value.appLanguage
        _uiState.update {
            it.copy(
                currentProject = target,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoHistoryLabels = currentUndoLabels(),
                redoHistoryLabels = currentRedoLabels(),
                scriptBundle = MusicScriptGenerator.buildBundle(target),
                harmonicReport = MusicTheory.validateHarmonicCoherence(target),
                copilotSuggestions = director.generateCopilotSuggestions(target, samples.value),
                audioBpmWarningMessage = ArrangeAudioAndMidiImporter.detectAudioBpmMismatchMessage(target, lang == AppLanguage.FR),
                bannerMessage = if (count > 1) {
                    if (lang == AppLanguage.FR) "$count étapes rétablies ($lastLabel)" else "Redid $count steps ($lastLabel)"
                } else {
                    if (lang == AppLanguage.FR) "Rétabli : $lastLabel" else "Redid: $lastLabel"
                },
                isErrorBanner = false,
            )
        }
        viewModelScope.launch { repository.saveProject(target) }
    }

    // --- Transport & DSP Audio + Background Lockscreen Service ---
    fun togglePlayback() {
        val proj = _uiState.value.currentProject
        if (audioEngine.isPlaying.value) {
            audioEngine.stop()
            audioFocusBridge.abandonFocusAndUnregister()
            StudioPlaybackCoordinator.updateMetadata(proj.title, proj.genre, proj.bpm, proj.activePatternSlot.label, false)
            if (_uiState.value.backgroundPlaybackActive) {
                StudioPlaybackCoordinator.startOrUpdateForeground(context)
            }
        } else {
            audioEngine.economyMode = prefsState.value.economyMode
            audioFocusBridge.requestFocusAndRegister()
            audioEngine.start(proj)
            StudioPlaybackCoordinator.updateMetadata(proj.title, proj.genre, proj.bpm, proj.activePatternSlot.label, true)
            if (_uiState.value.backgroundPlaybackActive) {
                StudioPlaybackCoordinator.startOrUpdateForeground(context)
            }
        }
    }

    fun setBackgroundPlaybackEnabled(enabled: Boolean) {
        val proj = _uiState.value.currentProject
        _uiState.update { it.copy(backgroundPlaybackActive = enabled) }
        StudioPlaybackCoordinator.updateMetadata(
            title = proj.title,
            genre = proj.genre,
            bpm = proj.bpm,
            slotLabel = proj.activePatternSlot.label,
            isPlaying = audioEngine.isPlaying.value,
        )
        if (enabled) {
            StudioPlaybackCoordinator.startOrUpdateForeground(context)
            val lang = prefsState.value.appLanguage
            showBanner(
                if (lang == AppLanguage.FR) "Contrôles écran verrouillé & lecture arrière-plan activés."
                else "Background & lockscreen media controls active."
            )
        } else {
            StudioPlaybackCoordinator.stopForeground(context)
        }
    }

    fun auditionNote(midiNote: Int, waveform: OscillatorWaveform) {
        audioEngine.auditionNote(midiNote, waveform)
    }

    fun auditionChord(midiNotes: List<Int>, waveform: OscillatorWaveform = OscillatorWaveform.SAW) {
        audioEngine.auditionChord(midiNotes, waveform)
    }

    fun auditionDrum(voice: DrumVoice, gain: Float = 0.85f, pan: Float = 0f) {
        audioEngine.auditionDrum(voice, gain, pan)
    }

    fun updateBpm(bpm: Int) {
        val safe = bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        mutateProject(
            saveSnapshot = false,
            recordUndo = true,
            undoLabel = "BPM -> $safe",
            coalesceKey = "bpm",
        ) { p ->
            val updated = p.copy(bpm = safe)
            updated.copy(script = AlgorithmicMusicEngine.generateMusicScript(updated))
        }
        val lang = prefsState.value.appLanguage
        val warn = ArrangeAudioAndMidiImporter.detectAudioBpmMismatchMessage(
            _uiState.value.currentProject,
            lang == AppLanguage.FR,
        )
        _uiState.update { it.copy(audioBpmWarningMessage = warn) }
    }

    fun dismissAudioBpmWarning() {
        _uiState.update { it.copy(audioBpmWarningMessage = null) }
    }

    // --- V2 Advanced Drum Sequencer (16/32/64 steps, Pattern A/B/C/D, 13 voices) ---
    private fun ensureBank(project: MusicProject, slot: PatternSlot = project.activePatternSlot): DrumPatternBank {
        val existing = project.patternBanks.firstOrNull { it.slot == slot }
        if (existing != null && existing.rows.size == DrumVoice.entries.size) {
            return if (existing.stepCount == project.sequencerStepCount) existing
            else existing.copy(
                stepCount = project.sequencerStepCount,
                rows = existing.rows.map { SequencerEngine.resizeRow(it, project.sequencerStepCount) },
            )
        }
        // Fallback: build from groove preset seeded with existing drum track rows
        val presetName = when (slot) {
            PatternSlot.B -> "UK Garage 2-Step"
            PatternSlot.C -> "Afro House"
            PatternSlot.D -> "Breakbeat"
            else -> "Deep House"
        }
        val base = SequencerEngine.buildPresetBank(presetName, slot, project.sequencerStepCount)
        if (slot == PatternSlot.A) {
            val legacyByVoice = project.tracks.filter { it.type.isPercussive }.flatMap { it.drumRows }.associateBy { it.voice }
            val merged = base.rows.map { row ->
                legacyByVoice[row.voice]?.let { SequencerEngine.resizeRow(it, project.sequencerStepCount) } ?: row
            }
            return base.copy(rows = merged)
        }
        return base
    }

    private fun commitBankUpdate(project: MusicProject, updatedBank: DrumPatternBank): MusicProject {
        val others = project.patternBanks.filterNot { it.slot == updatedBank.slot }
        val nextBanks = (others + updatedBank).sortedBy { it.slot.ordinal }
        val syncTracks = project.tracks.map { trk ->
            when (trk.type) {
                TrackType.DRUMS -> trk.copy(drumRows = updatedBank.rows.filter { it.voice.group in listOf("Core", "Hats", "Cymbals", "Toms") })
                TrackType.PERCUSSIONS -> trk.copy(drumRows = updatedBank.rows.filter { it.voice.group == "Perc" })
                else -> trk
            }
        }
        return project.copy(
            sequencerStepCount = updatedBank.stepCount,
            patternBanks = nextBanks,
            tracks = syncTracks,
        )
    }

    fun setSequencerStepCount(stepCount: Int) {
        val safe = SequencerEngine.sanitizeStepCount(stepCount)
        mutateProject(saveSnapshot = false) { p ->
            val currentBank = ensureBank(p)
            val resizedBanks = PatternSlot.entries.map { slot ->
                val b = p.patternBanks.firstOrNull { it.slot == slot } ?: ensureBank(p, slot)
                b.copy(
                    stepCount = safe,
                    rows = b.rows.map { SequencerEngine.resizeRow(it, safe) },
                )
            }
            val updatedActive = resizedBanks.first { it.slot == currentBank.slot }
            commitBankUpdate(p.copy(sequencerStepCount = safe, patternBanks = resizedBanks), updatedActive)
        }
        showBanner("Sequencer resized to $safe steps.")
    }

    fun selectPatternSlot(slot: PatternSlot) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            val target = ensureBank(p, slot)
            commitBankUpdate(p.copy(activePatternSlot = slot), target)
        }
    }

    fun applyGroovePreset(presetName: String) {
        mutateProject(saveSnapshot = true) { p ->
            val bank = SequencerEngine.buildPresetBank(presetName, p.activePatternSlot, p.sequencerStepCount)
            commitBankUpdate(p, bank)
        }
        showBanner("Loaded '$presetName' groove into Pattern ${uiState.value.currentProject.activePatternSlot.label}.")
    }

    fun toggleDrumStep(voice: DrumVoice, stepIndex: Int) {
        val isoBlockId = _uiState.value.editingArrangeBlockId
        mutateProject(saveSnapshot = false) { p ->
            val isoBlock = isoBlockId?.let { id ->
                p.arrangeBlocks.firstOrNull {
                    it.id == id && it.linkedGroupId == null && it.inlineDrumSteps.isNotEmpty()
                }
            }
            if (isoBlock != null) {
                val nextDrumRows = isoBlock.inlineDrumSteps.map { row ->
                    if (row.voice != voice || row.locked) row
                    else {
                        val details = row.normalizedDetails(p.sequencerStepCount).toMutableList()
                        if (stepIndex in details.indices) {
                            val cur = details[stepIndex]
                            details[stepIndex] = cur.copy(active = !cur.active)
                        }
                        row.copy(
                            steps = details.map { it.active },
                            accentVelocity = details.map { it.velocity },
                            stepDetails = details,
                        )
                    }
                }
                p.copy(
                    arrangeBlocks = p.arrangeBlocks.map { blk ->
                        if (blk.id == isoBlock.id) blk.copy(inlineDrumSteps = nextDrumRows) else blk
                    }
                )
            } else {
                val bank = ensureBank(p)
                val nextRows = bank.rows.map { row ->
                    if (row.voice != voice || row.locked) row
                    else {
                        val details = row.normalizedDetails(bank.stepCount).toMutableList()
                        if (stepIndex in details.indices) {
                            val cur = details[stepIndex]
                            details[stepIndex] = cur.copy(active = !cur.active)
                        }
                        row.copy(
                            steps = details.map { it.active },
                            accentVelocity = details.map { it.velocity },
                            stepDetails = details,
                        )
                    }
                }
                commitBankUpdate(p, bank.copy(rows = nextRows))
            }
        }
    }

    fun updateStepDetail(voice: DrumVoice, stepIndex: Int, detail: DrumStepDetail) {
        mutateProject(
            saveSnapshot = false,
            recordUndo = true,
            undoLabel = "Step ${voice.label} #${stepIndex + 1}",
            coalesceKey = "step_${voice.name}_$stepIndex",
        ) { p ->
            val bank = ensureBank(p)
            val nextRows = bank.rows.map { row ->
                if (row.voice != voice || row.locked) row
                else {
                    val details = row.normalizedDetails(bank.stepCount).toMutableList()
                    if (stepIndex in details.indices) details[stepIndex] = detail
                    row.copy(
                        steps = details.map { it.active },
                        accentVelocity = details.map { it.velocity },
                        stepDetails = details,
                    )
                }
            }
            commitBankUpdate(p, bank.copy(rows = nextRows))
        }
    }

    private fun transformDrumRow(voice: DrumVoice, fn: (DrumPatternRow) -> DrumPatternRow) {
        mutateProject(saveSnapshot = false) { p ->
            val bank = ensureBank(p)
            val nextRows = bank.rows.map { row ->
                if (row.voice == voice && !row.locked) fn(row) else row
            }
            commitBankUpdate(p, bank.copy(rows = nextRows))
        }
    }

    fun applyEuclidean(voice: DrumVoice, pulses: Int, rotation: Int = 0) {
        transformDrumRow(voice) { SequencerEngine.applyEuclidean(it, pulses, rotation) }
    }

    fun reverseDrumRow(voice: DrumVoice) {
        transformDrumRow(voice) { SequencerEngine.reverseRow(it) }
    }

    fun shiftDrumRow(voice: DrumVoice, delta: Int) {
        transformDrumRow(voice) { SequencerEngine.shiftRow(it, delta) }
    }

    fun duplicateFirstBar(voice: DrumVoice) {
        transformDrumRow(voice) { SequencerEngine.duplicateFirstBar(it) }
    }

    fun clearDrumRow(voice: DrumVoice) {
        val steps = _uiState.value.currentProject.sequencerStepCount
        transformDrumRow(voice) { SequencerEngine.buildEmptyRow(voice, steps) }
    }

    fun toggleDrumRowMute(voice: DrumVoice) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            val bank = ensureBank(p)
            commitBankUpdate(p, bank.copy(rows = bank.rows.map { if (it.voice == voice) it.copy(muted = !it.muted) else it }))
        }
    }

    fun toggleDrumRowSolo(voice: DrumVoice) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            val bank = ensureBank(p)
            commitBankUpdate(p, bank.copy(rows = bank.rows.map { if (it.voice == voice) it.copy(solo = !it.solo) else it }))
        }
    }

    fun toggleDrumRowLock(voice: DrumVoice) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            val bank = ensureBank(p)
            commitBankUpdate(p, bank.copy(rows = bank.rows.map { if (it.voice == voice) it.copy(locked = !it.locked) else it }))
        }
    }

    fun humanizeBank() {
        val seed = System.currentTimeMillis()
        mutateProject(saveSnapshot = false) { p ->
            val bank = ensureBank(p)
            val amt = p.humanizeAmount.coerceIn(0.15f, 0.8f)
            val nextRows = bank.rows.mapIndexed { idx, row ->
                if (row.locked) row else SequencerEngine.humanizeRow(row, amt, seed + idx)
            }
            commitBankUpdate(p.copy(humanizeAmount = amt), bank.copy(rows = nextRows))
        }
        showBanner("Applied groove humanization (velocity & micro-timing).")
    }

    fun applyFillToBank() {
        mutateProject(saveSnapshot = false) { p ->
            val filled = SequencerEngine.applyFillToLastBeat(ensureBank(p))
            commitBankUpdate(p, filled)
        }
        showBanner("Added snare/tom fill roll on final beat.")
    }

    fun saveCurrentDrumPreset(name: String) {
        val clean = name.trim().ifBlank { "Custom ${uiState.value.currentProject.genre} Kit" }
        val p = _uiState.value.currentProject
        val bank = ensureBank(p)
        viewModelScope.launch {
            repository.saveDrumPreset(clean, p.genre, bank)
            showBanner("Saved drum preset '$clean'.")
        }
    }

    fun updatePatternChain(chain: List<PatternSlot>) {
        if (chain.isEmpty()) return
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(patternChain = chain) }
    }

    fun setPatternChainEnabled(enabled: Boolean) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(patternChainEnabled = enabled) }
        showBanner(if (enabled) "Pattern chain playback enabled." else "Single-pattern loop active.")
    }

    fun setPatternChainRepeats(repeats: Int) {
        val safe = repeats.coerceIn(1, 8)
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(patternChainRepeats = safe) }
    }

    fun setArrangementPlaybackEnabled(enabled: Boolean) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(arrangementPlaybackEnabled = enabled) }
        showBanner(if (enabled) "Arrangement mode active (follows section energy & active tracks)." else "Direct sequencer mode active.")
    }

    fun setMasterGain(gain: Float) {
        val safe = gain.coerceIn(0.2f, 1.8f)
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(masterGain = safe) }
    }

    fun setLoopRegion(startStep: Int, endStep: Int) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Zone boucle", coalesceKey = "loop_region") { p ->
            val maxSteps = p.sequencerStepCount.coerceIn(16, 64)
            val s = startStep.coerceIn(0, maxSteps - 1)
            val e = endStep.coerceIn(s + 1, maxSteps)
            p.copy(loopStartStep = s, loopEndStep = e)
        }
    }

    fun copyCurrentPatternSlot() {
        val p = _uiState.value.currentProject
        val bank = ensureBank(p, p.activePatternSlot)
        patternClipboardBank = bank
        _uiState.update { it.copy(patternClipboardLabel = "Slot ${p.activePatternSlot.label} (${bank.stepCount} st)") }
        showBanner("Copied Pattern ${p.activePatternSlot.label} to clipboard.")
    }

    fun pasteClipboardToCurrentSlot() {
        val clip = patternClipboardBank ?: run {
            showBanner("Copy a pattern slot first.", isError = true)
            return
        }
        mutateProject(saveSnapshot = true) { p ->
            val targetSlot = p.activePatternSlot
            val pasted = clip.copy(
                slot = targetSlot,
                stepCount = p.sequencerStepCount,
                rows = clip.rows.map { SequencerEngine.resizeRow(it, p.sequencerStepCount) },
            )
            commitBankUpdate(p, pasted)
        }
        showBanner("Pasted clipboard into Pattern ${_uiState.value.currentProject.activePatternSlot.label}.")
    }

    // --- V2 Piano Roll & Audio-to-MIDI (Monophonic) ---
    fun togglePianoRollNote(trackType: TrackType, midiNote: Int, step: Int, durationSteps: Int = 2) {
        val isoBlockId = _uiState.value.editingArrangeBlockId
        mutateProject(saveSnapshot = false) { p ->
            val isoBlock = isoBlockId?.let { id ->
                p.arrangeBlocks.firstOrNull {
                    it.id == id && it.linkedGroupId == null && it.kind == ArrangeBlockKind.MIDI
                }
            }
            if (isoBlock != null) {
                val baseNotes = isoBlock.inlineNotes.ifEmpty {
                    p.tracks.firstOrNull { it.type == trackType }?.notes.orEmpty()
                }
                val existing = baseNotes.firstOrNull {
                    it.midiNote == midiNote && step in it.startStep until (it.startStep + it.durationSteps)
                }
                val nextNotes = if (existing != null) {
                    baseNotes.filterNot { it == existing }
                } else {
                    baseNotes + NoteEvent(midiNote, step, durationSteps.coerceIn(1, 8), 0.82f)
                }
                p.copy(
                    arrangeBlocks = p.arrangeBlocks.map { blk ->
                        if (blk.id == isoBlock.id) blk.copy(inlineNotes = nextNotes) else blk
                    }
                )
            } else {
                val updatedTracks = p.tracks.map { t ->
                    if (t.type != trackType) t
                    else {
                        val existing = t.notes.firstOrNull { it.midiNote == midiNote && step in it.startStep until (it.startStep + it.durationSteps) }
                        val nextNotes = if (existing != null) {
                            t.notes.filterNot { it == existing }
                        } else {
                            t.notes + NoteEvent(midiNote, step, durationSteps.coerceIn(1, 8), 0.82f)
                        }
                        t.copy(notes = nextNotes)
                    }
                }
                p.copy(tracks = updatedTracks)
            }
        }
        audioEngine.auditionNote(
            midiNote = midiNote,
            waveform = _uiState.value.currentProject.tracks.firstOrNull { it.type == trackType }?.preset?.waveform
                ?: OscillatorWaveform.SAW,
            durationMs = 180,
        )
    }

    fun updateNoteVelocityAtStep(trackType: TrackType, step: Int, velocity: Float) {
        val v = velocity.coerceIn(0.15f, 1f)
        mutateProject(
            saveSnapshot = false,
            recordUndo = true,
            undoLabel = "Vélocité ${trackType.shortName}",
            coalesceKey = "vel_${trackType.name}_$step",
        ) { p ->
            p.copy(
                tracks = p.tracks.map { t ->
                    if (t.type != trackType) t
                    else t.copy(
                        notes = t.notes.map { n ->
                            if (n.startStep == step) n.copy(velocity = v) else n
                        }
                    )
                }
            )
        }
    }

    fun transcribeAudioUri(
        uri: Uri,
        sensitivity: Float = 0.5f,
        confidenceThreshold: Float = 0.5f,
        quantizeToDetectedKey: Boolean = true,
        polyphonic: Boolean = false,
    ) {
        val fallbackBpm = _uiState.value.currentProject.bpm
        _uiState.update { it.copy(isTranscribingAudio = true) }
        viewModelScope.launch {
            val decodeResult = AudioFileDecoder.decodeUriToMonoPcm(context, uri)
            decodeResult.onSuccess { decoded ->
                val report = withContext(Dispatchers.Default) {
                    AudioToMidiAnalyzer.analyzeFullReport(
                        pcm = decoded.pcmMono,
                        sampleRate = decoded.sampleRate,
                        fallbackBpm = fallbackBpm,
                        sensitivity = sensitivity,
                        confidenceThreshold = confidenceThreshold,
                        quantizeToDetectedKey = quantizeToDetectedKey,
                        maxSteps = _uiState.value.currentProject.sequencerStepCount.coerceIn(16, 64),
                        polyphonic = polyphonic,
                    )
                }
                val truncNote = if (decoded.truncated) " (first 30s analyzed)" else ""
                _uiState.update {
                    it.copy(
                        isTranscribingAudio = false,
                        transcribedNotes = report.notes,
                        audioAnalysisReport = report,
                        bannerMessage = "Decoded ${String.format("%.1f", report.durationSec)}s$truncNote -> ${report.notes.size} notes • ${report.detectedBpm} BPM • ${report.detectedKey.displayName} ${report.detectedScale.displayName}",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.warn("AudioToMidi", "Échec décodage audio", err)
                _uiState.update {
                    it.copy(
                        isTranscribingAudio = false,
                        bannerMessage = "Audio decode failed: ${err.localizedMessage ?: "Unsupported format"}",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    fun applyDetectedTempoAndKey() {
        val report = _uiState.value.audioAnalysisReport ?: return
        mutateProject(saveSnapshot = true) { p ->
            p.copy(
                bpm = report.detectedBpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM),
                rootKey = report.detectedKey,
                scale = report.detectedScale,
            )
        }
        showBanner("Applied detected ${report.detectedBpm} BPM & ${report.detectedKey.displayName} ${report.detectedScale.displayName}.")
    }

    fun runSyntheticAudioToMidiSelfTest() {
        val p = _uiState.value.currentProject
        viewModelScope.launch {
            val report = withContext(Dispatchers.Default) {
                val sr = 16000
                val bpm = p.bpm
                val stepSec = (60.0 / bpm) / 4.0
                val stepSamples = (sr * stepSec).toInt()
                val scaleNotes = MusicTheory.scaleNotes(p.rootKey, p.scale, 4)
                val motif = listOf(0, 0, 2, 3, 4, 4, 2, 1, 0, 0, 5, 4, 3, 2, 0, 0)
                val pcm = ShortArray(stepSamples * 16)
                for (s in 0 until 16) {
                    val midi = scaleNotes[motif[s] % scaleNotes.size]
                    val freq = MusicTheory.midiToFrequency(midi)
                    val offset = s * stepSamples
                    for (i in 0 until stepSamples) {
                        val env = if (i < stepSamples * 0.85) 0.65 else 0.0
                        pcm[offset + i] = (sin(2.0 * PI * freq * i / sr) * env * 28000).toInt().toShort()
                    }
                }
                AudioToMidiAnalyzer.analyzeFullReport(pcm, sr, bpm, sensitivity = 0.5f, confidenceThreshold = 0.45f, overrideKey = p.rootKey, overrideScale = p.scale)
            }
            _uiState.update {
                it.copy(
                    transcribedNotes = report.notes,
                    audioAnalysisReport = report.copy(modeLabel = "Self-test sine phrase (Monophonic)"),
                    bannerMessage = "Self-test phrase analyzed: ${report.notes.size} notes detected.",
                    isErrorBanner = false,
                )
            }
        }
    }

    fun sendTranscribedNotesToMelody() {
        val notes = _uiState.value.transcribedNotes
        if (notes.isEmpty()) return
        mutateProject(saveSnapshot = true) { p ->
            p.copy(
                tracks = p.tracks.map { t ->
                    if (t.type != TrackType.MAIN_MELODY) t
                    else t.copy(
                        notes = notes.map {
                            NoteEvent(
                                midiNote = it.midiNote,
                                startStep = it.startStep,
                                durationSteps = it.durationSteps,
                                velocity = (0.65f + it.confidence * 0.3f).coerceIn(0.4f, 1f),
                            )
                        }
                    )
                }
            )
        }
        showBanner("Imported ${notes.size} transcribed notes into Main Melody.")
    }

    // --- Mixer / Synth / Mastering ---
    fun updateTrackVolume(trackId: String, volume: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Volume $trackId", coalesceKey = "vol_$trackId") { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(volume = volume.coerceIn(0f, 1f)) else it })
        }
    }

    fun updateTrackPan(trackId: String, pan: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Pan $trackId", coalesceKey = "pan_$trackId") { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(pan = pan.coerceIn(-1f, 1f)) else it })
        }
    }

    fun toggleTrackMute(trackId: String) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Mute $trackId") { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(muted = !it.muted) else it })
        }
    }

    fun toggleTrackSolo(trackId: String) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Solo $trackId") { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(solo = !it.solo) else it })
        }
    }

    fun toggleTrackLock(trackId: String) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(locked = !it.locked) else it })
        }
    }

    fun updateTrackWaveform(trackType: TrackType, waveform: OscillatorWaveform) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Onde ${trackType.shortName}") { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(preset = it.preset.copy(waveform = waveform)) else it
                }
            )
        }
    }

    fun updateTrackCutoff(trackType: TrackType, cutoffHz: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Cutoff ${trackType.shortName}", coalesceKey = "cut_${trackType.name}") { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(preset = it.preset.copy(filterCutoffHz = cutoffHz.coerceIn(80f, 8500f))) else it
                }
            )
        }
    }

    fun applySynthPreset(trackType: TrackType, preset: SynthPreset) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Preset ${preset.name}") { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(preset = preset) else it
                }
            )
        }
        showBanner("Loaded preset '${preset.name}' on ${trackType.displayName}.")
    }

    fun updateTrackFilterType(trackType: TrackType, filterType: FilterType) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Filtre ${filterType.label}") { p ->
            p.copy(tracks = p.tracks.map { if (it.type == trackType) it.copy(preset = it.preset.copy(filterType = filterType)) else it })
        }
    }

    fun updateTrackResonance(trackType: TrackType, resonance: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Résonance ${trackType.shortName}", coalesceKey = "res_${trackType.name}") { p ->
            p.copy(tracks = p.tracks.map { if (it.type == trackType) it.copy(preset = it.preset.copy(resonance = resonance.coerceIn(0f, 0.88f))) else it })
        }
    }

    fun updateTrackDetune(trackType: TrackType, detuneCents: Float, unisonVoices: Int) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Detune ${trackType.shortName}", coalesceKey = "det_${trackType.name}") { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(
                        preset = it.preset.copy(
                            detuneCents = detuneCents.coerceIn(0f, 45f),
                            unisonVoices = unisonVoices.coerceIn(1, 2),
                        )
                    ) else it
                }
            )
        }
    }

    fun updateTrackLfo(trackType: TrackType, rateHz: Float, depth: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "LFO ${trackType.shortName}", coalesceKey = "lfo_${trackType.name}") { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(
                        preset = it.preset.copy(
                            lfoRateHz = rateHz.coerceIn(0f, 12f),
                            lfoDepth = depth.coerceIn(0f, 1f),
                        )
                    ) else it
                }
            )
        }
    }

    fun updateTrackAdsr(trackType: TrackType, attackMs: Int, decayMs: Int, sustain: Float, releaseMs: Int) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "ADSR ${trackType.shortName}", coalesceKey = "adsr_${trackType.name}") { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(
                        preset = it.preset.copy(
                            attackMs = attackMs.coerceIn(1, 1500),
                            decayMs = decayMs.coerceIn(10, 2000),
                            sustain = sustain.coerceIn(0.05f, 1f),
                            releaseMs = releaseMs.coerceIn(20, 2500),
                        )
                    ) else it
                }
            )
        }
    }

    fun updateTrackCutoffAutomationStep(trackType: TrackType, stepIndex: Int, multiplier: Float) {
        val safeIdx = stepIndex.coerceIn(0, 15)
        val safeVal = multiplier.coerceIn(0.25f, 2.0f)
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Auto Cutoff", coalesceKey = "autocut_${trackType.name}_$safeIdx") { p ->
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type == trackType) {
                        val base = if (trk.cutoffAutomation.size == 16) trk.cutoffAutomation.toMutableList()
                        else MutableList(16) { 1.0f }
                        base[safeIdx] = safeVal
                        trk.copy(cutoffAutomation = base)
                    } else trk
                }
            )
        }
    }

    fun applyCutoffAutomationPreset(trackType: TrackType, presetKey: String) {
        val curve = when (presetKey) {
            "RISE" -> List(16) { i -> (0.35f + (i / 15f) * 1.45f) }
            "FALL" -> List(16) { i -> (1.80f - (i / 15f) * 1.45f) }
            "PULSE" -> List(16) { i -> if (i % 4 == 0) 1.75f else if (i % 2 == 0) 1.15f else 0.45f }
            "WAVE" -> List(16) { i -> (1.0f + 0.65f * sin(i * PI / 4.0).toFloat()).coerceIn(0.3f, 1.85f) }
            "RANDOM" -> {
                val rng = java.util.Random(System.currentTimeMillis() xor trackType.ordinal.toLong())
                List(16) { (0.35f + rng.nextFloat() * 1.45f) }
            }
            else -> emptyList()
        }
        mutateProject(saveSnapshot = false) { p ->
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type == trackType) trk.copy(cutoffAutomation = curve) else trk
                }
            )
        }
        val label = if (curve.isEmpty()) "Automation filtre réinitialisée" else "Courbe filtre '$presetKey' appliquée sur ${trackType.displayName}"
        showBanner(label)
    }

    fun toggleSectionFilterSweep(sectionId: String) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(
                arrangement = p.arrangement.map { sec ->
                    if (sec.id == sectionId) sec.copy(filterSweep = !sec.filterSweep) else sec
                }
            )
        }
    }

    fun applyArrangementPreset(presetKey: String) {
        val sections = when (presetKey) {
            "RADIO_2M" -> listOf(
                ArrangementSection("sec_intro", SectionType.INTRO, "Intro", 4, 0.35f, listOf(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS), filterSweep = true),
                ArrangementSection("sec_main", SectionType.MAIN, "Couplet / Groove", 8, 0.72f, listOf(TrackType.DRUMS, TrackType.SUB_BASS, TrackType.MAIN_BASS, TrackType.CHORDS)),
                ArrangementSection("sec_drop", SectionType.DROP, "Refrain / Drop", 8, 1.0f, TrackType.entries.toList()),
                ArrangementSection("sec_break", SectionType.BREAKDOWN, "Break", 4, 0.42f, listOf(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY), filterSweep = true),
                ArrangementSection("sec_drop2", SectionType.SECOND_DROP, "Final Drop", 8, 0.96f, TrackType.entries.toList()),
                ArrangementSection("sec_outro", SectionType.OUTRO, "Outro", 4, 0.28f, listOf(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS)),
            )
            "CLUB_EXT" -> listOf(
                ArrangementSection("sec_intro", SectionType.INTRO, "DJ Intro", 8, 0.35f, listOf(TrackType.DRUMS, TrackType.PERCUSSIONS)),
                ArrangementSection("sec_gintro", SectionType.GROOVE_INTRO, "Groove Build", 8, 0.55f, listOf(TrackType.DRUMS, TrackType.PERCUSSIONS, TrackType.SUB_BASS, TrackType.MAIN_BASS)),
                ArrangementSection("sec_build", SectionType.BUILD_UP, "Build-up", 8, 0.85f, listOf(TrackType.DRUMS, TrackType.CHORDS, TrackType.ARPEGGIATOR, TrackType.FX), filterSweep = true),
                ArrangementSection("sec_drop", SectionType.DROP, "Peak Drop", 16, 1.0f, TrackType.entries.toList()),
                ArrangementSection("sec_break", SectionType.BREAKDOWN, "Breakdown", 8, 0.38f, listOf(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY), filterSweep = true),
                ArrangementSection("sec_drop2", SectionType.SECOND_DROP, "Second Drop", 16, 0.98f, TrackType.entries.toList()),
                ArrangementSection("sec_outro", SectionType.OUTRO, "DJ Outro", 8, 0.25f, listOf(TrackType.DRUMS, TrackType.PERCUSSIONS)),
            )
            "QUICK_DROP" -> listOf(
                ArrangementSection("sec_intro", SectionType.BUILD_UP, "Teaser Sweep", 4, 0.65f, listOf(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.FX), filterSweep = true),
                ArrangementSection("sec_drop", SectionType.DROP, "Impact Drop", 12, 1.0f, TrackType.entries.toList()),
                ArrangementSection("sec_outro", SectionType.OUTRO, "Tag Outro", 4, 0.32f, listOf(TrackType.DRUMS, TrackType.MAIN_BASS, TrackType.ATMOSPHERIC_PADS)),
            )
            else -> listOf(
                ArrangementSection("sec_intro", SectionType.INTRO, "Ouverture", 8, 0.28f, listOf(TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS), filterSweep = true),
                ArrangementSection("sec_main", SectionType.MAIN, "Évolution", 12, 0.58f, listOf(TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS, TrackType.ARPEGGIATOR, TrackType.MAIN_MELODY)),
                ArrangementSection("sec_break", SectionType.BREAKDOWN, "Suspension", 8, 0.36f, listOf(TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY), filterSweep = true),
                ArrangementSection("sec_outro", SectionType.OUTRO, "Fondu", 8, 0.20f, listOf(TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS)),
            )
        }
        mutateProject(saveSnapshot = true) { p ->
            p.copy(
                arrangement = sections,
                arrangementPlaybackEnabled = true,
            )
        }
        showBanner("Structure '$presetKey' appliquée (${sections.sumOf { it.bars }} mesures).")
    }

    // --- V2.3.0 Composition Proposals & Harmonic Coherence ---
    fun generateCompositionVariants() {
        val p = _uiState.value.currentProject
        val seed = System.currentTimeMillis() % 1_000_000L
        val batch = CompositionVariantGenerator.generateBatch(p, seed)
        _uiState.update {
            it.copy(
                compositionProposals = batch,
                harmonicReport = MusicTheory.validateHarmonicCoherence(p),
                bannerMessage = "Generated ${batch.size} playable composition variants (locked tracks preserved).",
                isErrorBanner = false,
            )
        }
    }

    fun applyProposal(proposal: CompositionProposal) {
        val prev = _uiState.value.currentProject
        pushUndo(prev)
        val next = proposal.project.copy(
            versionNumber = prev.versionNumber + 1,
            updatedAtMs = System.currentTimeMillis(),
        )
        audioEngine.updateProject(next)
        _uiState.update {
            it.copy(
                currentProject = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                scriptBundle = MusicScriptGenerator.buildBundle(next),
                harmonicReport = MusicTheory.validateHarmonicCoherence(next),
                bannerMessage = "Applied proposal '${proposal.title}' (locked tracks kept intact).",
                isErrorBanner = false,
            )
        }
        viewModelScope.launch {
            repository.saveSnapshot(prev, "Before ${proposal.title}", "Auto-backup before applying variant", "Safety Backup")
            repository.saveProject(next)
        }
    }

    fun fixProjectKey() {
        val prev = _uiState.value.currentProject
        pushUndo(prev)
        val fixed = MusicTheory.quantizeProjectToScale(prev)
        val report = MusicTheory.validateHarmonicCoherence(fixed)
        audioEngine.updateProject(fixed)
        _uiState.update {
            it.copy(
                currentProject = fixed,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                harmonicReport = report,
                bannerMessage = "Harmonized unlocked notes to ${fixed.rootKey.displayName} ${fixed.scale.displayName} (coherence ${report.scorePercent}%).",
                isErrorBanner = false,
            )
        }
        viewModelScope.launch { repository.saveProject(fixed) }
    }

    fun updateMixSidechain(value: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Sidechain", coalesceKey = "mix_sc") { p -> p.copy(mix = p.mix.copy(sidechainAmount = value.coerceIn(0f, 0.9f))) }
    }

    fun updateMixReverb(value: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Reverb", coalesceKey = "mix_rev") { p -> p.copy(mix = p.mix.copy(reverbMix = value.coerceIn(0.05f, 0.75f))) }
    }

    fun updateMixChorus(value: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Chorus", coalesceKey = "mix_chorus") { p -> p.copy(mix = p.mix.copy(chorusDepth = value.coerceIn(0f, 1f))) }
    }

    fun updateMixDistortion(value: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Satur. Drive", coalesceKey = "mix_drive") { p -> p.copy(mix = p.mix.copy(distortionDrive = value.coerceIn(0f, 1f))) }
    }

    fun updateMixStereoWidth(value: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Largeur Stéréo", coalesceKey = "mix_width") { p -> p.copy(mix = p.mix.copy(stereoWidth = value.coerceIn(0f, 1.2f))) }
    }

    fun updateMixDelay(mix: Float, feedback: Float, division: String) {
        val safeDiv = when (division.uppercase()) {
            "1/4", "1/8", "1/8D", "1/16" -> division.uppercase()
            else -> "1/8D"
        }
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Delay $safeDiv", coalesceKey = "mix_delay") { p ->
            p.copy(
                mix = p.mix.copy(
                    delayMix = mix.coerceIn(0f, 0.75f),
                    delayFeedback = feedback.coerceIn(0f, 0.80f),
                    delayDivision = safeDiv,
                )
            )
        }
    }

    fun updateMasterEq(lowDb: Float, midDb: Float, highDb: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Master EQ", coalesceKey = "mix_eq") { p ->
            p.copy(
                mix = p.mix.copy(
                    masterEqLowDb = lowDb.coerceIn(-12f, 12f),
                    masterEqMidDb = midDb.coerceIn(-12f, 12f),
                    masterEqHighDb = highDb.coerceIn(-12f, 12f),
                )
            )
        }
    }

    fun applyChordProgression(chords: List<ChordEvent>, label: String) {
        if (chords.isEmpty()) return
        mutateProject(saveSnapshot = true, recordUndo = true) { p ->
            val stepCount = p.sequencerStepCount.coerceIn(16, 64)
            val chordLen = (stepCount / chords.size.coerceAtLeast(1)).coerceAtLeast(2)
            val generatedNotes = chords.flatMapIndexed { idx, chord ->
                val startStep = (idx * chordLen).coerceAtMost(stepCount - 1)
                val dur = chordLen.coerceAtMost(stepCount - startStep).coerceAtLeast(1)
                chord.midiNotes.take(4).map { midi ->
                    NoteEvent(
                        midiNote = midi.coerceIn(36, 84),
                        startStep = startStep,
                        durationSteps = dur,
                        velocity = 0.72f,
                    )
                }
            }
            val updatedTracks = p.tracks.map { track ->
                if (track.type == TrackType.CHORDS && !track.locked) {
                    track.copy(notes = generatedNotes)
                } else {
                    track
                }
            }
            val updated = p.copy(chords = chords, tracks = updatedTracks)
            updated.copy(script = AlgorithmicMusicEngine.generateMusicScript(updated))
        }
        val lang = prefsState.value.appLanguage
        val msg = if (lang == AppLanguage.FR) {
            "Progression « $label » appliquée sur la piste Chords."
        } else {
            "Progression \"$label\" applied to Chords track."
        }
        showBanner(msg)
    }

    fun stampChordAtStep(midiNotes: List<Int>, step: Int, label: String) {
        if (midiNotes.isEmpty()) return
        mutateProject(saveSnapshot = false, recordUndo = true) { p ->
            val stepCount = p.sequencerStepCount.coerceIn(16, 64)
            val start = ((step % stepCount) / 4) * 4
            val dur = 4.coerceAtMost(stepCount - start).coerceAtLeast(1)
            val updatedTracks = p.tracks.map { track ->
                if (track.type == TrackType.CHORDS && !track.locked) {
                    val kept = track.notes.filterNot { it.startStep in start until (start + dur) }
                    val added = midiNotes.take(4).map { midi ->
                        NoteEvent(
                            midiNote = midi.coerceIn(36, 84),
                            startStep = start,
                            durationSteps = dur,
                            velocity = 0.74f,
                        )
                    }
                    track.copy(notes = kept + added)
                } else track
            }
            p.copy(tracks = updatedTracks)
        }
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) "Accord $label posé au pas ${((step % 64) / 4) * 4 + 1}."
            else "Chord $label stamped at step ${((step % 64) / 4) * 4 + 1}."
        )
    }

    // --- V2.4 Live Keyboard & Chord Pad Recording ---
    fun recordLiveNote(
        trackType: TrackType,
        midiNote: Int,
        step: Int,
        quantize: Boolean,
        overdub: Boolean,
    ) {
        mutateProject(saveSnapshot = false, recordUndo = true) { p ->
            val stepCount = p.sequencerStepCount.coerceIn(16, 64)
            val safeStep = (step % stepCount).let { if (quantize) (it / 2) * 2 else it }
            val safeMidi = midiNote.coerceIn(24, 96)
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type != trackType || trk.locked || trk.type.isPercussive) trk
                    else {
                        val base = if (overdub) trk.notes.filterNot { it.startStep == safeStep && it.midiNote == safeMidi }
                        else trk.notes.filterNot { it.startStep == safeStep }
                        val added = NoteEvent(
                            midiNote = safeMidi,
                            startStep = safeStep,
                            durationSteps = if (trackType == TrackType.ATMOSPHERIC_PADS || trackType == TrackType.CHORDS) 2 else 1,
                            velocity = 0.80f,
                        )
                        trk.copy(notes = (base + added).sortedBy { it.startStep })
                    }
                }
            )
        }
    }

    fun recordLiveChord(
        trackType: TrackType,
        midiNotes: List<Int>,
        step: Int,
        quantize: Boolean,
        overdub: Boolean,
    ) {
        if (midiNotes.isEmpty()) return
        mutateProject(saveSnapshot = false, recordUndo = true) { p ->
            val stepCount = p.sequencerStepCount.coerceIn(16, 64)
            val start = (step % stepCount).let { if (quantize) (it / 4) * 4 else it }
            val dur = 4.coerceAtMost(stepCount - start).coerceAtLeast(1)
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type != trackType || trk.locked || trk.type.isPercussive) trk
                    else {
                        val base = if (overdub) trk.notes
                        else trk.notes.filterNot { it.startStep in start until (start + dur) }
                        val added = midiNotes.take(4).map { midi ->
                            NoteEvent(
                                midiNote = midi.coerceIn(36, 84),
                                startStep = start,
                                durationSteps = dur,
                                velocity = 0.76f,
                            )
                        }
                        trk.copy(notes = (base + added).sortedBy { it.startStep })
                    }
                }
            )
        }
    }

    // --- V2.4 Interactive Arrangement Timeline Editor ---
    fun addArrangementSection(type: SectionType) {
        val current = _uiState.value.currentProject
        val defaultLabel = when (type) {
            SectionType.INTRO -> "Intro"
            SectionType.GROOVE_INTRO -> "Groove"
            SectionType.MAIN -> "Verse"
            SectionType.BUILD_UP -> "Build-up"
            SectionType.DROP -> "Drop"
            SectionType.BREAKDOWN -> "Break"
            SectionType.SECOND_DROP -> "Drop 2"
            SectionType.OUTRO -> "Outro"
        }
        val defaultEnergy = when (type) {
            SectionType.INTRO -> 0.30f
            SectionType.GROOVE_INTRO -> 0.52f
            SectionType.MAIN -> 0.74f
            SectionType.BUILD_UP -> 0.86f
            SectionType.DROP -> 1.0f
            SectionType.BREAKDOWN -> 0.38f
            SectionType.SECOND_DROP -> 0.96f
            SectionType.OUTRO -> 0.24f
        }
        val active = when (type) {
            SectionType.INTRO, SectionType.OUTRO -> listOf(TrackType.DRUMS, TrackType.ATMOSPHERIC_PADS, TrackType.CHORDS)
            SectionType.BREAKDOWN -> listOf(TrackType.CHORDS, TrackType.ATMOSPHERIC_PADS, TrackType.MAIN_MELODY)
            else -> current.tracks.map { it.type }
        }.filter { tt -> current.tracks.any { it.type == tt } }.ifEmpty { listOf(TrackType.DRUMS) }
        executeArrangeCommand(
            ArrangeCommand.AddSection(
                type = type,
                sectionLabel = defaultLabel,
                bars = 8,
                energy = defaultEnergy,
                activeTracks = active,
                filterSweep = type == SectionType.INTRO || type == SectionType.BUILD_UP || type == SectionType.BREAKDOWN,
            )
        )
    }

    fun duplicateArrangementSection(sectionId: String) {
        executeArrangeCommand(ArrangeCommand.DuplicateSection(sectionId))
    }

    fun deleteArrangementSection(sectionId: String) {
        executeArrangeCommand(ArrangeCommand.DeleteSection(sectionId))
    }

    fun moveArrangementSection(sectionId: String, delta: Int) {
        executeArrangeCommand(ArrangeCommand.MoveSection(sectionId, delta))
    }

    fun updateArrangementSectionBars(sectionId: String, bars: Int) {
        val safeBars = bars.coerceIn(2, 128)
        executeArrangeCommand(
            command = ArrangeCommand.ResizeSection(sectionId, safeBars, shiftFollowingBlocks = true),
            coalesceKey = "sec_bars_$sectionId",
        )
    }

    fun renameArrangementSection(sectionId: String, newLabel: String) {
        executeArrangeCommand(ArrangeCommand.RenameSection(sectionId, newLabel))
    }

    fun doubleArrangementSection(sectionId: String) {
        executeArrangeCommand(ArrangeCommand.DoubleSection(sectionId))
    }

    fun insertArrangementBars(atBar: Int, barCount: Int) {
        executeArrangeCommand(ArrangeCommand.InsertBars(atBar, barCount))
    }

    fun updateArrangementSectionEnergy(sectionId: String, energy: Float) {
        val safeEnergy = energy.coerceIn(0.15f, 1.0f)
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Énergie section", coalesceKey = "sec_energy_$sectionId") { p ->
            p.copy(arrangement = p.arrangement.map { if (it.id == sectionId) it.copy(energy = safeEnergy) else it })
        }
    }

    fun toggleArrangementSectionTrack(sectionId: String, trackType: TrackType) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Piste section ${trackType.shortName}") { p ->
            p.copy(
                arrangement = p.arrangement.map { sec ->
                    if (sec.id != sectionId) sec
                    else {
                        val next = if (trackType in sec.activeTracks) sec.activeTracks - trackType else sec.activeTracks + trackType
                        sec.copy(activeTracks = next)
                    }
                }
            )
        }
    }

    // --- V2.4 Programmable Arpeggiator & Chord Strum ---
    fun updateTrackArp(trackType: TrackType, arp: ArpSettings) {
        val safe = arp.copy(
            octaves = arp.octaves.coerceIn(1, 3),
            gate = arp.gate.coerceIn(0.15f, 1.0f),
            strumMs = arp.strumMs.coerceIn(0, 80),
        )
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Arp ${trackType.shortName}", coalesceKey = "arp_${trackType.name}") { p ->
            p.copy(tracks = p.tracks.map { if (it.type == trackType) it.copy(arp = safe) else it })
        }
    }

    // --- V2.4 Per-Track Send Automation (Volume / Reverb / Delay) ---
    fun updateTrackAutomationStep(trackType: TrackType, lane: String, stepIndex: Int, value: Float) {
        val safeIdx = stepIndex.coerceIn(0, 15)
        val safeVal = value.coerceIn(0f, if (lane == "VOLUME") 1.35f else 1.25f)
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Auto $lane", coalesceKey = "auto_${trackType.name}_${lane}_$safeIdx") { p ->
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type != trackType) trk
                    else when (lane) {
                        "REVERB" -> {
                            val list = if (trk.reverbSendAutomation.size == 16) trk.reverbSendAutomation.toMutableList()
                            else MutableList(16) { 0.35f }
                            list[safeIdx] = safeVal
                            trk.copy(reverbSendAutomation = list)
                        }
                        "DELAY" -> {
                            val list = if (trk.delaySendAutomation.size == 16) trk.delaySendAutomation.toMutableList()
                            else MutableList(16) { 0.25f }
                            list[safeIdx] = safeVal
                            trk.copy(delaySendAutomation = list)
                        }
                        else -> {
                            val list = if (trk.volumeAutomation.size == 16) trk.volumeAutomation.toMutableList()
                            else MutableList(16) { 1.0f }
                            list[safeIdx] = safeVal
                            trk.copy(volumeAutomation = list)
                        }
                    }
                }
            )
        }
    }

    fun applyTrackAutomationPreset(trackType: TrackType, lane: String, presetKey: String) {
        val maxVal = if (lane == "VOLUME") 1.2f else 1.1f
        val curve = when (presetKey) {
            "RISE" -> List(16) { i -> (0.1f + (i / 15f) * (maxVal - 0.1f)).coerceIn(0f, maxVal) }
            "FALL" -> List(16) { i -> (maxVal - (i / 15f) * (maxVal - 0.1f)).coerceIn(0f, maxVal) }
            "PULSE" -> List(16) { i -> if (i % 4 == 0) maxVal else if (i % 2 == 0) maxVal * 0.55f else 0.15f }
            "THROW" -> List(16) { i -> if (i in listOf(3, 7, 11, 15)) maxVal else 0.10f }
            "DUCK" -> List(16) { i -> if (i % 4 == 0) 0.22f else 1.0f }
            else -> emptyList()
        }
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Courbe $lane $presetKey") { p ->
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type != trackType) trk
                    else when (lane) {
                        "REVERB" -> trk.copy(reverbSendAutomation = curve)
                        "DELAY" -> trk.copy(delaySendAutomation = curve)
                        else -> trk.copy(volumeAutomation = curve)
                    }
                }
            )
        }
    }

    // --- V2.4 Extra Creative DSP FX (Bitcrusher, Phaser, Tape Wobble) ---
    fun updateMixExtraFx(
        bitcrushDepth: Float,
        bitcrushDownsample: Int,
        phaserDepth: Float,
        phaserRateHz: Float,
        tapeWobbleDepth: Float,
    ) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Effets Lo-Fi/Phaser", coalesceKey = "mix_extrafx") { p ->
            p.copy(
                mix = p.mix.copy(
                    bitcrushDepth = bitcrushDepth.coerceIn(0f, 1f),
                    bitcrushDownsample = bitcrushDownsample.coerceIn(1, 16),
                    phaserDepth = phaserDepth.coerceIn(0f, 1f),
                    phaserRateHz = phaserRateHz.coerceIn(0.1f, 6f),
                    tapeWobbleDepth = tapeWobbleDepth.coerceIn(0f, 1f),
                )
            )
        }
    }

    // --- V2.4 / V2.5 One-Tap AI Mix & Arrangement Critique Fixes (Genre-Aware) ---
    fun setCritiqueProfile(profile: GenreCritiqueProfile) {
        _critiqueProfile.value = profile
    }

    fun applyCritiqueFix(fixId: CritiqueFixId, profile: GenreCritiqueProfile = _critiqueProfile.value) {
        val prev = _uiState.value.currentProject
        pushUndo(prev)
        val next = AiMixCritiqueEngine.applyFix(prev, fixId, profile)
        audioEngine.updateProject(next)
        val report = AiMixCritiqueEngine.analyze(next, profile)
        val lang = prefsState.value.appLanguage
        _uiState.update {
            it.copy(
                currentProject = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                scriptBundle = MusicScriptGenerator.buildBundle(next),
                harmonicReport = MusicTheory.validateHarmonicCoherence(next),
                bannerMessage = if (lang == AppLanguage.FR) "Correctif appliqué • Santé ${report.healthScore}/100."
                else "Fix applied • Health ${report.healthScore}/100.",
                isErrorBanner = false,
            )
        }
        viewModelScope.launch {
            repository.saveSnapshot(prev, "Before AI Fix ($fixId)", "Auto-backup before critique fix", "Safety Backup")
            repository.saveProject(next)
        }
    }

    fun applyAllSafeCritiqueFixes(profile: GenreCritiqueProfile = _critiqueProfile.value) {
        val prev = _uiState.value.currentProject
        val (fixed, count) = AiMixCritiqueEngine.applySafeBatch(prev, profile)
        if (count == 0) {
            showBanner(
                if (prefsState.value.appLanguage == AppLanguage.FR) "Aucun correctif requis — mix équilibré."
                else "No fixes needed — mix is balanced."
            )
            return
        }
        pushUndo(prev)
        audioEngine.updateProject(fixed)
        val report = AiMixCritiqueEngine.analyze(fixed, profile)
        val lang = prefsState.value.appLanguage
        _uiState.update {
            it.copy(
                currentProject = fixed,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                scriptBundle = MusicScriptGenerator.buildBundle(fixed),
                harmonicReport = MusicTheory.validateHarmonicCoherence(fixed),
                bannerMessage = if (lang == AppLanguage.FR) "$count correctif(s) appliqué(s) • Santé ${report.healthScore}/100."
                else "Applied $count fix(es) • Health ${report.healthScore}/100.",
                isErrorBanner = false,
            )
        }
        viewModelScope.launch {
            repository.saveSnapshot(prev, "Before AI Safe Batch", "Auto-backup before $count critique fixes", "Safety Backup")
            repository.saveProject(fixed)
        }
    }

    // --- V2.4 Full Offline Project Bundle Export / Import / Share ---
    fun exportProjectBundleJson(): String {
        val state = _uiState.value
        return ProjectBundleManager.exportBundleJson(
            project = state.currentProject,
            customSoundPresets = soundPresets.value,
            lyrics = state.activeLyrics,
            cover = state.activeCover,
        )
    }

    fun shareProjectBundleIntent(): Intent {
        val state = _uiState.value
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Melody Lab Studio Bundle — ${state.currentProject.title}")
            putExtra(
                Intent.EXTRA_TEXT,
                ProjectBundleManager.formatShareText(
                    project = state.currentProject,
                    customSoundPresets = soundPresets.value,
                    lyrics = state.activeLyrics,
                    cover = state.activeCover,
                ),
            )
        }
    }

    fun importProjectBundleJson(rawJson: String) {
        val lang = prefsState.value.appLanguage
        ProjectBundleManager.importBundleJsonOrShareText(rawJson).onSuccess { result ->
            val presetsToImport = ProjectBundleManager.extractPresetsFromBundleJson(rawJson)
            var presetsImported = 0
            presetsToImport.forEach { preset ->
                soundPresetStore.saveOrDuplicate(
                    name = preset.name,
                    category = preset.category,
                    kind = preset.kind,
                    description = preset.description,
                    synthPreset = preset.synthPreset,
                    mixSettings = preset.mixSettings,
                    masterGain = preset.masterGain,
                    targetLufs = preset.targetLufs,
                )
                presetsImported++
            }
            val importedProject = result.project
            viewModelScope.launch {
                repository.saveProject(importedProject)
                result.lyrics?.let { lyr ->
                    repository.saveLyrics(lyr.copy(projectId = importedProject.id, updatedAtMs = System.currentTimeMillis()))
                }
                result.cover?.let { cov ->
                    repository.saveCover(cov.copy(projectId = importedProject.id, updatedAtMs = System.currentTimeMillis()))
                }
                openProject(importedProject)
                if (result.lyrics != null || result.cover != null) {
                    _uiState.update { st ->
                        st.copy(
                            activeLyrics = result.lyrics?.copy(projectId = importedProject.id) ?: st.activeLyrics,
                            activeCover = result.cover?.copy(projectId = importedProject.id) ?: st.activeCover,
                        )
                    }
                }
                val warn = if (!result.checksumValid) {
                    if (lang == AppLanguage.FR) " (checksum modifié)" else " (checksum mismatch)"
                } else ""
                showBanner(
                    if (lang == AppLanguage.FR) {
                        "Pack « ${importedProject.title} » importé + $presetsImported preset(s)$warn."
                    } else {
                        "Imported bundle \"${importedProject.title}\" + $presetsImported preset(s)$warn."
                    }
                )
            }
        }.onFailure { err ->
            StudioErrorLogger.warn("ProjectBundleImport", "Échec import pack projet", err)
            showBanner(
                if (lang == AppLanguage.FR) "Import pack échoué : ${err.localizedMessage}"
                else "Bundle import failed: ${err.localizedMessage}",
                isError = true,
            )
        }
    }

    fun transformTrackNotes(trackType: TrackType, action: String) {
        var feedback: String? = null
        mutateProject(saveSnapshot = false, recordUndo = true) { p ->
            val updatedTracks = p.tracks.map { track ->
                if (track.type != trackType) {
                    track
                } else {
                    val notes = track.notes
                    val nextNotes = when (action) {
                        "TRANSPOSE_DOWN_12" -> {
                            feedback = "${trackType.displayName} : -1 octave"
                            notes.map { it.copy(midiNote = (it.midiNote - 12).coerceIn(24, 96)) }
                        }
                        "TRANSPOSE_DOWN_1" -> {
                            feedback = "${trackType.displayName} : -1 demi-ton"
                            notes.map { it.copy(midiNote = (it.midiNote - 1).coerceIn(24, 96)) }
                        }
                        "TRANSPOSE_UP_1" -> {
                            feedback = "${trackType.displayName} : +1 demi-ton"
                            notes.map { it.copy(midiNote = (it.midiNote + 1).coerceIn(24, 96)) }
                        }
                        "TRANSPOSE_UP_12" -> {
                            feedback = "${trackType.displayName} : +1 octave"
                            notes.map { it.copy(midiNote = (it.midiNote + 12).coerceIn(24, 96)) }
                        }
                        "QUANTIZE_SCALE" -> {
                            val allowed = (2..6).flatMap { oct -> MusicTheory.scaleNotes(p.rootKey, p.scale, oct) }.distinct()
                            feedback = "${trackType.displayName} : quantifié sur ${p.rootKey.displayName} ${p.scale.displayName}"
                            if (allowed.isEmpty()) notes else notes.map { n ->
                                val closest = allowed.minByOrNull { kotlin.math.abs(it - n.midiNote) } ?: n.midiNote
                                n.copy(midiNote = closest)
                            }
                        }
                        "HUMANIZE_VEL" -> {
                            val rng = java.util.Random(p.id.hashCode().toLong() xor (System.currentTimeMillis() / 250L))
                            feedback = "${trackType.displayName} : vélocité humanisée"
                            notes.map { n ->
                                val delta = (rng.nextFloat() * 0.24f) - 0.12f
                                n.copy(velocity = (n.velocity + delta).coerceIn(0.32f, 1.0f))
                            }
                        }
                        "DUP_BAR1" -> {
                            val bar1 = notes.filter { it.startStep in 0..15 }
                            if (p.sequencerStepCount >= 32) {
                                val mirrored = bar1.map { it.copy(startStep = it.startStep + 16) }
                                val tail = notes.filter { it.startStep >= 32 }
                                feedback = "${trackType.displayName} : mesure 1 dupliquée vers mesure 2"
                                (bar1 + mirrored + tail).distinctBy { Triple(it.midiNote, it.startStep, it.durationSteps) }
                            } else {
                                val half = notes.filter { it.startStep in 0..7 }
                                val mirrored = half.map { it.copy(startStep = it.startStep + 8) }
                                feedback = "${trackType.displayName} : motif 8 pas répété sur la mesure"
                                (half + mirrored).distinctBy { Triple(it.midiNote, it.startStep, it.durationSteps) }
                            }
                        }
                        "CLEAR" -> {
                            feedback = "${trackType.displayName} : notes effacées"
                            emptyList()
                        }
                        else -> notes
                    }
                    track.copy(notes = nextNotes)
                }
            }
            p.copy(tracks = updatedTracks)
        }
        feedback?.let { msg ->
            _uiState.update { it.copy(bannerMessage = msg, isErrorBanner = false) }
        }
    }

    fun updateMasteringTargetLufs(value: Float) {
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(mastering = p.mastering.copy(targetLufs = value.coerceIn(-18f, -7f))) }
    }

    // --- Creative Studio: Lyrics, Multi-Format Scripts, Vector SVG Cover ---
    fun generateLyrics(
        language: String,
        topic: String,
        emotion: String,
        rhymeScheme: String,
        verses: Int,
        useAi: Boolean = false,
    ) {
        val p = _uiState.value.currentProject
        val routing = prefsState.value.routingMode
        val enabledProviders = customProviders.value.filter { it.enabled }

        if (useAi && routing != AiRoutingMode.OFFLINE && enabledProviders.isNotEmpty()) {
            _uiState.update { it.copy(isGeneratingCreativeAi = true) }
            viewModelScope.launch {
                val res = customApiService.generateTextWithFailover(
                    providers = enabledProviders,
                    keyLookup = { id -> secretVault.readSecret(id) },
                    systemPrompt = "Write original song lyrics in $language. Format cleanly with section headers like [Verse 1], [Chorus], [Bridge]. Respect rhyme scheme $rhymeScheme and mood $emotion.",
                    userPrompt = "Title: ${p.title}. Genre: ${p.genre}, ${p.bpm} BPM. Topic: $topic. Verses: $verses.",
                    maxTokens = 700,
                )
                if (res.ok && res.content.isNotBlank()) {
                    val aiDoc = LyricsGenerator.generate(
                        projectId = p.id, title = p.title, language = language, topic = topic,
                        emotion = emotion, genre = p.genre, rhymeScheme = rhymeScheme, bpm = p.bpm,
                        complexity = "Balanced", verseCount = verses, seed = System.currentTimeMillis(),
                    ).copy(
                        sections = listOf(
                            com.example.domain.model.LyricsSection(
                                id = "sec_ai_${UUID.randomUUID().toString().take(6)}",
                                label = "AI Draft (${res.providerName})",
                                lines = res.content.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(32),
                            )
                        ),
                        updatedAtMs = System.currentTimeMillis(),
                    )
                    _uiState.update {
                        it.copy(
                            isGeneratingCreativeAi = false,
                            activeLyrics = aiDoc,
                            bannerMessage = "Generated AI lyrics via ${res.providerName} (${res.latencyMs}ms).",
                            isErrorBanner = false,
                        )
                    }
                } else {
                    val fallback = LyricsGenerator.generate(
                        projectId = p.id, title = p.title, language = language, topic = topic,
                        emotion = emotion, genre = p.genre, rhymeScheme = rhymeScheme, bpm = p.bpm,
                        complexity = "Balanced", verseCount = verses, seed = System.currentTimeMillis(),
                    )
                    _uiState.update {
                        it.copy(
                            isGeneratingCreativeAi = false,
                            activeLyrics = fallback,
                            bannerMessage = "AI lyrics failed (${res.errorMessage ?: "error"}) — used offline generator.",
                            isErrorBanner = true,
                        )
                    }
                }
            }
            return
        }

        val doc = LyricsGenerator.generate(
            projectId = p.id,
            title = p.title,
            language = language,
            topic = topic,
            emotion = emotion,
            genre = p.genre,
            rhymeScheme = rhymeScheme,
            bpm = p.bpm,
            complexity = "Balanced",
            verseCount = verses,
            seed = System.currentTimeMillis(),
        )
        _uiState.update { it.copy(activeLyrics = doc, bannerMessage = "Generated original $language lyrics (Offline).", isErrorBanner = false) }
    }

    fun regenerateLyricsSection(sectionId: String) {
        val cur = _uiState.value.activeLyrics ?: return
        val updated = LyricsGenerator.regenerateSection(cur, sectionId, System.currentTimeMillis())
        _uiState.update { it.copy(activeLyrics = updated, bannerMessage = "Regenerated lyrics section.", isErrorBanner = false) }
    }

    fun updateLyricsLine(sectionId: String, lineIndex: Int, newText: String) {
        val cur = _uiState.value.activeLyrics ?: return
        val nextSections = cur.sections.map { sec ->
            if (sec.id != sectionId) sec
            else sec.copy(
                lines = sec.lines.mapIndexed { idx, line -> if (idx == lineIndex) newText else line }
            )
        }
        _uiState.update { it.copy(activeLyrics = cur.copy(sections = nextSections, updatedAtMs = System.currentTimeMillis())) }
    }

    fun saveActiveLyrics() {
        val cur = _uiState.value.activeLyrics ?: return
        viewModelScope.launch {
            repository.saveLyrics(cur)
            showBanner("Saved lyrics '${cur.title}' to Room database.")
        }
    }

    fun selectSavedLyrics(doc: LyricsDocument) {
        _uiState.update { it.copy(activeLyrics = doc, bannerMessage = "Loaded '${doc.title}' (${doc.language}).", isErrorBanner = false) }
    }

    fun rebuildScriptBundle(subGenre: String, mood: String, negativePrompt: String, useAi: Boolean = false) {
        val p = _uiState.value.currentProject
        val baseBundle = MusicScriptGenerator.buildBundle(
            project = p,
            subGenre = subGenre,
            mood = mood,
            negativePrompt = negativePrompt,
            validator = director.validator,
        )
        val routing = prefsState.value.routingMode
        val enabledProviders = customProviders.value.filter { it.enabled }

        if (useAi && routing != AiRoutingMode.OFFLINE && enabledProviders.isNotEmpty()) {
            _uiState.update { it.copy(isGeneratingCreativeAi = true) }
            viewModelScope.launch {
                val res = customApiService.generateTextWithFailover(
                    providers = enabledProviders,
                    keyLookup = { id -> secretVault.readSecret(id) },
                    systemPrompt = "Refine this music production prompt concisely for generative audio engines. Preserve BPM, key, and instruments. Output plain text only.",
                    userPrompt = baseBundle.structuredScript + "\nSub-genre: $subGenre, Mood: $mood, Avoid: $negativePrompt",
                    maxTokens = 450,
                )
                val finalBundle = if (res.ok && res.content.isNotBlank()) {
                    baseBundle.copy(detailedPrompt = res.content.trim())
                } else baseBundle
                _uiState.update {
                    it.copy(
                        isGeneratingCreativeAi = false,
                        scriptBundle = finalBundle,
                        bannerMessage = if (res.ok) "Expanded script prompt via ${res.providerName} (${res.latencyMs}ms)." else "AI expand failed (${res.errorMessage}) — kept validated offline bundle.",
                        isErrorBanner = !res.ok,
                    )
                }
            }
            return
        }

        _uiState.update { it.copy(scriptBundle = baseBundle, bannerMessage = "Rebuilt validated script bundle.", isErrorBanner = false) }
    }

    fun updateCover(design: CoverDesign) {
        val withSvg = design.copy(svgMarkup = SvgCoverGenerator.generateSvg(design), updatedAtMs = System.currentTimeMillis())
        _uiState.update { it.copy(activeCover = withSvg) }
        viewModelScope.launch { repository.saveCover(withSvg) }
    }

    fun toggleCoverFavorite() {
        val cur = _uiState.value.activeCover
        updateCover(cur.copy(isFavorite = !cur.isFavorite))
    }

    fun exportCoverSvg() {
        val cover = _uiState.value.activeCover
        viewModelScope.launch {
            val artifact = withContext(Dispatchers.IO) { SvgCoverGenerator.exportSvgFile(context, cover) }
            _uiState.update {
                it.copy(
                    lastExport = artifact,
                    bannerMessage = "Exported SVG cover: ${artifact.fileName} (${artifact.sizeBytes} B).",
                    isErrorBanner = false,
                )
            }
        }
    }

    fun exportCoverPng(sizePx: Int = 3000) {
        val cover = _uiState.value.activeCover
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { SvgCoverGenerator.exportPngFile(context, cover, sizePx) }
            }
            result.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Exported PNG ${sizePx}×${sizePx}: ${artifact.fileName} (${artifact.sizeBytes / 1024} KB).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("CoverExport", "Échec export PNG", err)
                showBanner("PNG export error: ${err.localizedMessage}", isError = true)
            }
        }
    }

    // --- Custom OpenAI-Compatible API Providers & Keystore Vault ---
    fun setRoutingMode(mode: AiRoutingMode) = viewModelScope.launch {
        prefs.setRoutingMode(mode)
        showBanner("AI routing mode set to ${mode.label}.")
    }

    fun saveCustomProvider(provider: CustomAiProvider, apiKeyPlaintext: String?) {
        viewModelScope.launch {
            var storedKey = provider.hasApiKeyStored || secretVault.hasSecret(provider.id)
            if (!apiKeyPlaintext.isNullOrBlank()) {
                storedKey = secretVault.saveSecret(provider.id, apiKeyPlaintext)
            }
            val safeMeta = provider.copy(hasApiKeyStored = storedKey)
            repository.saveProvider(safeMeta)
            showBanner("Saved API provider '${safeMeta.name}'${if (storedKey) " (key encrypted in Keystore)." else "."}")
        }
    }

    fun deleteCustomProvider(providerId: String) {
        viewModelScope.launch {
            secretVault.deleteSecret(providerId)
            repository.deleteProvider(providerId)
            showBanner("Deleted API provider and wiped Keystore secret.")
        }
    }

    fun toggleProviderEnabled(provider: CustomAiProvider, enabled: Boolean) {
        viewModelScope.launch {
            repository.saveProvider(provider.copy(enabled = enabled))
        }
    }

    fun testCustomProvider(provider: CustomAiProvider) {
        viewModelScope.launch {
            _uiState.update { it.copy(providerTestStatus = "Testing structured MusicProjectPlan on ${provider.name}...") }
            val key = secretVault.readSecret(provider.id)
            val res = customApiService.testConnection(provider, key, director.validator)
            val statusLabel = when {
                res.ok && res.schemaValidated -> "Schema OK (${res.latencyMs}ms)"
                res.ok -> "OK (${res.latencyMs}ms)"
                else -> "Failed: ${res.errorMessage?.take(60)}"
            }
            repository.saveProvider(
                provider.copy(
                    lastTestStatus = statusLabel,
                    lastLatencyMs = res.latencyMs,
                    lastError = res.errorMessage,
                )
            )
            _uiState.update {
                it.copy(
                    providerTestStatus = "${provider.name}: $statusLabel",
                    bannerMessage = if (res.ok) "${provider.name} passed structured plan check (${res.latencyMs}ms)." else "Test failed: ${res.errorMessage}",
                    isErrorBanner = !res.ok,
                )
            }
        }
    }

    fun discoverModelsForProvider(provider: CustomAiProvider) {
        viewModelScope.launch {
            _uiState.update { it.copy(providerTestStatus = "Discovering models on ${provider.name}...") }
            val key = secretVault.readSecret(provider.id)
            val res = customApiService.discoverModels(provider, key)
            if (res.ok && res.models.isNotEmpty()) {
                val chosenModel = if (provider.modelId in res.models) provider.modelId
                else res.freeModels.firstOrNull() ?: res.models.first()
                repository.saveProvider(
                    provider.copy(
                        modelId = chosenModel,
                        discoveredModels = res.models,
                        freeModels = res.freeModels,
                        lastLatencyMs = res.latencyMs,
                        lastTestStatus = "${res.models.size} models (${res.freeModels.size} free)",
                    )
                )
                _uiState.update {
                    it.copy(
                        providerTestStatus = "${provider.name}: ${res.models.size} models found (${res.freeModels.size} free) in ${res.latencyMs}ms",
                        bannerMessage = "Discovered ${res.models.size} models (${res.freeModels.size} free) on ${provider.name}.",
                        isErrorBanner = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        providerTestStatus = "${provider.name}: ${res.errorMessage}",
                        bannerMessage = res.errorMessage ?: "Model discovery failed.",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    fun selectBestFreeModel(provider: CustomAiProvider) {
        val freePick = provider.freeModels.firstOrNull()
            ?: provider.discoveredModels.firstOrNull {
                CustomApiProviderService.isLikelyFreeModel(it, provider.baseUrl)
            }
        if (freePick == null) {
            showBanner("Tap 'Models' first to discover free models on ${provider.name}.", isError = true)
            return
        }
        saveCustomProvider(provider.copy(modelId = freePick), null)
        showBanner("Selected free model '$freePick' on ${provider.name}.")
    }

    fun addProviderFromTemplate(template: FreeProviderTemplate, apiKeyPlaintext: String?) {
        val hasPrimary = customProviders.value.any { !it.isFallback }
        val nextPriority = (customProviders.value.maxOfOrNull { it.priority } ?: 0) + 1
        val provider = CustomAiProvider(
            id = "prov_${UUID.randomUUID().toString().take(8)}",
            name = template.name,
            baseUrl = template.baseUrl,
            endpoint = template.endpoint,
            modelId = template.defaultFreeModel,
            enabled = true,
            priority = nextPriority,
            isFallback = hasPrimary,
            hasApiKeyStored = !apiKeyPlaintext.isNullOrBlank(),
            freeModels = listOf(template.defaultFreeModel),
        )
        saveCustomProvider(provider, apiKeyPlaintext)
    }

    // --- Direct Google Gemini REST (no Firebase required) ---
    fun saveGeminiDirectKey(apiKeyPlaintext: String) {
        val clean = apiKeyPlaintext.trim()
        if (clean.isBlank()) {
            secretVault.deleteSecret(GEMINI_DIRECT_KEY_ALIAS)
            _uiState.update { it.copy(geminiDirectKeyConfigured = false, geminiTestStatus = "Key cleared", bannerMessage = "Cleared Gemini Direct API key.") }
            return
        }
        val ok = secretVault.saveSecret(GEMINI_DIRECT_KEY_ALIAS, clean)
        _uiState.update {
            it.copy(
                geminiDirectKeyConfigured = ok,
                geminiTestStatus = if (ok) "Key saved encrypted in Android Keystore" else "Failed to encrypt key",
                bannerMessage = if (ok) "Saved Gemini Direct API key securely (no Firebase needed)." else "Keystore error.",
                isErrorBanner = !ok,
            )
        }
    }

    fun setGeminiDirectModel(modelId: String) {
        _uiState.update { it.copy(geminiDirectModelId = modelId.trim().ifBlank { GeminiDirectClient.DEFAULT_MODEL }) }
    }

    fun discoverGeminiModels() {
        val key = secretVault.readSecret(GEMINI_DIRECT_KEY_ALIAS).orEmpty()
        viewModelScope.launch {
            _uiState.update { it.copy(geminiTestStatus = "Querying Gemini /v1beta/models...") }
            val res = geminiDirectClient.discoverModels(key)
            if (res.ok) {
                _uiState.update {
                    it.copy(
                        geminiDiscoveredModels = res.models,
                        geminiFreeModels = res.freeModels,
                        geminiDirectModelId = res.freeModels.firstOrNull()
                            ?: res.models.firstOrNull { m -> m.contains("flash") }
                            ?: res.models.first(),
                        geminiTestStatus = "Found ${res.models.size} models (${res.freeModels.size} free tier) in ${res.latencyMs}ms",
                        bannerMessage = "Gemini Direct OK: ${res.models.size} models (${res.freeModels.size} free).",
                        isErrorBanner = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        geminiTestStatus = res.errorMessage,
                        bannerMessage = res.errorMessage ?: "Gemini model discovery failed.",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    // --- Freesound Official API v2 Sample Catalog & Private Offline Cache ---
    fun saveFreesoundKey(apiKeyPlaintext: String) {
        val clean = apiKeyPlaintext.trim()
        if (clean.isBlank()) {
            secretVault.deleteSecret(FREESOUND_KEY_ALIAS)
            _uiState.update { it.copy(freesoundKeyConfigured = false, freesoundStatus = "Token cleared") }
            return
        }
        val ok = secretVault.saveSecret(FREESOUND_KEY_ALIAS, clean)
        _uiState.update {
            it.copy(
                freesoundKeyConfigured = ok,
                freesoundStatus = if (ok) "Freesound API token saved in Keystore." else "Keystore error.",
            )
        }
    }

    fun searchFreesound(query: String, licenseFilter: String = "ALL") {
        val token = secretVault.readSecret(FREESOUND_KEY_ALIAS).orEmpty()
        _uiState.update { it.copy(freesoundSearching = true, freesoundStatus = "Searching Freesound...") }
        viewModelScope.launch {
            val outcome = freesoundClient.searchSamples(token, query, licenseFilter)
            _uiState.update {
                it.copy(
                    freesoundSearching = false,
                    freesoundResults = outcome.results,
                    freesoundStatus = if (outcome.ok) "Found ${outcome.results.size} licensed samples." else outcome.errorMessage,
                    bannerMessage = outcome.errorMessage ?: "Found ${outcome.results.size} Freesound samples.",
                    isErrorBanner = !outcome.ok,
                )
            }
        }
    }

    fun cacheFreesoundSample(item: FreesoundSampleResult) {
        viewModelScope.launch {
            _uiState.update { it.copy(freesoundStatus = "Caching '${item.name}' offline...") }
            val file = freesoundClient.downloadPreviewToCache(context, item)
            if (file != null) {
                val sample = AudioSampleItem(
                    id = "fs_${item.id}",
                    name = item.name,
                    uriString = Uri.fromFile(file).toString(),
                    mimeType = "audio/mpeg",
                    sizeBytes = file.length(),
                    durationMs = (item.durationSec * 1000.0).toLong(),
                    tags = item.tags,
                    author = item.author,
                    source = "Freesound",
                    sourceUrl = item.sourceUrl,
                    license = item.license,
                    commercialAllowed = item.commercialAllowed,
                    attributionRequired = item.attributionRequired,
                    isCachedOffline = true,
                )
                repository.saveSample(sample)
                val cacheBytes = freesoundClient.getCacheSizeBytes(context)
                _uiState.update {
                    it.copy(
                        sampleCacheSizeBytes = cacheBytes,
                        freesoundStatus = "Cached '${item.name}' (${item.license}).",
                        bannerMessage = "Cached '${item.name}' to offline library (${item.license}).",
                        isErrorBanner = false,
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        freesoundStatus = "Download failed for '${item.name}'.",
                        bannerMessage = "Failed to cache preview for '${item.name}'.",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    fun clearSampleCache() {
        val removed = freesoundClient.clearCache(context)
        val size = freesoundClient.getCacheSizeBytes(context)
        _uiState.update {
            it.copy(
                sampleCacheSizeBytes = size,
                freesoundStatus = "Cleared $removed cached preview file(s).",
                bannerMessage = "Sample cache cleared ($removed file(s) removed).",
                isErrorBanner = false,
            )
        }
    }

    fun runFailoverTest() {
        viewModelScope.launch {
            val list = customProviders.value
            _uiState.update { it.copy(providerTestStatus = "Testing provider failover chain...") }
            val res = customApiService.sendWithFailover(
                providers = list,
                keyLookup = { id -> secretVault.readSecret(id) },
                systemPrompt = "You are a health check endpoint.",
                userPrompt = "Reply with OK.",
                maxTokens = 16,
            )
            val msg = if (res.ok) "Failover succeeded via ${res.providerName} (${res.latencyMs}ms)." else "Failover failed: ${res.errorMessage}"
            _uiState.update { it.copy(providerTestStatus = msg, bannerMessage = msg, isErrorBanner = !res.ok) }
        }
    }

    // --- AI Director Mode, Criteria Spec & Prompt ---
    fun setIntelligenceMode(mode: IntelligenceMode) {
        _uiState.update { it.copy(intelligenceMode = mode) }
        viewModelScope.launch { prefs.setIntelligenceMode(mode) }
    }

    fun updatePromptBrief(text: String) {
        _uiState.update { it.copy(promptBrief = text) }
    }

    fun updateCriteriaSpec(transform: (AiCriteriaSpec) -> AiCriteriaSpec) {
        _uiState.update { it.copy(criteriaSpec = transform(it.criteriaSpec)) }
    }

    fun applyCriteriaToCurrentProject() {
        val c = _uiState.value.criteriaSpec
        val brief = c.buildAugmentedBrief(_uiState.value.promptBrief, samples.value)
        startAutopilotTrackCreation(customBrief = brief, useCriteria = true)
    }

    fun updateRawJsonEditor(text: String) {
        _uiState.update { it.copy(rawPlanJsonEditor = text) }
    }

    // --- Autopilot 17-Step Workflow ---
    fun startAutopilotTrackCreation(customBrief: String? = null, useCriteria: Boolean = true) {
        val brief = (customBrief ?: _uiState.value.promptBrief).trim()
        if (brief.isEmpty()) {
            showBanner("Entrez un brief musical ou des critères avant de lancer.", isError = true)
            return
        }
        autopilotJob?.cancel()
        val steps = director.defaultAutopilotSteps()
        val activeCriteria = if (useCriteria) _uiState.value.criteriaSpec else null
        _uiState.update {
            it.copy(
                promptBrief = if (customBrief == null) brief else it.promptBrief,
                intelligenceMode = IntelligenceMode.AUTOPILOT,
                autopilotSteps = steps,
                autopilotRunning = true,
                autopilotPaused = false,
                bannerMessage = null,
            )
        }
        viewModelScope.launch { prefs.setIntelligenceMode(IntelligenceMode.AUTOPILOT) }

        autopilotJob = viewModelScope.launch {
            try {
                val previous = _uiState.value.currentProject
                pushUndo(previous)
                repository.saveSnapshot(
                    project = previous,
                    label = "Pre-Autopilot v${previous.versionNumber}",
                    reason = "Automatic safety checkpoint before AI Autopilot run",
                    sourceMode = "Safety Backup",
                )

                val currentPrefs = prefsState.value
                val activeLocal = modelManager.models.value.firstOrNull { it.spec.id == currentPrefs.activeLocalModelId }?.spec?.name

                markStep(1, AutopilotStepStatus.RUNNING, "Parsing musical brief & criteria...")
                val outcome = director.orchestrateFromBrief(
                    brief = brief,
                    preferredProvider = currentPrefs.preferredProvider,
                    routingMode = currentPrefs.routingMode,
                    activeLocalModelName = activeLocal,
                    nativeLocalRuntimeActive = modelManager.isNativeRuntimeBundled && activeLocal != null,
                    customProviders = customProviders.value,
                    keyLookup = { id -> secretVault.readSecret(id) },
                    geminiApiKey = secretVault.readSecret(GEMINI_DIRECT_KEY_ALIAS),
                    geminiModelId = _uiState.value.geminiDirectModelId,
                    memories = memories.value,
                    availableSamples = samples.value,
                    criteriaSpec = activeCriteria,
                    seed = _uiState.value.randomConfig.seed,
                    randomnessPercent = _uiState.value.randomConfig.randomnessPercent,
                    existingProject = previous,
                    lockedElements = _uiState.value.randomConfig.lockedElements,
                    autoFallbackLocalToCloud = currentPrefs.autoFallbackLocalToCloud,
                    onActivity = { entry -> viewModelScope.launch { repository.logActivity(entry) } },
                )

                _uiState.update {
                    it.copy(
                        aiStatus = outcome.engineStatus,
                        lastValidationReport = outcome.validationReport,
                        compiledCommands = outcome.compiledCommands,
                        rawPlanJsonEditor = outcome.validationReport.rawJsonPreview,
                        aiQuickIdeas = outcome.validatedPlan?.creativeIdeas.orEmpty(),
                        aiSuggestedActions = outcome.validatedPlan?.suggestedQuickActions.orEmpty(),
                        bannerMessage = outcome.errorBanner,
                        isErrorBanner = outcome.errorBanner != null,
                    )
                }

                val details = listOf(
                    "Genre: ${outcome.project.genre} • Mood validated",
                    "${outcome.project.bpm} BPM • ${outcome.project.rootKey.displayName} ${outcome.project.scale.displayName}",
                    "Chords: ${outcome.project.chords.joinToString(" - ") { it.symbol }}",
                    "Melody generated on ${outcome.project.tracks.firstOrNull { it.type == TrackType.MAIN_MELODY }?.notes?.size ?: 0} events",
                    "Sub & Main bass anchored to root progression",
                    "Synth presets assigned (${outcome.project.tracks.count { !it.type.isPercussive }} tracks)",
                    "13-voice Pattern A/B/C/D groove banks programmed",
                    "Samples mapped (${samples.value.size} user + internal DSP)",
                    "${outcome.project.arrangement.size} sections (${outcome.project.totalBars} bars, ~${outcome.project.durationSeconds}s)",
                    "Humanize swing=${(outcome.project.swing * 100).toInt()}% applied",
                    "Reverb=${(outcome.project.mix.reverbMix * 100).toInt()}% • Sidechain=${(outcome.project.mix.sidechainAmount * 100).toInt()}%",
                    "Stereo width ${(outcome.project.mix.stereoWidth * 100).toInt()}% balanced",
                    "Target ${outcome.project.mastering.targetLufs} LUFS • ${outcome.project.mastering.presetName}",
                    "AI Music Script compiled (${outcome.project.script.lines().size} lines)",
                    "Snapshot v${outcome.project.versionNumber} saved locally",
                    "MIDI, WAV & SVG Cover pipelines ready",
                )

                markStep(1, AutopilotStepStatus.DONE, outcome.sourceLabel)
                for (stepNum in 2..17) {
                    while (_uiState.value.autopilotPaused) {
                        markStep(stepNum, AutopilotStepStatus.PAUSED, "Paused by user")
                        delay(200)
                    }
                    markStep(stepNum, AutopilotStepStatus.RUNNING, details[stepNum - 2])
                    delay(120)
                    markStep(stepNum, AutopilotStepStatus.DONE, details[stepNum - 2])
                }

                audioEngine.updateProject(outcome.project)
                repository.saveProject(outcome.project)
                repository.saveSnapshot(
                    project = outcome.project,
                    label = "Autopilot v${outcome.project.versionNumber}",
                    reason = brief.take(72),
                    sourceMode = outcome.sourceLabel,
                )
                _activeProjectId.value = outcome.project.id
                _uiState.update {
                    it.copy(
                        currentProject = outcome.project,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        copilotSuggestions = director.generateCopilotSuggestions(outcome.project, samples.value),
                        harmonicReport = MusicTheory.validateHarmonicCoherence(outcome.project),
                        compositionProposals = CompositionVariantGenerator.generateBatch(outcome.project, outcome.project.randomSeed),
                        scriptBundle = MusicScriptGenerator.buildBundle(outcome.project),
                        activeCover = it.activeCover.copy(
                            projectId = outcome.project.id,
                            title = outcome.project.title,
                            subtitle = "${outcome.project.genre} • ${outcome.project.bpm} BPM • ${outcome.project.rootKey.displayName} ${outcome.project.scale.displayName}",
                        ),
                        autopilotRunning = false,
                        autopilotPaused = false,
                        bannerMessage = outcome.errorBanner ?: "Created '${outcome.project.title}' (${outcome.project.bpm} BPM, ~${outcome.project.durationSeconds}s).",
                        isErrorBanner = outcome.errorBanner != null,
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(autopilotRunning = false, autopilotPaused = false) }
                throw e
            } catch (e: Exception) {
                StudioErrorLogger.error("Autopilot", "Erreur pipeline Autopilot", e)
                _uiState.update {
                    it.copy(
                        autopilotRunning = false,
                        autopilotPaused = false,
                        bannerMessage = "Autopilot error: ${e.localizedMessage}",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    private fun markStep(index: Int, status: AutopilotStepStatus, detail: String) {
        _uiState.update { state ->
            state.copy(
                autopilotSteps = state.autopilotSteps.map {
                    if (it.index == index) it.copy(status = status, detail = detail) else it
                }
            )
        }
    }

    fun pauseAutopilot() = _uiState.update { it.copy(autopilotPaused = true) }
    fun resumeAutopilot() = _uiState.update { it.copy(autopilotPaused = false) }

    fun stopAutopilot() {
        autopilotJob?.cancel()
        autopilotJob = null
        _uiState.update {
            it.copy(
                autopilotRunning = false,
                autopilotPaused = false,
                bannerMessage = "Autopilot stopped. Previous project version preserved.",
                isErrorBanner = false,
            )
        }
    }

    fun applyDirective(directiveKey: String, label: String) {
        viewModelScope.launch {
            val prev = _uiState.value.currentProject
            pushUndo(prev)
            repository.saveSnapshot(prev, "Before $label", "Auto-backup before AI directive", "Safety Backup")
            val nextSeed = _uiState.value.randomConfig.seed + 1L
            val nextProject = AlgorithmicMusicEngine.applyDirective(
                project = prev,
                directive = directiveKey,
                seed = nextSeed,
                randomnessPercent = _uiState.value.randomConfig.randomnessPercent,
            )
            audioEngine.updateProject(nextProject)
            repository.saveProject(nextProject)
            repository.saveSnapshot(nextProject, "$label v${nextProject.versionNumber}", "AI Directive: $directiveKey", "AI Director")
            repository.logActivity(
                AiActivityEntry(
                    id = "dir_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.CREATIVE_ASSISTANT,
                    title = "Applied: $label",
                    detail = "Seed $nextSeed • Randomness ${_uiState.value.randomConfig.randomnessPercent}%",
                    sourceLabel = "AI Director",
                )
            )
            _uiState.update {
                it.copy(
                    currentProject = nextProject,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    scriptBundle = MusicScriptGenerator.buildBundle(nextProject),
                    randomConfig = it.randomConfig.copy(seed = nextSeed),
                    copilotSuggestions = director.generateCopilotSuggestions(nextProject, samples.value),
                    harmonicReport = MusicTheory.validateHarmonicCoherence(nextProject),
                    bannerMessage = "Applied '$label' (snapshot v${prev.versionNumber} preserved).",
                    isErrorBanner = false,
                )
            }
        }
    }

    fun keepCurrentVersion(label: String = "Kept Version") {
        viewModelScope.launch {
            val cur = _uiState.value.currentProject
            repository.saveSnapshot(cur, "$label v${cur.versionNumber}", "Manually pinned by user", "User Pin")
            showBanner("Saved snapshot '$label v${cur.versionNumber}'.")
        }
    }

    fun duplicateCurrentProject() {
        viewModelScope.launch {
            val cur = _uiState.value.currentProject
            val copy = cur.copy(
                id = "proj_${UUID.randomUUID().toString().take(8)}",
                title = "${cur.title} (Copy)",
                versionNumber = 1,
                updatedAtMs = System.currentTimeMillis(),
            )
            repository.saveProject(copy)
            repository.saveSnapshot(copy, "Duplicated", "Copied from ${cur.title}", "User Action")
            openProject(copy)
            showBanner("Duplicated project as '${copy.title}'.")
        }
    }

    fun toggleProjectFavorite() {
        mutateProject(saveSnapshot = false, recordUndo = false) { p -> p.copy(favorite = !p.favorite) }
    }

    fun restoreSnapshot(snapshot: ProjectSnapshot) {
        viewModelScope.launch {
            pushUndo(_uiState.value.currentProject)
            val restored = snapshot.project.copy(updatedAtMs = System.currentTimeMillis())
            audioEngine.updateProject(restored)
            repository.saveProject(restored)
            repository.logActivity(
                AiActivityEntry(
                    id = "rst_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.DECISION_ENGINE,
                    title = "Restored snapshot: ${snapshot.label}",
                    detail = "${restored.bpm} BPM • ${restored.rootKey.displayName} ${restored.scale.displayName}",
                    sourceLabel = "History",
                )
            )
            _uiState.update {
                it.copy(
                    currentProject = restored,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    scriptBundle = MusicScriptGenerator.buildBundle(restored),
                    harmonicReport = MusicTheory.validateHarmonicCoherence(restored),
                    copilotSuggestions = director.generateCopilotSuggestions(restored, samples.value),
                    bannerMessage = "Restored '${snapshot.label}'.",
                    isErrorBanner = false,
                )
            }
        }
    }

    fun openProject(project: MusicProject) {
        audioEngine.updateProject(project)
        _activeProjectId.value = project.id
        _uiState.update {
            it.copy(
                currentProject = project,
                scriptBundle = MusicScriptGenerator.buildBundle(project),
                copilotSuggestions = director.generateCopilotSuggestions(project, samples.value),
            )
        }
        viewModelScope.launch { prefs.setLastProjectId(project.id) }
    }

    // --- Schema Validation Inspector ---
    fun validateAndApplyJsonEditor() {
        viewModelScope.launch {
            val raw = _uiState.value.rawPlanJsonEditor
            val (report, updatedProject) = director.validateAndApplyRawJson(
                rawJson = raw,
                source = "JSON Plan Inspector",
                existingProject = _uiState.value.currentProject,
                seed = _uiState.value.randomConfig.seed,
                randomnessPercent = _uiState.value.randomConfig.randomnessPercent,
                lockedElements = _uiState.value.randomConfig.lockedElements,
            )
            if (report.isValid && updatedProject != null) {
                pushUndo(_uiState.value.currentProject)
                repository.saveSnapshot(_uiState.value.currentProject, "Pre-JSON Apply", "Backup before schema apply", "Safety Backup")
                audioEngine.updateProject(updatedProject)
                repository.saveProject(updatedProject)
                val cmds = report.sanitizedPlan?.let { MusicDirectorCommand.compileFromValidatedPlan(it) }.orEmpty()
                repository.logActivity(
                    AiActivityEntry(
                        id = "val_${UUID.randomUUID().toString().take(6)}",
                        timestampMs = System.currentTimeMillis(),
                        role = AiRole.DECISION_ENGINE,
                        title = "JSON plan validated & executed",
                        detail = "${cmds.size} safe commands applied (${report.warnings.size} warnings)",
                        sourceLabel = "Schema Validator",
                    )
                )
                _uiState.update {
                    it.copy(
                        currentProject = updatedProject,
                        canUndo = undoStack.isNotEmpty(),
                        canRedo = redoStack.isNotEmpty(),
                        scriptBundle = MusicScriptGenerator.buildBundle(updatedProject),
                        lastValidationReport = report,
                        compiledCommands = cmds,
                        rawPlanJsonEditor = report.rawJsonPreview,
                        bannerMessage = "Plan validated & applied (${cmds.size} commands).",
                        isErrorBanner = false,
                    )
                }
            } else {
                repository.logActivity(
                    AiActivityEntry(
                        id = "blk_${UUID.randomUUID().toString().take(6)}",
                        timestampMs = System.currentTimeMillis(),
                        role = AiRole.DECISION_ENGINE,
                        title = "Schema validator blocked invalid plan",
                        detail = report.errors.joinToString("; "),
                        sourceLabel = "Schema Validator",
                        isWarning = true,
                    )
                )
                _uiState.update {
                    it.copy(
                        lastValidationReport = report,
                        bannerMessage = "Validation blocked: ${report.errors.firstOrNull() ?: "Invalid JSON"}",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    // --- Random Creative ---
    fun setRandomnessPercent(percent: Int) {
        _uiState.update { it.copy(randomConfig = it.randomConfig.copy(randomnessPercent = percent.coerceIn(0, 100))) }
    }

    fun setRandomSeed(seed: Long) {
        _uiState.update { it.copy(randomConfig = it.randomConfig.copy(seed = seed)) }
    }

    fun toggleLockElement(key: String) {
        _uiState.update { state ->
            val next = state.randomConfig.lockedElements.toMutableSet()
            if (!next.add(key)) next.remove(key)
            state.copy(randomConfig = state.randomConfig.copy(lockedElements = next))
        }
    }

    fun generateRandomTrack(newSeed: Long? = null) {
        val seed = newSeed ?: (System.currentTimeMillis() % 999999L)
        viewModelScope.launch {
            val prev = _uiState.value.currentProject
            pushUndo(prev)
            repository.saveSnapshot(prev, "Before Surprise Me", "Safety backup before random track", "Safety Backup")
            val genres = listOf("Deep House", "Synthwave", "Lo-Fi Chill", "Techno", "Ambient", "Trap", "Jazz Hop")
            val keys = listOf("F#", "A", "C", "D", "E", "G", "B")
            val rng = kotlin.random.Random(seed)
            val brief = "Surprise ${genres.random(rng)} track in ${keys.random(rng)} minor"
            val plan = BriefParser.parseToPlan(brief)
            val report = director.validator.validatePlanObject(plan, "Random Creative (seed=$seed)")
            val nextProject = AlgorithmicMusicEngine.materializeFromPlan(
                plan = report.sanitizedPlan ?: plan,
                promptBrief = brief,
                seed = seed,
                randomnessPercent = _uiState.value.randomConfig.randomnessPercent,
                existingProject = prev,
                lockedElements = _uiState.value.randomConfig.lockedElements,
            )
            audioEngine.updateProject(nextProject)
            repository.saveProject(nextProject)
            repository.saveSnapshot(nextProject, "Random Seed #$seed", brief, "Random Creative")
            _uiState.update {
                it.copy(
                    currentProject = nextProject,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    scriptBundle = MusicScriptGenerator.buildBundle(nextProject),
                    randomConfig = it.randomConfig.copy(seed = seed),
                    lastValidationReport = report,
                    rawPlanJsonEditor = report.rawJsonPreview,
                    bannerMessage = "Generated '${nextProject.title}' (Seed #$seed).",
                    isErrorBanner = false,
                )
            }
        }
    }

    // --- Export MIDI & WAV ---
    fun exportMidi() {
        viewModelScope.launch {
            val artifact = withContext(Dispatchers.IO) {
                AudioAndMidiExporter.exportMidi(context, _uiState.value.currentProject)
            }
            _uiState.update {
                it.copy(
                    lastExport = artifact,
                    bannerMessage = "Exported ${artifact.fileName} (${artifact.sizeBytes} bytes).",
                    isErrorBanner = false,
                )
            }
        }
    }

    fun exportTranscribedNotesMidi() {
        val notes = _uiState.value.transcribedNotes
        if (notes.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "No transcribed notes to export.", isErrorBanner = true) }
            return
        }
        val bpm = _uiState.value.audioAnalysisReport?.detectedBpm ?: _uiState.value.currentProject.bpm
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportTranscribedNotesMidi(context, notes, bpm, _uiState.value.currentProject.title)
                }
            }.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Exported ${artifact.fileName} (${notes.size} mono notes).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(bannerMessage = "MIDI export failed: ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun importSampleUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    var displayName = "audio_sample.wav"
                    var fileSize = 0L
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            val sizeIdx = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                            if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                            if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                        }
                    }
                    val mime = context.contentResolver.getType(uri) ?: "audio/*"
                    val decoded = AudioFileDecoder.decodeUriToMonoPcm(context, uri, maxDurationSec = 15.0).getOrNull()
                    val peaks = decoded?.let { AudioFileDecoder.computeWaveformPeaks(it.pcmMono, 48) }.orEmpty()
                    val durationMs = decoded?.let { (it.durationSec * 1000.0).toLong() } ?: 0L
                    val report = decoded?.let {
                        AudioToMidiAnalyzer.analyzeFullReport(
                            pcm = it.pcmMono,
                            sampleRate = it.sampleRate,
                            fallbackBpm = _uiState.value.currentProject.bpm,
                            maxSteps = 32,
                        )
                    }
                    val item = AudioSampleItem(
                        id = uri.toString(),
                        name = displayName,
                        uriString = uri.toString(),
                        mimeType = mime,
                        sizeBytes = fileSize,
                        durationMs = durationMs,
                        bpm = report?.detectedBpm,
                        musicalKey = report?.let { "${it.detectedKey.displayName} ${it.detectedScale.displayName}" },
                        waveformPeaks = peaks,
                    )
                    repository.saveSample(item)
                    item
                }
            }.onSuccess { item ->
                _uiState.update {
                    it.copy(
                        bannerMessage = "Imported sample \"${item.name}\" (saved persistently in Room).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("SampleImport", "Échec import sample SAF", err)
                _uiState.update {
                    it.copy(bannerMessage = "Sample import failed: ${err.message}", isErrorBanner = true)
                }
            }
        }
    }

    fun updateSample(sample: AudioSampleItem) {
        viewModelScope.launch {
            runCatching { repository.saveSample(sample) }
                .onFailure { err ->
                    _uiState.update { it.copy(bannerMessage = "Failed to save sample metadata: ${err.message}", isErrorBanner = true) }
                }
        }
    }

    fun deleteSample(id: String) {
        viewModelScope.launch {
            runCatching { repository.deleteSample(id) }
                .onFailure { err ->
                    _uiState.update { it.copy(bannerMessage = "Failed to remove sample: ${err.message}", isErrorBanner = true) }
                }
        }
    }

    fun showErrorBanner(message: String) {
        _uiState.update { it.copy(bannerMessage = message, isErrorBanner = true) }
    }

    fun setExportBitDepth(bits: Int) {
        _uiState.update { it.copy(exportBitDepth = if (bits == 24) 24 else 16) }
    }

    fun exportWav(bitsPerSample: Int = _uiState.value.exportBitDepth) {
        val validBits = if (bitsPerSample == 24) 24 else 16
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportWavLoop(
                        context = context,
                        project = _uiState.value.currentProject,
                        engine = audioEngine,
                        loops = 2,
                        bitsPerSample = validBits,
                    )
                }
            }.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Rendered ${artifact.fileName} (${artifact.sizeBytes / 1024} KB Stereo ${validBits}-bit WAV).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("ExportWav", "Échec rendu WAV", err)
                _uiState.update { it.copy(bannerMessage = "WAV render failed: ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun exportArrangementWav(bitsPerSample: Int = _uiState.value.exportBitDepth) {
        val validBits = if (bitsPerSample == 24) 24 else 16
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportArrangementWav(
                        context = context,
                        project = _uiState.value.currentProject,
                        engine = audioEngine,
                        bitsPerSample = validBits,
                    )
                }
            }.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Rendered arrangement ${artifact.fileName} (${artifact.sizeBytes / 1024} KB, ${validBits}-bit).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("ExportArrangement", "Échec export arrangement WAV", err)
                _uiState.update { it.copy(bannerMessage = "Arrangement export failed: ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun exportTrackStems(bitsPerSample: Int = _uiState.value.exportBitDepth) {
        val validBits = if (bitsPerSample == 24) 24 else 16
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportTrackStems(
                        context = context,
                        project = _uiState.value.currentProject,
                        engine = audioEngine,
                        bitsPerSample = validBits,
                    )
                }
            }.onSuccess { stems ->
                _uiState.update {
                    it.copy(
                        lastStemExports = stems,
                        lastExport = stems.firstOrNull() ?: it.lastExport,
                        bannerMessage = "Exported ${stems.size} stereo ${validBits}-bit WAV stems.",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("ExportStems", "Échec export stems", err)
                _uiState.update { it.copy(bannerMessage = "Stems export failed: ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun exportStemsZip(bitsPerSample: Int = _uiState.value.exportBitDepth) {
        val validBits = if (bitsPerSample == 24) 24 else 16
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportStemsZip(
                        context = context,
                        project = _uiState.value.currentProject,
                        engine = audioEngine,
                        bitsPerSample = validBits,
                    )
                }
            }.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Pack ZIP exporté : ${artifact.fileName} (${artifact.sizeBytes / 1024} Ko, ${validBits}-bit).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("ExportStemsZip", "Échec export pack ZIP", err)
                _uiState.update { it.copy(bannerMessage = "Échec export ZIP : ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun exportFlac(bitsPerSample: Int = _uiState.value.exportBitDepth) {
        val validBits = if (bitsPerSample == 24) 24 else 16
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportFlac(
                        context = context,
                        project = _uiState.value.currentProject,
                        engine = audioEngine,
                        bitDepth = validBits,
                    )
                }
            }.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Exported lossless ${artifact.fileName} (${artifact.sizeBytes / 1024} KB, ${validBits}-bit FLAC).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("ExportFlac", "Échec export FLAC", err)
                _uiState.update { it.copy(bannerMessage = "FLAC export failed: ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun exportCompressedAudio() {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    AudioAndMidiExporter.exportCompressedAudio(
                        context = context,
                        project = _uiState.value.currentProject,
                        engine = audioEngine,
                    )
                }
            }.onSuccess { artifact ->
                _uiState.update {
                    it.copy(
                        lastExport = artifact,
                        bannerMessage = "Exported compressed audio ${artifact.fileName} (${artifact.sizeBytes / 1024} KB).",
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                StudioErrorLogger.error("ExportAudio", "Échec export compressé", err)
                _uiState.update { it.copy(bannerMessage = "Compressed export failed: ${err.message}", isErrorBanner = true) }
            }
        }
    }

    fun assignSampleToDrumVoice(sampleItem: com.example.domain.model.AudioSampleItem, voice: DrumVoice) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val uri = Uri.parse(sampleItem.uriString)
                    val decoded = AudioFileDecoder.decodeUriToMonoPcm(context, uri).getOrThrow()
                    val fullPcm = decoded.pcmMono
                    val startIdx = (fullPcm.size * sampleItem.trimStartFraction.coerceIn(0f, 0.95f)).toInt().coerceIn(0, (fullPcm.size - 1).coerceAtLeast(0))
                    val endIdx = (fullPcm.size * sampleItem.trimEndFraction.coerceIn(0.05f, 1f)).toInt().coerceIn((startIdx + 1).coerceAtMost(fullPcm.size), fullPcm.size)
                    val trimmed = if (fullPcm.isNotEmpty() && startIdx < endIdx) {
                        fullPcm.copyOfRange(startIdx, endIdx)
                    } else fullPcm
                    trimmed to decoded.sampleRate
                }
            }.onSuccess { (pcm, sampleRate) ->
                DspAudioEngine.assignSampleToVoice(voice, pcm, sampleRate)
                showBanner("Assigned trimmed sample '${sampleItem.name}' (${sampleRate} Hz) to drum voice ${voice.name}.")
            }.onFailure { err ->
                showBanner("Failed to assign sample: ${err.message}", isError = true)
            }
        }
    }

    fun clearSampleFromDrumVoice(voice: DrumVoice) {
        DspAudioEngine.clearSampleForVoice(voice)
        showBanner("Cleared custom sample for drum voice ${voice.name}.")
    }

    fun isDrumVoiceSampleAssigned(voice: DrumVoice): Boolean = DspAudioEngine.isSampleAssigned(voice)

    fun updateTrackEq(trackId: String, lowDb: Float, midDb: Float, highDb: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "EQ $trackId", coalesceKey = "eq_$trackId") { p ->
            val updated = p.tracks.map { trk ->
                if (trk.id == trackId) {
                    trk.copy(
                        eqLowDb = lowDb.coerceIn(-12f, 12f),
                        eqMidDb = midDb.coerceIn(-12f, 12f),
                        eqHighDb = highDb.coerceIn(-12f, 12f),
                    )
                } else trk
            }
            p.copy(tracks = updated)
        }
    }

    fun shareScriptIntent(): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${_uiState.value.currentProject.title} — AI Music Script")
            putExtra(Intent.EXTRA_TEXT, _uiState.value.scriptBundle.structuredScript)
        }
    }

    // --- Local LLM Manager actions ---
    fun activateLocalModel(modelId: String) {
        val (ok, message) = modelManager.activateModel(modelId)
        if (ok) {
            viewModelScope.launch {
                prefs.setActiveLocalModelId(modelId)
                repository.logActivity(
                    AiActivityEntry(
                        id = "llm_${UUID.randomUUID().toString().take(6)}",
                        timestampMs = System.currentTimeMillis(),
                        role = AiRole.DECISION_ENGINE,
                        title = "Verified local model activated",
                        detail = message,
                        sourceLabel = "Local AI Manager",
                    )
                )
            }
            showBanner(message, isError = false)
        } else {
            showBanner(message, isError = true)
        }
    }

    fun deactivateLocalModel(modelId: String) {
        modelManager.deactivateModel(modelId)
        viewModelScope.launch { prefs.setActiveLocalModelId(null) }
    }

    // --- Phase 3: Unified AI Chat, Quick Actions, Prompt Templates & Local Server Scanner ---
    fun sendAiChatMessage(prompt: String, useWikiContext: Boolean = false) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return
        aiChatJob?.cancel()
        aiChatJob = viewModelScope.launch {
            val p = prefsState.value
            val activeLocal = modelManager.models.value.firstOrNull { it.spec.id == p.activeLocalModelId }?.spec?.name
            val wikiCtx = if (useWikiContext) StudioWikiRepository.buildContextSummaryForQuestion(clean) else ""
            val outcome = unifiedAiService.askAssistant(
                userMessage = clean,
                project = _uiState.value.currentProject,
                customSystemPrompt = p.aiSystemPrompt,
                routingMode = p.routingMode,
                preferredProvider = p.preferredProvider,
                autoFallbackBidirectional = p.autoFallbackLocalToCloud,
                customProviders = customProviders.value,
                keyLookup = { id -> secretVault.readSecret(id) },
                geminiApiKey = secretVault.readSecret(GEMINI_DIRECT_KEY_ALIAS),
                geminiModelId = _uiState.value.geminiDirectModelId,
                activeLocalModelName = activeLocal,
                nativeLocalRuntimeActive = modelManager.isNativeRuntimeBundled && activeLocal != null,
                historyLimit = p.aiHistoryLimit,
                wikiContext = wikiCtx,
                recordInHistory = true,
            )
            if (!outcome.ok && !outcome.errorMessage.isNullOrBlank()) {
                StudioErrorLogger.warn("UnifiedAI", outcome.errorMessage)
                showBanner(outcome.errorMessage, isError = true)
            }
        }
    }

    fun runAiQuickTextAction(action: AiTextQuickAction, rawInput: String) {
        val sourceText = rawInput.trim().ifBlank {
            _uiState.value.promptBrief.ifBlank { _uiState.value.currentProject.title }
        }
        sendAiChatMessage("${action.instruction}\n\n$sourceText", useWikiContext = action == AiTextQuickAction.EXPLAIN)
    }

    fun cancelAiChat() {
        aiChatJob?.cancel()
        aiChatJob = null
    }

    fun clearAiChatHistory() {
        unifiedAiService.clearHistory()
    }

    fun setAiSystemPrompt(prompt: String) = viewModelScope.launch { prefs.setAiSystemPrompt(prompt) }
    fun setAiHistoryLimit(limit: Int) = viewModelScope.launch { prefs.setAiHistoryLimit(limit) }
    fun setAutoFallbackLocalToCloud(enabled: Boolean) = viewModelScope.launch { prefs.setAutoFallbackLocalToCloud(enabled) }

    fun scanLocalAiServers(customLanHost: String? = null) {
        viewModelScope.launch {
            _localScanInProgress.value = true
            _uiState.update { it.copy(providerTestStatus = "Scan Mode B (Ollama, LM Studio, llama.cpp)...") }
            val found = runCatching { localServerScanner.scanLocalServers(customLanHost) }
                .onFailure { StudioErrorLogger.warn("LocalScanner", "Erreur scan serveurs locaux", it) }
                .getOrDefault(emptyList())
            _discoveredLocalServers.value = found
            _localScanInProgress.value = false
            val msg = if (found.isEmpty()) {
                "Aucun serveur local détecté sur 127.0.0.1 / 10.0.2.2 (ports 11434, 1234, 8080, 5000)."
            } else {
                "${found.size} serveur(s) local(aux) détecté(s) (meilleur: ${found.first().label} en ${found.first().latencyMs}ms)."
            }
            _uiState.update { it.copy(providerTestStatus = msg, bannerMessage = msg, isErrorBanner = found.isEmpty()) }
        }
    }

    fun connectDiscoveredLocalServer(server: DiscoveredLocalServer) {
        val nextPriority = (customProviders.value.maxOfOrNull { it.priority } ?: 0) + 1
        val provider = CustomAiProvider(
            id = server.id,
            name = server.label,
            baseUrl = server.baseUrl,
            endpoint = server.endpoint,
            modelId = server.defaultModel,
            timeoutSec = 45,
            temperature = 0.7f,
            maxTokens = 1024,
            enabled = true,
            priority = nextPriority,
            isFallback = false,
            hasApiKeyStored = false,
            lastTestStatus = "Détecté (${server.latencyMs}ms)",
            lastLatencyMs = server.latencyMs,
            discoveredModels = server.models,
            freeModels = server.models,
        )
        saveCustomProvider(provider, null)
        showBanner("Serveur local '${server.label}' ajouté avec modèle ${server.defaultModel}.")
    }

    // --- Phase 5: User Synth Presets & Favorites ---
    fun saveOrDuplicateUserPreset(
        basePreset: SynthPreset,
        customName: String,
        overwriteId: String? = null,
        applyToTrack: TrackType? = null,
    ) {
        val saved = userPresetStore.saveOrDuplicatePreset(basePreset, customName, overwriteId)
        if (applyToTrack != null) {
            applySynthPreset(applyToTrack, saved)
        } else {
            showBanner("Preset '${saved.name}' sauvegardé localement.")
        }
    }

    fun deleteUserPreset(presetId: String) {
        if (userPresetStore.deleteUserPreset(presetId)) {
            showBanner("Preset personnel supprimé.")
        }
    }

    fun togglePresetFavorite(presetId: String) {
        val added = userPresetStore.toggleFavorite(presetId)
        showBanner(if (added) "Preset ajouté aux favoris." else "Preset retiré des favoris.")
    }

    fun exportUserPresetsJson(): String = userPresetStore.exportJson()

    fun importUserPresetsJson(rawJson: String) {
        userPresetStore.importJson(rawJson).onSuccess { count ->
            showBanner("$count nouveau(x) preset(s) synthé importé(s).")
        }.onFailure { err ->
            StudioErrorLogger.warn("PresetImport", "Échec import presets JSON", err)
            showBanner("Import presets échoué : ${err.localizedMessage}", isError = true)
        }
    }

    // --- Offline Sound & DSP Preset Manager (Save / Load / Share / Import JSON) ---
    fun saveSoundPreset(
        name: String,
        category: String,
        description: String,
        kind: SoundPresetKind,
        sourceTrackType: TrackType,
        overwriteId: String? = null,
    ) {
        val project = _uiState.value.currentProject
        val sourceTrack = project.tracks.firstOrNull { it.type == sourceTrackType }
            ?: project.tracks.firstOrNull { !it.type.isPercussive }
        val saved = soundPresetStore.saveOrDuplicate(
            name = name,
            category = category,
            kind = kind,
            description = description,
            synthPreset = sourceTrack?.preset,
            mixSettings = project.mix,
            masterGain = project.masterGain,
            targetLufs = project.mastering.targetLufs,
            overwriteId = overwriteId,
        )
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) "Preset « ${saved.name} » enregistré hors ligne."
            else "Preset \"${saved.name}\" saved offline."
        )
    }

    fun loadSoundPreset(bundle: SoundPresetBundle, targetTrackType: TrackType) {
        mutateProject(saveSnapshot = true, recordUndo = true) { p ->
            var next = p
            if (bundle.synthPreset != null && bundle.kind != SoundPresetKind.DSP_FX) {
                next = next.copy(
                    tracks = next.tracks.map { trk ->
                        if (trk.type == targetTrackType && !trk.locked) {
                            trk.copy(preset = bundle.synthPreset)
                        } else trk
                    }
                )
            }
            if (bundle.mixSettings != null && bundle.kind != SoundPresetKind.SYNTH) {
                next = next.copy(mix = bundle.mixSettings)
            }
            if (bundle.masterGain != null && bundle.kind != SoundPresetKind.SYNTH) {
                next = next.copy(masterGain = bundle.masterGain.coerceIn(0f, 1.5f))
            }
            if (bundle.targetLufs != null && bundle.kind != SoundPresetKind.SYNTH) {
                next = next.copy(mastering = next.mastering.copy(targetLufs = bundle.targetLufs.coerceIn(-18f, -7f)))
            }
            next.copy(script = AlgorithmicMusicEngine.generateMusicScript(next))
        }
        val lang = prefsState.value.appLanguage
        val detail = when (bundle.kind) {
            SoundPresetKind.SYNTH -> if (lang == AppLanguage.FR) "sur ${targetTrackType.displayName}" else "on ${targetTrackType.displayName}"
            SoundPresetKind.DSP_FX -> if (lang == AppLanguage.FR) "sur le bus DSP master" else "on master DSP bus"
            SoundPresetKind.COMBINED -> if (lang == AppLanguage.FR) "sur ${targetTrackType.displayName} + DSP master" else "on ${targetTrackType.displayName} + master DSP"
        }
        showBanner(
            if (lang == AppLanguage.FR) "Preset « ${bundle.name} » chargé $detail."
            else "Loaded \"${bundle.name}\" $detail."
        )
    }

    fun duplicateSoundPreset(bundle: SoundPresetBundle) {
        val copy = soundPresetStore.duplicate(bundle)
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) "Copie « ${copy.name} » créée."
            else "Created copy \"${copy.name}\"."
        )
    }

    fun deleteSoundPreset(presetId: String) {
        if (soundPresetStore.delete(presetId)) {
            val lang = prefsState.value.appLanguage
            showBanner(if (lang == AppLanguage.FR) "Preset supprimé." else "Preset deleted.")
        }
    }

    fun toggleSoundPresetFavorite(presetId: String) {
        val added = soundPresetStore.toggleFavorite(presetId)
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) {
                if (added) "Ajouté aux favoris." else "Retiré des favoris."
            } else {
                if (added) "Added to favorites." else "Removed from favorites."
            }
        )
    }

    fun exportAllSoundPresetsJson(): String = soundPresetStore.exportAllUserJson()

    fun exportSingleSoundPresetJson(bundle: SoundPresetBundle): String = soundPresetStore.exportSingleJson(bundle)

    fun shareSoundPresetIntent(bundle: SoundPresetBundle): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Melody Lab Preset — ${bundle.name}")
            putExtra(Intent.EXTRA_TEXT, soundPresetStore.formatShareText(bundle))
        }
    }

    fun shareAllSoundPresetsIntent(): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Melody Lab Studio — Sound Preset Bank")
            putExtra(Intent.EXTRA_TEXT, soundPresetStore.exportAllUserJson())
        }
    }

    fun importSoundPresetsJson(rawJson: String) {
        soundPresetStore.importFromJsonOrShareText(rawJson).onSuccess { count ->
            val lang = prefsState.value.appLanguage
            showBanner(
                if (lang == AppLanguage.FR) "$count preset(s) importé(s) hors ligne."
                else "$count preset(s) imported offline."
            )
        }.onFailure { err ->
            StudioErrorLogger.warn("SoundPresetImport", "Échec import presets sound/DSP", err)
            showBanner(
                if (prefsState.value.appLanguage == AppLanguage.FR) "Import échoué : ${err.localizedMessage}"
                else "Import failed: ${err.localizedMessage}",
                isError = true,
            )
        }
    }

    // --- Phase 6: Theme, Text Scale, Economy Mode, Onboarding, Quick Order, Portable Profile & Diagnostics ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setAccentPalette(accent: AccentPalette) = viewModelScope.launch { prefs.setAccentPalette(accent) }
    fun setAppLanguage(language: AppLanguage) = viewModelScope.launch { prefs.setAppLanguage(language) }
    fun setPreferredProvider(provider: PreferredAiProvider) = viewModelScope.launch { prefs.setPreferredProvider(provider) }
    fun setLowRamMode(enabled: Boolean) = viewModelScope.launch { prefs.setLowRamMode(enabled) }
    fun setAiMemoryEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setAiMemoryEnabled(enabled) }
    fun setTextScale(scale: Float) = viewModelScope.launch { prefs.setTextScale(scale) }
    fun setEconomyMode(enabled: Boolean) = viewModelScope.launch {
        audioEngine.economyMode = enabled
        prefs.setEconomyMode(enabled)
        showBanner(if (enabled) "Mode Économie batterie/RAM activé." else "Mode Studio Pleine Cadence activé.")
    }
    fun completeOnboarding() = viewModelScope.launch { prefs.setHasCompletedOnboarding(true) }
    fun reopenOnboarding() = viewModelScope.launch { prefs.setHasCompletedOnboarding(false) }
    fun updateQuickActionsOrder(order: List<String>) = viewModelScope.launch { prefs.setQuickActionsOrder(order) }

    fun exportPortableProfileJson(): String {
        return PortableProfileManager.exportJson(
            prefs = prefsState.value,
            customProviders = customProviders.value,
            userPresets = userPresets.value,
            favoritePresetIds = favoritePresetIds.value,
            memories = memories.value,
        )
    }

    fun importPortableProfileJson(rawJson: String) {
        PortableProfileManager.validateAndParse(rawJson).onSuccess { dto ->
            viewModelScope.launch {
                val p = dto.preferences
                prefs.applyPortableSettings(
                    themeMode = PortableProfileManager.parseThemeMode(p.themeMode),
                    accentPalette = PortableProfileManager.parseAccentPalette(p.accentPalette),
                    textScale = p.textScale,
                    economyMode = p.economyMode,
                    lowRamMode = p.lowRamMode,
                    aiMemoryEnabled = p.aiMemoryEnabled,
                    routingMode = PortableProfileManager.parseRoutingMode(p.routingMode),
                    intelligenceMode = PortableProfileManager.parseIntelligenceMode(p.intelligenceMode),
                    autoFallbackLocalToCloud = p.autoFallbackLocalToCloud,
                    aiSystemPrompt = p.aiSystemPrompt,
                    aiHistoryLimit = p.aiHistoryLimit,
                    quickActionsOrder = p.quickActionsOrder,
                )
                val existingProvIds = customProviders.value.map { it.id }.toSet()
                var addedProviders = 0
                dto.customProviders.forEach { prov ->
                    if (prov.id !in existingProvIds) {
                        repository.saveProvider(prov.copy(hasApiKeyStored = false))
                        addedProviders++
                    }
                }
                val addedPresets = userPresetStore.applyImported(dto.userPresets, dto.favoritePresetIds)
                val existingMemIds = memories.value.map { it.id }.toSet()
                dto.memories.forEach { mem ->
                    if (mem.id !in existingMemIds) repository.upsertMemory(mem)
                }
                showBanner("Profil MFTH importé : $addedPresets presets, $addedProviders API(s) (sans clés privées).")
            }
        }.onFailure { err ->
            StudioErrorLogger.warn("PortableProfile", "Import profil JSON refusé", err)
            showBanner("Profil invalide : ${err.localizedMessage}", isError = true)
        }
    }

    fun getErrorLogReport(): String = StudioErrorLogger.formatExportReport(BuildConfig.VERSION_NAME)

    fun clearErrorLogs() {
        StudioErrorLogger.clear()
        showBanner("Journal de diagnostic vidé.")
    }

    fun resetToDefaultProject() {
        viewModelScope.launch {
            val prev = _uiState.value.currentProject
            pushUndo(prev)
            repository.saveSnapshot(prev, "Before Reset v${prev.versionNumber}", "Safety backup before reset", "Safety Backup")
            val fresh = AlgorithmicMusicEngine.buildDefaultProject(seed = System.currentTimeMillis() and 0xFFFFFFL)
            audioEngine.updateProject(fresh)
            _activeProjectId.value = fresh.id
            repository.saveProject(fresh)
            prefs.setLastProjectId(fresh.id)
            _uiState.update {
                it.copy(
                    currentProject = fresh,
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    activeCover = CoverDesign(
                        id = "cov_${fresh.id}",
                        projectId = fresh.id,
                        title = fresh.title,
                        subtitle = "${fresh.genre} • ${fresh.bpm} BPM • ${fresh.rootKey.displayName} ${fresh.scale.displayName}",
                        artist = "Melody Lab",
                        album = "V2 Session",
                    ),
                    scriptBundle = MusicScriptGenerator.buildBundle(fresh),
                    harmonicReport = MusicTheory.validateHarmonicCoherence(fresh),
                    copilotSuggestions = director.generateCopilotSuggestions(fresh, samples.value),
                    bannerMessage = "Nouveau projet studio initialisé (v${prev.versionNumber} sauvegardé).",
                    isErrorBanner = false,
                )
            }
        }
    }

    // --- Local AI Memory CRUD ---
    fun addMemory(category: String, key: String, value: String) = viewModelScope.launch {
        if (key.isBlank() || value.isBlank()) return@launch
        repository.upsertMemory(
            AiMemoryPreference(
                id = "mem_${UUID.randomUUID().toString().take(8)}",
                category = category.trim().ifBlank { "Preference" },
                key = key.trim(),
                value = value.trim(),
            )
        )
    }

    fun deleteMemory(id: String) = viewModelScope.launch { repository.deleteMemory(id) }
    fun clearAllMemories() = viewModelScope.launch { repository.clearAllMemories() }

    private val clockFormatter = object : ThreadLocal<java.text.SimpleDateFormat>() {
        override fun initialValue(): java.text.SimpleDateFormat =
            java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
    }

    // --- QoL: Tap Tempo, Reset Mix, Project Duplicate / Delete / Rename ---
    fun tapTempo(nowMs: Long = System.currentTimeMillis()) {
        val last = tapTempoTimestamps.lastOrNull()
        if (last != null && nowMs - last > 2200L) {
            tapTempoTimestamps.clear()
        }
        tapTempoTimestamps.addLast(nowMs)
        while (tapTempoTimestamps.size > 6) tapTempoTimestamps.removeFirst()
        if (tapTempoTimestamps.size >= 2) {
            val intervals = tapTempoTimestamps.zipWithNext { a, b -> b - a }.filter { it in 250L..1200L }.sorted()
            if (intervals.isNotEmpty()) {
                val medianMs = intervals[intervals.size / 2]
                val nextBpm = (60_000.0 / medianMs).toInt().coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
                updateBpm(nextBpm)
                val lang = prefsState.value.appLanguage
                showBanner(
                    if (lang == AppLanguage.FR) "Tap Tempo : $nextBpm BPM"
                    else "Tap Tempo: $nextBpm BPM"
                )
            }
        }
    }

    fun resetMixToClean() {
        mutateProject(saveSnapshot = true, recordUndo = true) { p ->
            p.copy(
                masterGain = 0.88f,
                mix = com.example.domain.model.MixSettings(),
                tracks = p.tracks.map { t ->
                    if (t.locked) t else t.copy(
                        pan = 0f,
                        eqLowDb = 0f,
                        eqMidDb = 0f,
                        eqHighDb = 0f,
                        muted = false,
                        solo = false,
                        volumeAutomation = emptyList(),
                        reverbSendAutomation = emptyList(),
                        delaySendAutomation = emptyList(),
                    )
                },
            )
        }
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) "Mix réinitialisé (annulable avec Undo)."
            else "Mix reset to clean defaults (Undo available)."
        )
    }

    fun duplicateProject(source: MusicProject) {
        val lang = prefsState.value.appLanguage
        val suffix = if (lang == AppLanguage.FR) "(Copie)" else "(Copy)"
        val copy = source.copy(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = "${source.title.take(40)} $suffix",
            versionNumber = 1,
            updatedAtMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            repository.saveProject(copy)
            openProject(copy)
            showBanner(
                if (lang == AppLanguage.FR) "Projet dupliqué : « ${copy.title} »."
                else "Duplicated project: \"${copy.title}\"."
            )
        }
    }

    fun deleteProject(projectId: String) {
        val lang = prefsState.value.appLanguage
        val all = projects.value
        if (all.size <= 1) {
            showBanner(
                if (lang == AppLanguage.FR) "Impossible de supprimer le dernier projet."
                else "Cannot delete the last remaining project.",
                isError = true,
            )
            return
        }
        viewModelScope.launch {
            val wasActive = _uiState.value.currentProject.id == projectId
            repository.deleteProject(projectId)
            if (wasActive) {
                all.firstOrNull { it.id != projectId }?.let { fallback ->
                    openProject(fallback)
                }
            }
            showBanner(
                if (lang == AppLanguage.FR) "Projet supprimé."
                else "Project deleted."
            )
        }
    }

    fun renameCurrentProject(newTitle: String) {
        val clean = newTitle.trim().take(48)
        if (clean.isEmpty()) return
        mutateProject(saveSnapshot = false, recordUndo = true) { p ->
            p.copy(title = clean)
        }
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) "Projet renommé : « $clean »."
            else "Renamed project: \"$clean\"."
        )
    }

    private fun mutateProject(
        saveSnapshot: Boolean,
        recordUndo: Boolean = true,
        undoLabel: String = "Édition Studio",
        coalesceKey: String? = null,
        transform: (MusicProject) -> MusicProject,
    ) {
        val prev = _uiState.value.currentProject
        if (recordUndo) pushUndo(prev, label = undoLabel, coalesceKey = coalesceKey)
        val next = transform(prev).copy(updatedAtMs = System.currentTimeMillis())
        audioEngine.updateProject(next)
        StudioPlaybackCoordinator.updateMetadata(
            title = next.title,
            genre = next.genre,
            bpm = next.bpm,
            slotLabel = next.activePatternSlot.label,
            isPlaying = audioEngine.isPlaying.value,
        )
        _uiState.update {
            it.copy(
                currentProject = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                undoHistoryLabels = currentUndoLabels(),
                redoHistoryLabels = currentRedoLabels(),
            )
        }
        // Debounce rapid slider/control writes to cut SQLite/JSON churn, CPU & battery drain
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            if (!saveSnapshot) {
                kotlinx.coroutines.delay(280L)
            }
            repository.saveProject(next)
            crashRecovery.writeCheckpoint(next, undoLabel)
            if (lastPersistedProjectId != next.id) {
                lastPersistedProjectId = next.id
                prefs.setLastProjectId(next.id)
            }
            if (saveSnapshot) {
                repository.saveSnapshot(next, "Edit v${next.versionNumber}", undoLabel, "Studio")
            }
            val stamp = clockFormatter.get()?.format(java.util.Date()) ?: ""
            _uiState.update { it.copy(autoSaveLabel = "Auto-saved $stamp") }
        }
    }

    // --- Lot 1 Arrangeur Unified Commands, Transport Seek & Loop Zone ---
    fun executeArrangeCommand(
        command: ArrangeCommand,
        saveSnapshot: Boolean = false,
        coalesceKey: String? = null,
    ) {
        mutateProject(
            saveSnapshot = saveSnapshot,
            recordUndo = true,
            undoLabel = command.label,
            coalesceKey = coalesceKey,
        ) { project ->
            ArrangeCommandExecutor.apply(project, command).project
        }
    }

    fun startArrangementFromBar(startBar: Int) {
        val current = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val safeBar = startBar.coerceIn(0, current.totalBars.coerceAtLeast(1))
        val armed = current.copy(arrangePlaybackMode = true, arrangePlayheadBar = safeBar)
        audioEngine.economyMode = prefsState.value.economyMode
        audioFocusBridge.requestFocusAndRegister()
        audioEngine.startArrangement(armed, safeBar)
        _uiState.update { it.copy(currentProject = armed) }
    }

    fun seekArrangementToBar(bar: Int) {
        val current = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val safeBar = bar.coerceIn(0, current.totalBars.coerceAtLeast(1))
        audioEngine.seekToBar(safeBar, current)
        mutateProject(
            saveSnapshot = false,
            recordUndo = false,
            undoLabel = "Position mesure ${safeBar + 1}",
        ) { p -> p.copy(arrangePlayheadBar = safeBar) }
    }

    fun setArrangeLoopZone(enabled: Boolean, startBar: Int, endBar: Int) {
        executeArrangeCommand(ArrangeCommand.SetLoopZone(enabled, startBar, endBar))
    }

    fun setArrangePlaybackMode(enabled: Boolean) {
        executeArrangeCommand(ArrangeCommand.SetPlaybackMode(enabled))
    }

    fun dismissCrashRecoveryNotice() {
        _uiState.update { it.copy(crashRecoveryNotice = null) }
    }

    // --- Lot 3: Library Drop, WAV/MP3/MIDI Import, Studio Open & Isolated/Linked Edits ---
    fun prepareStudioForBlock(blockId: String): Pair<TrackType?, PatternSlot?> {
        val proj = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val blk = proj.arrangeBlocks.firstOrNull { it.id == blockId } ?: return null to null
        val lane = proj.arrangeTracks.firstOrNull { it.id == blk.trackId }
        val resolvedType = blk.sourceTrackType ?: lane?.trackType
        val isIsolated = blk.linkedGroupId == null && (blk.inlineNotes.isNotEmpty() || blk.inlineDrumSteps.isNotEmpty())
        val lang = prefsState.value.appLanguage

        if (blk.sourcePatternSlot != null && blk.linkedGroupId != null) {
            mutateProject(saveSnapshot = false, recordUndo = false) { p ->
                p.copy(activePatternSlot = blk.sourcePatternSlot)
            }
        }
        _uiState.update {
            it.copy(
                editingArrangeBlockId = if (isIsolated) blk.id else null,
                bannerMessage = if (isIsolated) {
                    if (lang == AppLanguage.FR) "Édition isolée « ${blk.label} » (seulement ici)." else "Isolated edit: ${blk.label} (here only)."
                } else {
                    if (lang == AppLanguage.FR) "Édition liée « ${blk.label} » (synchro dans le morceau)." else "Live studio sync: ${blk.label}."
                },
                isErrorBanner = false,
            )
        }
        return resolvedType to blk.sourcePatternSlot
    }

    fun clearEditingArrangeBlock() {
        _uiState.update { it.copy(editingArrangeBlockId = null) }
    }

    fun addLibraryPatternToArrangeur(
        slot: PatternSlot,
        targetTrackId: String? = null,
        atBar: Int? = null,
        bars: Int = 4,
    ) {
        val proj = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val stepsPerBar = SongSampleClock.stepsPerBar(proj.timeSignatureNumerator)
        val lane = proj.arrangeTracks.firstOrNull { it.id == targetTrackId }
            ?: proj.arrangeTracks.firstOrNull { it.trackType == TrackType.DRUMS }
            ?: proj.arrangeTracks.firstOrNull()
            ?: return
        val startStep = ((atBar ?: proj.arrangePlayheadBar).coerceAtLeast(0)) * stepsPerBar
        executeArrangeCommand(
            ArrangeCommand.AddBlock(
                trackId = lane.id,
                kind = ArrangeBlockKind.PATTERN,
                blockLabel = "Pattern ${slot.label}",
                startStep = startStep,
                lengthSteps = (bars.coerceIn(1, 32)) * stepsPerBar,
                sourcePatternSlot = slot,
                sourceTrackType = lane.trackType ?: TrackType.DRUMS,
                linkedGroupId = "grp_pat_${slot.name.lowercase()}",
                colorIndex = lane.colorIndex,
                label = "Déposer Pattern ${slot.label}",
            )
        )
    }

    fun addLibraryTrackLoopToArrangeur(
        trackType: TrackType,
        targetTrackId: String? = null,
        atBar: Int? = null,
        bars: Int = 4,
    ) {
        val proj = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val stepsPerBar = SongSampleClock.stepsPerBar(proj.timeSignatureNumerator)
        val lane = proj.arrangeTracks.firstOrNull { it.id == targetTrackId }
            ?: proj.arrangeTracks.firstOrNull { it.trackType == trackType }
            ?: proj.arrangeTracks.firstOrNull()
            ?: return
        val startStep = ((atBar ?: proj.arrangePlayheadBar).coerceAtLeast(0)) * stepsPerBar
        val kind = if (trackType.isPercussive) ArrangeBlockKind.PATTERN else ArrangeBlockKind.MIDI
        executeArrangeCommand(
            ArrangeCommand.AddBlock(
                trackId = lane.id,
                kind = kind,
                blockLabel = "Boucle ${trackType.shortName}",
                startStep = startStep,
                lengthSteps = (bars.coerceIn(1, 32)) * stepsPerBar,
                sourcePatternSlot = if (trackType.isPercussive) proj.activePatternSlot else null,
                sourceTrackType = trackType,
                linkedGroupId = "grp_trk_${trackType.name.lowercase()}",
                colorIndex = lane.colorIndex,
                label = "Déposer ${trackType.displayName}",
            )
        )
    }

    fun addLibraryAudioClipToArrangeur(
        clipId: String,
        targetTrackId: String? = null,
        atBar: Int? = null,
    ) {
        val proj = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val clip = proj.audioLoopClips.firstOrNull { it.id == clipId } ?: return
        val stepsPerBar = SongSampleClock.stepsPerBar(proj.timeSignatureNumerator)
        val lane = proj.arrangeTracks.firstOrNull { it.id == targetTrackId }
            ?: proj.arrangeTracks.firstOrNull { it.trackType == null }
            ?: proj.arrangeTracks.lastOrNull()
            ?: return
        val startStep = ((atBar ?: proj.arrangePlayheadBar).coerceAtLeast(0)) * stepsPerBar
        executeArrangeCommand(
            ArrangeCommand.AddBlock(
                trackId = lane.id,
                kind = ArrangeBlockKind.AUDIO,
                blockLabel = clip.label.ifBlank { clip.name },
                startStep = startStep,
                lengthSteps = clip.bars.coerceIn(1, 32) * stepsPerBar,
                sourceClipId = clip.id,
                originalBpm = clip.recordedBpm,
                colorIndex = lane.colorIndex,
                label = "Déposer prise ${clip.label}",
            )
        )
    }

    fun importExternalMediaToArrangeur(
        uri: Uri,
        targetTrackId: String? = null,
        atBar: Int? = null,
    ) {
        val lang = prefsState.value.appLanguage
        val displayName = ArrangeAudioAndMidiImporter.resolveDisplayName(context, uri)
        val proj = ProjectSchemaMigrator.migrateToLatest(_uiState.value.currentProject)
        val stepsPerBar = SongSampleClock.stepsPerBar(proj.timeSignatureNumerator)
        val startBar = (atBar ?: proj.arrangePlayheadBar).coerceAtLeast(0)
        val startStep = startBar * stepsPerBar
        val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        val isMidi = displayName.endsWith(".mid", ignoreCase = true) ||
            displayName.endsWith(".midi", ignoreCase = true) ||
            mime.contains("midi")

        viewModelScope.launch {
            if (isMidi) {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                }
                if (bytes == null) {
                    showBanner(
                        if (lang == AppLanguage.FR) "Impossible de lire le fichier MIDI." else "Unable to read MIDI file.",
                        isError = true,
                    )
                    return@launch
                }
                ArrangeAudioAndMidiImporter.parseMidiForArrangeBlock(displayName, bytes, stepsPerBar).onSuccess { midiAsset ->
                    val lane = proj.arrangeTracks.firstOrNull { it.id == targetTrackId && it.trackType != null }
                        ?: proj.arrangeTracks.firstOrNull { it.trackType == TrackType.MAIN_MELODY }
                        ?: proj.arrangeTracks.firstOrNull { it.trackType != null }
                        ?: return@onSuccess
                    executeArrangeCommand(
                        ArrangeCommand.AddBlock(
                            trackId = lane.id,
                            kind = ArrangeBlockKind.MIDI,
                            blockLabel = midiAsset.label,
                            startStep = startStep,
                            lengthSteps = midiAsset.lengthSteps,
                            sourceTrackType = lane.trackType,
                            inlineNotes = midiAsset.notes,
                            colorIndex = lane.colorIndex,
                            label = "Importer MIDI ${midiAsset.label}",
                        ),
                        saveSnapshot = true,
                    )
                    showBanner(
                        if (lang == AppLanguage.FR) "MIDI « ${midiAsset.label} » calé sur ${proj.bpm} BPM (${midiAsset.notes.size} notes)."
                        else "MIDI '${midiAsset.label}' aligned to ${proj.bpm} BPM (${midiAsset.notes.size} notes)."
                    )
                }.onFailure { err ->
                    showBanner(
                        if (lang == AppLanguage.FR) "Import MIDI échoué : ${err.localizedMessage}" else "MIDI import failed: ${err.localizedMessage}",
                        isError = true,
                    )
                }
            } else {
                ArrangeAudioAndMidiImporter.decodeExternalAudioUri(
                    context = context,
                    uri = uri,
                    displayName = displayName,
                    projectBpm = proj.bpm,
                    timeSignatureNumerator = proj.timeSignatureNumerator,
                ).onSuccess { asset ->
                    val lane = proj.arrangeTracks.firstOrNull { it.id == targetTrackId }
                        ?: proj.arrangeTracks.firstOrNull { it.trackType == null }
                        ?: proj.arrangeTracks.lastOrNull()
                        ?: return@onSuccess
                    mutateProject(saveSnapshot = true, recordUndo = true, undoLabel = "Importer audio ${asset.clip.label}") { p ->
                        val withClip = p.copy(audioLoopClips = p.audioLoopClips + asset.clip)
                        ArrangeCommandExecutor.apply(
                            withClip,
                            ArrangeCommand.AddBlock(
                                trackId = lane.id,
                                kind = ArrangeBlockKind.AUDIO,
                                blockLabel = asset.clip.label,
                                startStep = startStep,
                                lengthSteps = asset.bars * stepsPerBar,
                                sourceClipId = asset.clip.id,
                                originalBpm = asset.detectedBpm,
                                colorIndex = lane.colorIndex,
                                label = "Importer audio ${asset.clip.label}",
                            )
                        ).project
                    }
                    showBanner(
                        if (lang == AppLanguage.FR) "Audio « ${asset.clip.label} » calé (${asset.bars} mes. • ${asset.detectedBpm} BPM)."
                        else "Audio '${asset.clip.label}' aligned (${asset.bars} bars • ${asset.detectedBpm} BPM)."
                    )
                }.onFailure { err ->
                    showBanner(
                        if (lang == AppLanguage.FR) "Décodage WAV/MP3 échoué : ${err.localizedMessage}" else "Audio import failed: ${err.localizedMessage}",
                        isError = true,
                    )
                }
            }
        }
    }

    // --- V2.5: Live XY FX, Master Bus Comp/Limiter, Mic Sampler, MIDI Import & Project Organization ---
    fun setLiveXyFx(active: Boolean, filterCutoffHz: Float, fxThrow: Float) {
        audioEngine.setLiveXyFx(active, filterCutoffHz, fxThrow)
    }

    fun resetLiveXyFx() {
        audioEngine.resetLiveXyFx()
    }

    fun updateMixCompressor(
        enabled: Boolean,
        thresholdDb: Float,
        ratio: Float,
        makeupDb: Float,
        limiterCeilingDb: Float,
    ) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Comp/Limiteur", coalesceKey = "mix_comp") { p ->
            p.copy(
                mix = p.mix.copy(
                    compEnabled = enabled,
                    compThresholdDb = thresholdDb.coerceIn(-30f, 0f),
                    compRatio = ratio.coerceIn(1.5f, 10f),
                    compMakeupDb = makeupDb.coerceIn(0f, 12f),
                    limiterCeilingDb = limiterCeilingDb.coerceIn(-3.0f, -0.1f),
                )
            )
        }
    }

    fun startMicRecording(targetVoice: DrumVoice) {
        val lang = prefsState.value.appLanguage
        micRecorder.startRecording { result ->
            result.onSuccess { take ->
                DspAudioEngine.assignSampleToVoice(targetVoice, take.pcmMono, take.sampleRate)
                val item = AudioSampleItem(
                    id = "mic_${UUID.randomUUID().toString().take(8)}",
                    name = "Mic ${targetVoice.label}",
                    uriString = Uri.fromFile(take.file).toString(),
                    mimeType = "audio/wav",
                    sizeBytes = take.file.length(),
                    durationMs = take.durationMs.toLong(),
                    tags = listOf("Mic", targetVoice.label),
                    isFavorite = false,
                    addedAtMs = System.currentTimeMillis(),
                )
                viewModelScope.launch { repository.saveSample(item) }
                audioEngine.auditionDrum(targetVoice)
                showBanner(
                    if (lang == AppLanguage.FR) "Échantillon micro (${take.durationMs} ms) assigné à ${targetVoice.label}."
                    else "Mic sample (${take.durationMs} ms) assigned to ${targetVoice.label}."
                )
            }.onFailure { err ->
                showBanner(
                    if (lang == AppLanguage.FR) "Capture micro échouée : ${err.localizedMessage}"
                    else "Mic recording failed: ${err.localizedMessage}",
                    isError = true,
                )
            }
        }
    }

    fun stopMicRecording() {
        micRecorder.stopRecording()
    }

    fun importMidiBytes(targetTrackType: TrackType, bytes: ByteArray, applyDetectedBpm: Boolean = true) {
        val lang = prefsState.value.appLanguage
        val currentSteps = _uiState.value.currentProject.sequencerStepCount
        MidiFileImporter.parseMidiBytes(bytes, currentSteps).onSuccess { parsed ->
            mutateProject(saveSnapshot = true, recordUndo = true, undoLabel = "Import MIDI ${targetTrackType.shortName}") { p ->
                val nextBpm = if (applyDetectedBpm && parsed.detectedBpm != null) {
                    parsed.detectedBpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
                } else {
                    p.bpm
                }
                val nextSteps = maxOf(p.sequencerStepCount, parsed.suggestedStepCount).coerceIn(16, 64)
                val nextTracks = p.tracks.map { trk ->
                    if (trk.type == targetTrackType && !trk.locked) {
                        trk.copy(notes = parsed.notes)
                    } else {
                        trk
                    }
                }
                p.copy(
                    bpm = nextBpm,
                    sequencerStepCount = nextSteps,
                    tracks = nextTracks,
                )
            }
            val bpmNote = parsed.detectedBpm?.let { " • $it BPM" } ?: ""
            showBanner(
                if (lang == AppLanguage.FR) "${parsed.notes.size} note(s) MIDI importée(s) sur ${targetTrackType.displayName}$bpmNote."
                else "Imported ${parsed.notes.size} MIDI note(s) into ${targetTrackType.displayName}$bpmNote."
            )
        }.onFailure { err ->
            StudioErrorLogger.warn("MidiImport", "Échec import MIDI", err)
            showBanner(
                if (lang == AppLanguage.FR) "Import MIDI invalide : ${err.localizedMessage}"
                else "Invalid MIDI file: ${err.localizedMessage}",
                isError = true,
            )
        }
    }

    fun toggleProjectFavoriteById(projectId: String) {
        val cur = _uiState.value.currentProject
        if (cur.id == projectId) {
            toggleProjectFavorite()
            return
        }
        val target = projects.value.firstOrNull { it.id == projectId } ?: return
        viewModelScope.launch {
            repository.saveProject(target.copy(favorite = !target.favorite, updatedAtMs = System.currentTimeMillis()))
        }
    }

    fun renameProjectById(projectId: String, newTitle: String) {
        val clean = newTitle.trim().take(48)
        if (clean.isEmpty()) return
        val cur = _uiState.value.currentProject
        if (cur.id == projectId) {
            renameCurrentProject(clean)
            return
        }
        val target = projects.value.firstOrNull { it.id == projectId } ?: return
        viewModelScope.launch {
            repository.saveProject(target.copy(title = clean, updatedAtMs = System.currentTimeMillis()))
            val lang = prefsState.value.appLanguage
            showBanner(
                if (lang == AppLanguage.FR) "Projet renommé : « $clean »."
                else "Renamed project: \"$clean\"."
            )
        }
    }

    fun updateProjectTagsById(projectId: String, tags: List<String>) {
        val cleaned = tags.map { it.trim().take(24) }.filter { it.isNotEmpty() }.distinct().take(6)
        val cur = _uiState.value.currentProject
        if (cur.id == projectId) {
            mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Tags projet") { p -> p.copy(tags = cleaned) }
            return
        }
        val target = projects.value.firstOrNull { it.id == projectId } ?: return
        viewModelScope.launch {
            repository.saveProject(target.copy(tags = cleaned, updatedAtMs = System.currentTimeMillis()))
        }
    }

    // --- V2.6 FM & Wavetable Synth Engine + Modulation Matrix ---
    fun updateTrackFmAndWavetable(
        trackType: TrackType,
        wavetablePos: Float,
        fmRatio: Float,
        fmIndex: Float,
    ) {
        mutateProject(
            saveSnapshot = false,
            recordUndo = true,
            undoLabel = "FM/WT ${trackType.shortName}",
            coalesceKey = "fmwt_${trackType.name}",
        ) { p ->
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type == trackType) {
                        trk.copy(
                            preset = trk.preset.copy(
                                wavetablePos = wavetablePos.coerceIn(0f, 1f),
                                fmRatio = fmRatio.coerceIn(0.25f, 8.0f),
                                fmIndex = fmIndex.coerceIn(0f, 6.0f),
                            )
                        )
                    } else trk
                }
            )
        }
    }

    fun updateTrackModMatrix(trackType: TrackType, routes: List<ModMatrixRoute>) {
        val safeRoutes = routes.take(4).map { it.copy(amount = it.amount.coerceIn(-1f, 1f)) }
        mutateProject(
            saveSnapshot = false,
            recordUndo = true,
            undoLabel = "Matrice Mod ${trackType.shortName}",
            coalesceKey = "mod_${trackType.name}",
        ) { p ->
            p.copy(
                tracks = p.tracks.map { trk ->
                    if (trk.type == trackType) trk.copy(preset = trk.preset.copy(modMatrix = safeRoutes)) else trk
                }
            )
        }
    }

    // --- V2.6 Transient Audio Slicer ---
    fun sliceAudioSample(
        sample: AudioSampleItem,
        sensitivity: Float = 0.55f,
        maxSlices: Int = 6,
        equalGrid: Boolean = false,
    ) {
        val lang = prefsState.value.appLanguage
        _uiState.update { it.copy(isSlicingAudio = true) }
        viewModelScope.launch {
            val uri = Uri.parse(sample.uriString)
            AudioFileDecoder.decodeUriToMonoPcm(context, uri, maxDurationSec = 12.0).onSuccess { decoded ->
                val slices = withContext(Dispatchers.Default) {
                    if (equalGrid) {
                        TransientAudioSlicer.sliceEqualGrid(decoded.pcmMono, decoded.sampleRate, maxSlices)
                    } else {
                        TransientAudioSlicer.sliceByTransients(decoded.pcmMono, decoded.sampleRate, sensitivity, maxSlices = maxSlices)
                    }
                }
                val peaks = withContext(Dispatchers.Default) {
                    TransientAudioSlicer.buildWavePreview(decoded.pcmMono, 72).toList()
                }
                _uiState.update {
                    it.copy(
                        isSlicingAudio = false,
                        slicedAudioName = sample.name,
                        slicedAudioRate = decoded.sampleRate,
                        audioSlices = slices,
                        slicedWaveformPeaks = peaks,
                        bannerMessage = if (lang == AppLanguage.FR) {
                            "${slices.size} tranche(s) extraite(s) de « ${sample.name} »."
                        } else {
                            "Extracted ${slices.size} slice(s) from \"${sample.name}\"."
                        },
                        isErrorBanner = false,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSlicingAudio = false,
                        bannerMessage = if (lang == AppLanguage.FR) "Découpage impossible : ${err.localizedMessage}"
                        else "Slice failed: ${err.localizedMessage}",
                        isErrorBanner = true,
                    )
                }
            }
        }
    }

    fun sliceBuiltInBreakLoop(
        sensitivity: Float = 0.55f,
        maxSlices: Int = 6,
        equalGrid: Boolean = false,
    ) {
        val lang = prefsState.value.appLanguage
        _uiState.update { it.copy(isSlicingAudio = true) }
        viewModelScope.launch(Dispatchers.Default) {
            val sr = DspAudioEngine.SAMPLE_RATE
            val totalSamples = sr * 2 // 2-second 4-hit studio drum break
            val pcm = ShortArray(totalSamples)
            val hits = listOf(0, sr / 2, sr, (sr * 3) / 2)
            hits.forEachIndexed { idx, offset ->
                val decayRate = if (idx % 2 == 0) 14.0 else 22.0
                val baseFreq = when (idx) {
                    0 -> 62.0
                    1 -> 185.0
                    2 -> 95.0
                    else -> 320.0
                }
                val hitLen = (sr * 0.35).toInt().coerceAtMost(totalSamples - offset)
                for (i in 0 until hitLen) {
                    val t = i.toDouble() / sr
                    val tone = sin(2.0 * PI * baseFreq * t) * kotlin.math.exp(-t * decayRate)
                    val snap = if (idx % 2 == 1) (((i * 1103515245 + 12345) % 1000) / 1000.0 - 0.5) * kotlin.math.exp(-t * 32.0) * 0.6 else 0.0
                    pcm[offset + i] = ((tone + snap) * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
            }
            val slices = if (equalGrid) {
                TransientAudioSlicer.sliceEqualGrid(pcm, sr, maxSlices)
            } else {
                TransientAudioSlicer.sliceByTransients(pcm, sr, sensitivity, maxSlices = maxSlices)
            }
            val peaks = TransientAudioSlicer.buildWavePreview(pcm, 72).toList()
            _uiState.update {
                it.copy(
                    isSlicingAudio = false,
                    slicedAudioName = "Break Kit 124 BPM",
                    slicedAudioRate = sr,
                    audioSlices = slices,
                    slicedWaveformPeaks = peaks,
                    bannerMessage = if (lang == AppLanguage.FR) {
                        "Boucle de test découpée en ${slices.size} tranche(s) prêtes pour les pads."
                    } else {
                        "Chopped demo break into ${slices.size} pad-ready slice(s)."
                    },
                    isErrorBanner = false,
                )
            }
        }
    }

    fun auditionAudioSlice(slice: AudioSlice) {
        audioEngine.auditionPcmMono(slice.pcmMono, slice.sampleRate)
    }

    fun assignSliceToPad(slice: AudioSlice, voice: DrumVoice) {
        DspAudioEngine.assignSampleToVoice(voice, slice.pcmMono, slice.sampleRate)
        audioEngine.auditionDrum(voice)
        val lang = prefsState.value.appLanguage
        showBanner(
            if (lang == AppLanguage.FR) "Tranche #${slice.index + 1} (${slice.durationMs} ms) -> Pad ${voice.label}."
            else "Slice #${slice.index + 1} (${slice.durationMs} ms) -> ${voice.label} pad."
        )
    }

    fun autoMapSlicesToPads(stampPattern: Boolean = true) {
        val slices = _uiState.value.audioSlices
        val lang = prefsState.value.appLanguage
        if (slices.isEmpty()) return
        val targetVoices = listOf(
            DrumVoice.KICK,
            DrumVoice.SNARE,
            DrumVoice.HI_HAT,
            DrumVoice.CLAP,
            DrumVoice.PERC,
            DrumVoice.TOM,
            DrumVoice.RIM,
            DrumVoice.SHAKER,
        )
        val mapped = slices.take(targetVoices.size)
        mapped.forEachIndexed { idx, slice ->
            DspAudioEngine.assignSampleToVoice(targetVoices[idx], slice.pcmMono, slice.sampleRate)
        }
        if (stampPattern) {
            mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Slices -> Séquenceur") { p ->
                val bank = ensureBank(p)
                val stepCount = bank.stepCount.coerceIn(16, 64)
                val sliceCount = mapped.size.coerceAtLeast(1)
                val mappedSet = targetVoices.take(sliceCount).toSet()
                val nextRows = bank.rows.map { row ->
                    val vIdx = targetVoices.indexOf(row.voice)
                    if (vIdx !in 0 until sliceCount || row.locked) {
                        row
                    } else {
                        val details = row.normalizedDetails(stepCount).toMutableList()
                        for (s in 0 until stepCount) {
                            val active = (s % (sliceCount * 2).coerceAtMost(8)) == (vIdx * 2).coerceAtMost(stepCount - 1)
                            details[s] = details[s].copy(active = if (row.voice in mappedSet) active else details[s].active)
                        }
                        row.copy(
                            steps = details.map { it.active },
                            accentVelocity = details.map { it.velocity },
                            stepDetails = details,
                        )
                    }
                }
                commitBankUpdate(p, bank.copy(rows = nextRows))
            }
        }
        audioEngine.auditionDrum(targetVoices.first())
        showBanner(
            if (lang == AppLanguage.FR) "${mapped.size} tranche(s) mappée(s) sur les pads" + if (stampPattern) " + motif appliqué." else "."
            else "Mapped ${mapped.size} slice(s) across drum pads" + if (stampPattern) " + pattern stamped." else "."
        )
    }

    // --- V2.6 AI Section Generator (Intro / Build-Up / Drop / Bridge / Full Song Arc) ---
    fun generateAiSection(sectionType: SectionType) {
        val lang = prefsState.value.appLanguage
        var summary = ""
        mutateProject(
            saveSnapshot = true,
            recordUndo = true,
            undoLabel = "Section IA ${sectionType.label}",
        ) { p ->
            val res = AiSectionGenerator.generateSection(p, sectionType)
            summary = if (lang == AppLanguage.FR) res.summaryFr else res.summaryEn
            res.updatedProject
        }
        showBanner(summary)
    }

    fun generateFullAiSongArc() {
        val lang = prefsState.value.appLanguage
        var summary = ""
        mutateProject(
            saveSnapshot = true,
            recordUndo = true,
            undoLabel = "Structure IA Complète",
        ) { p ->
            val res = AiSectionGenerator.generateFullSongArc(p)
            summary = if (lang == AppLanguage.FR) res.summaryFr else res.summaryEn
            res.updatedProject
        }
        showBanner(summary)
    }

    fun generateAiTransitionsAndFills() {
        val lang = prefsState.value.appLanguage
        var summary = ""
        mutateProject(
            saveSnapshot = true,
            recordUndo = true,
            undoLabel = "Transitions & Fills IA",
        ) { p ->
            val res = AiTransitionGenerator.generateTransitionsAndFills(p)
            summary = if (lang == AppLanguage.FR) "Transitions FX et breaks batterie générés (${res.transitionsCount} risers)." else "Generated FX transitions & drum fills (${res.transitionsCount} risers)."
            res.updatedProject
        }
        showBanner(summary)
    }

    fun setCompactStudioMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setCompactStudioMode(enabled) }
    }

    fun toggleMetronome() {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            p.copy(metronomeEnabled = !p.metronomeEnabled)
        }
        val lang = prefsState.value.appLanguage
        val enabled = _uiState.value.currentProject.metronomeEnabled
        showBanner(if (lang == AppLanguage.FR) (if (enabled) "Métronome activé" else "Métronome désactivé") else (if (enabled) "Metronome enabled" else "Metronome disabled"))
    }

    fun toggleCountIn() {
        mutateProject(saveSnapshot = false, recordUndo = false) { p ->
            p.copy(countInEnabled = !p.countInEnabled)
        }
        val lang = prefsState.value.appLanguage
        val enabled = _uiState.value.currentProject.countInEnabled
        showBanner(if (lang == AppLanguage.FR) (if (enabled) "Compte 1-bar activé" else "Compte 1-bar désactivé") else (if (enabled) "1-bar count-in enabled" else "1-bar count-in disabled"))
    }

    fun startAudioLoopOverdubRecording(bars: Int = 2) {
        val proj = _uiState.value.currentProject
        if (proj.countInEnabled) {
            viewModelScope.launch {
                for (beat in 4 downTo 1) {
                    _countInBeat.value = beat
                    delay(60000L / proj.bpm)
                }
                _countInBeat.value = 0
                launchAudioLoopRecordInternal(bars)
            }
        } else {
            launchAudioLoopRecordInternal(bars)
        }
    }

    private fun launchAudioLoopRecordInternal(bars: Int) {
        val lang = prefsState.value.appLanguage
        val proj = _uiState.value.currentProject
        _isRecordingAudioLoop.value = true
        micRecorder.startRecording { result ->
            _isRecordingAudioLoop.value = false
            result.onSuccess { take ->
                val clipId = "loop_${UUID.randomUUID().toString().take(8)}"
                val clip = AudioLoopClip(
                    id = clipId,
                    label = "Loop Take ${bars}b",
                    filePath = take.file.absolutePath,
                    bars = bars,
                    recordedBpm = proj.bpm,
                    sampleRate = take.sampleRate,
                    volume = 1.0f,
                    muted = false,
                    pitchCorrectionAmount = 0.0f,
                    doublerAmount = 0.0f,
                    name = "Loop Take ${System.currentTimeMillis().toString().takeLast(4)}",
                )
                mutateProject(saveSnapshot = true, recordUndo = true, undoLabel = "Enregistrement Audio Loop") { p ->
                    p.copy(audioLoopClips = p.audioLoopClips + clip)
                }
                showBanner(
                    if (lang == AppLanguage.FR) "Boucle audio (${bars} mes., ${take.durationMs} ms) enregistrée."
                    else "Recorded audio loop (${bars} bars, ${take.durationMs} ms)."
                )
            }.onFailure { err ->
                showBanner(
                    if (lang == AppLanguage.FR) "Enregistrement boucle échoué : ${err.localizedMessage}"
                    else "Audio loop recording failed: ${err.localizedMessage}",
                    isError = true,
                )
            }
        }
    }

    fun stopAudioLoopOverdubRecording() {
        micRecorder.stopRecording()
        _isRecordingAudioLoop.value = false
        _countInBeat.value = 0
    }

    fun auditionAudioLoopClip(clipId: String) {
        val clip = _uiState.value.currentProject.audioLoopClips.firstOrNull { it.id == clipId } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            AudioFileDecoder.decodeUriToMonoPcm(context, Uri.parse(clip.filePath)).onSuccess { decoded ->
                audioEngine.auditionPcmMono(decoded.pcmMono, decoded.sampleRate)
            }.onFailure {
                audioEngine.auditionPcmMono(ShortArray(1000), clip.sampleRate)
            }
        }
    }

    fun updateAudioLoopClip(clipId: String, volume: Float, muted: Boolean, pitchCorrection: Float, doubler: Float) {
        mutateProject(saveSnapshot = false, recordUndo = true, undoLabel = "Édition Audio Loop") { p ->
            p.copy(
                audioLoopClips = p.audioLoopClips.map { c ->
                    if (c.id == clipId) c.copy(
                        volume = volume.coerceIn(0f, 1.25f),
                        muted = muted,
                        pitchCorrectionAmount = pitchCorrection.coerceIn(0f, 1f),
                        doublerAmount = doubler.coerceIn(0f, 1f),
                    ) else c
                }
            )
        }
    }

    fun deleteAudioLoopClip(clipId: String) {
        mutateProject(saveSnapshot = true, recordUndo = true, undoLabel = "Suppression Audio Loop") { p ->
            p.copy(audioLoopClips = p.audioLoopClips.filterNot { it.id == clipId })
        }
        showBanner("Deleted audio loop clip.")
    }

    fun refreshMidiDevices() {
        midiBridge.refreshDevices()
        showBanner("Refreshed USB/Bluetooth MIDI devices.")
    }

    fun connectMidiDevice(deviceId: Int) {
        midiBridge.connectDevice(deviceId)
        showBanner("Connected MIDI device #$deviceId")
    }

    fun disconnectMidiDevice() {
        midiBridge.disconnect()
        showBanner("Disconnected MIDI device.")
    }

    fun setMidiTargetTrack(trackType: TrackType) {
        _midiTargetTrack.value = trackType
    }

    fun setMidiArmLiveRecord(armed: Boolean) {
        _midiArmLiveRecord.value = armed
    }

    override fun onCleared() {
        super.onCleared()
        crashRecovery.markCleanShutdown(_uiState.value.currentProject)
        StudioPlaybackCoordinator.callbacks = null
        StudioPlaybackCoordinator.stopForeground(context)
        autoSaveJob?.cancel()
        aiChatJob?.cancel()
        autopilotJob?.cancel()
        micRecorder.release()
        audioEngine.resetLiveXyFx()
        audioFocusBridge.abandonFocusAndUnregister()
        audioEngine.release()
    }
}
