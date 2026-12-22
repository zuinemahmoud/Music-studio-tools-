package com.example.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.db.MelodyLabDatabase
import com.example.data.db.StudioRepository
import com.example.data.preferences.PreferredAiProvider
import com.example.data.preferences.StudioPreferences
import com.example.data.preferences.StudioPrefsState
import com.example.domain.ai.AiMusicDirector
import com.example.domain.ai.LocalModelManager
import com.example.domain.ai.MusicDirectorCommand
import com.example.domain.audio.AudioAndMidiExporter
import com.example.domain.audio.DspAudioEngine
import com.example.domain.audio.ExportArtifact
import com.example.domain.model.AiActivityEntry
import com.example.domain.model.AiEngineStatus
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRole
import com.example.domain.model.AutopilotStep
import com.example.domain.model.AutopilotStepStatus
import com.example.domain.model.CopilotSuggestion
import com.example.domain.model.DeviceMemoryTelemetry
import com.example.domain.model.DrumVoice
import com.example.domain.model.IntelligenceMode
import com.example.domain.model.LocalModelRuntimeState
import com.example.domain.model.MusicProject
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PlanValidationReport
import com.example.domain.model.ProjectSnapshot
import com.example.domain.model.RandomCreativeConfig
import com.example.domain.model.TrackType
import com.example.domain.music.AlgorithmicMusicEngine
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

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
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val prefs = StudioPreferences(context)
    private val repository = StudioRepository(MelodyLabDatabase.getInstance(context).dao())
    private val director = AiMusicDirector()
    val modelManager = LocalModelManager(context)
    val audioEngine = DspAudioEngine()

    private val _uiState = MutableStateFlow(
        StudioUiState(
            autopilotSteps = director.defaultAutopilotSteps(),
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
    val waveform: StateFlow<FloatArray> = audioEngine.waveform

    private var autopilotJob: Job? = null

    init {
        viewModelScope.launch {
            val initialProject = _uiState.value.currentProject
            val plan = com.example.domain.ai.BriefParser.parseToPlan(initialProject.promptBrief)
            val report = director.validator.validatePlanObject(plan, "Initial Studio Boot")
            val cmds = report.sanitizedPlan?.let { MusicDirectorCommand.compileFromValidatedPlan(it) }.orEmpty()
            _uiState.update {
                it.copy(
                    copilotSuggestions = director.generateCopilotSuggestions(initialProject),
                    lastValidationReport = report,
                    compiledCommands = cmds,
                    rawPlanJsonEditor = report.rawJsonPreview,
                )
            }
            repository.saveProject(initialProject)
            repository.saveSnapshot(initialProject, "v1 Baseline", "Initial Midnight Electronic Journey", "Offline Engine")
            repository.logActivity(
                AiActivityEntry(
                    id = "boot_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.DECISION_ENGINE,
                    title = "AI Music Director ready (Offline-First)",
                    detail = "Schema validator armed • 9-track DSP synth ready",
                    sourceLabel = "System",
                )
            )
            // Seed default local musical memory once if empty
            if (memories.value.isEmpty()) {
                repository.upsertMemory(
                    AiMemoryPreference("mem_style", "Style", "Preferred Genre", "Deep House")
                )
                repository.upsertMemory(
                    AiMemoryPreference("mem_bpm", "Tempo", "Target BPM", "124 BPM")
                )
                repository.upsertMemory(
                    AiMemoryPreference("mem_key", "Harmony", "Favorite Key", "F# Minor")
                )
            }
        }
        viewModelScope.launch {
            prefs.prefsFlow.collect { p ->
                modelManager.refreshCatalogState(p.activeLocalModelId)
                val effectiveStatus = computeAiStatus(p)
                _uiState.update { it.copy(aiStatus = effectiveStatus) }
            }
        }
    }

    private fun computeAiStatus(p: StudioPrefsState): AiEngineStatus {
        val activeLocal = modelManager.models.value.firstOrNull { it.spec.id == p.activeLocalModelId }
        return when {
            p.preferredProvider == PreferredAiProvider.CLOUD_GEMINI -> AiEngineStatus.CLOUD_AI_ACTIVE
            activeLocal != null && p.preferredProvider != PreferredAiProvider.ALGORITHMIC_ONLY -> AiEngineStatus.LOCAL_AI_ACTIVE
            else -> AiEngineStatus.OFFLINE_MODE
        }
    }

    // --- Transport & DSP Audio ---
    fun togglePlayback() {
        if (audioEngine.isPlaying.value) audioEngine.stop()
        else audioEngine.start(_uiState.value.currentProject)
    }

    fun auditionNote(midiNote: Int, waveform: OscillatorWaveform) {
        audioEngine.auditionNote(midiNote, waveform)
    }

    fun updateBpm(bpm: Int) {
        val safe = bpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        mutateProject(saveSnapshot = false) { p ->
            p.copy(bpm = safe, script = AlgorithmicMusicEngine.generateMusicScript(p.copy(bpm = safe)))
        }
    }

    fun toggleDrumStep(voice: DrumVoice, stepIndex: Int) {
        mutateProject(saveSnapshot = false) { p ->
            val updatedTracks = p.tracks.map { t ->
                if (!t.type.isPercussive) t
                else t.copy(
                    drumRows = t.drumRows.map { row ->
                        if (row.voice != voice) row
                        else {
                            val nextSteps = row.steps.toMutableList()
                            if (stepIndex in nextSteps.indices) nextSteps[stepIndex] = !nextSteps[stepIndex]
                            row.copy(steps = nextSteps)
                        }
                    }
                )
            }
            p.copy(tracks = updatedTracks)
        }
    }

    fun togglePianoRollNote(trackType: TrackType, midiNote: Int, step: Int) {
        mutateProject(saveSnapshot = false) { p ->
            val updatedTracks = p.tracks.map { t ->
                if (t.type != trackType) t
                else {
                    val existing = t.notes.firstOrNull { it.midiNote == midiNote && it.startStep == step }
                    val nextNotes = if (existing != null) {
                        t.notes.filterNot { it == existing }
                    } else {
                        t.notes + com.example.domain.model.NoteEvent(midiNote, step, 2, 0.82f)
                    }
                    t.copy(notes = nextNotes)
                }
            }
            p.copy(tracks = updatedTracks)
        }
        audioEngine.auditionNote(
            midiNote = midiNote,
            waveform = _uiState.value.currentProject.tracks.firstOrNull { it.type == trackType }?.preset?.waveform
                ?: OscillatorWaveform.SAW,
            durationMs = 180,
        )
    }

    fun updateTrackVolume(trackId: String, volume: Float) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(volume = volume.coerceIn(0f, 1f)) else it })
        }
    }

    fun toggleTrackMute(trackId: String) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(muted = !it.muted) else it })
        }
    }

    fun toggleTrackSolo(trackId: String) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(solo = !it.solo) else it })
        }
    }

    fun toggleTrackLock(trackId: String) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(tracks = p.tracks.map { if (it.id == trackId) it.copy(locked = !it.locked) else it })
        }
    }

    fun updateTrackWaveform(trackType: TrackType, waveform: OscillatorWaveform) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(preset = it.preset.copy(waveform = waveform)) else it
                }
            )
        }
    }

    fun updateTrackCutoff(trackType: TrackType, cutoffHz: Float) {
        mutateProject(saveSnapshot = false) { p ->
            p.copy(
                tracks = p.tracks.map {
                    if (it.type == trackType) it.copy(preset = it.preset.copy(filterCutoffHz = cutoffHz.coerceIn(120f, 8000f))) else it
                }
            )
        }
    }

    fun updateMixSidechain(value: Float) {
        mutateProject(saveSnapshot = false) { p -> p.copy(mix = p.mix.copy(sidechainAmount = value.coerceIn(0f, 0.9f))) }
    }

    fun updateMixReverb(value: Float) {
        mutateProject(saveSnapshot = false) { p -> p.copy(mix = p.mix.copy(reverbMix = value.coerceIn(0.05f, 0.75f))) }
    }

    fun updateMasteringTargetLufs(value: Float) {
        mutateProject(saveSnapshot = false) { p -> p.copy(mastering = p.mastering.copy(targetLufs = value.coerceIn(-18f, -7f))) }
    }

    // --- AI Director Mode & Prompt ---
    fun setIntelligenceMode(mode: IntelligenceMode) {
        _uiState.update { it.copy(intelligenceMode = mode) }
    }

    fun updatePromptBrief(text: String) {
        _uiState.update { it.copy(promptBrief = text) }
    }

    fun updateRawJsonEditor(text: String) {
        _uiState.update { it.copy(rawPlanJsonEditor = text) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null, isErrorBanner = false) }
    }

    // --- Autopilot 17-Step Workflow ---
    fun startAutopilotTrackCreation(customBrief: String? = null) {
        val brief = (customBrief ?: _uiState.value.promptBrief).trim()
        if (brief.isEmpty()) {
            _uiState.update { it.copy(bannerMessage = "Enter a musical brief before launching Autopilot.", isErrorBanner = true) }
            return
        }
        autopilotJob?.cancel()
        val steps = director.defaultAutopilotSteps()
        _uiState.update {
            it.copy(
                promptBrief = brief,
                intelligenceMode = IntelligenceMode.AUTOPILOT,
                autopilotSteps = steps,
                autopilotRunning = true,
                autopilotPaused = false,
                bannerMessage = null,
            )
        }

        autopilotJob = viewModelScope.launch {
            try {
                // Save previous version snapshot BEFORE making any edits (never destroy user work!)
                val previous = _uiState.value.currentProject
                repository.saveSnapshot(
                    project = previous,
                    label = "Pre-Autopilot v${previous.versionNumber}",
                    reason = "Automatic safety checkpoint before AI Autopilot run",
                    sourceMode = "Safety Backup",
                )

                val currentPrefs = prefsState.value
                val activeLocal = modelManager.models.value.firstOrNull { it.spec.id == currentPrefs.activeLocalModelId }?.spec?.name

                // Execute step 1-3: real brief planning + zero-trust schema validation
                markStep(1, AutopilotStepStatus.RUNNING, "Parsing musical brief...")
                val outcome = director.orchestrateFromBrief(
                    brief = brief,
                    preferredProvider = currentPrefs.preferredProvider,
                    activeLocalModelName = activeLocal,
                    memories = memories.value,
                    seed = _uiState.value.randomConfig.seed,
                    randomnessPercent = _uiState.value.randomConfig.randomnessPercent,
                    existingProject = previous,
                    lockedElements = _uiState.value.randomConfig.lockedElements,
                    onActivity = { entry -> viewModelScope.launch { repository.logActivity(entry) } },
                )

                _uiState.update {
                    it.copy(
                        aiStatus = outcome.engineStatus,
                        lastValidationReport = outcome.validationReport,
                        compiledCommands = outcome.compiledCommands,
                        rawPlanJsonEditor = outcome.validationReport.rawJsonPreview,
                        bannerMessage = outcome.errorBanner,
                        isErrorBanner = outcome.errorBanner != null,
                    )
                }

                // Walk remaining orchestration steps visibly with pause/resume support
                val details = listOf(
                    "Genre: ${outcome.project.genre} • Mood validated",
                    "${outcome.project.bpm} BPM • ${outcome.project.rootKey.displayName} ${outcome.project.scale.displayName}",
                    "Chords: ${outcome.project.chords.joinToString(" - ") { it.symbol }}",
                    "Melody generated on ${outcome.project.tracks.firstOrNull { it.type == TrackType.MAIN_MELODY }?.notes?.size ?: 0} events",
                    "Sub & Main bass anchored to root progression",
                    "Analog DSP oscillator presets assigned",
                    "Kick/Snare/Hi-Hat 16-step groove programmed",
                    "Organic sample pack profiles mapped",
                    "${outcome.project.arrangement.size} arrangement sections (${outcome.project.totalBars} bars)",
                    "Humanize swing=${(outcome.project.swing * 100).toInt()}% applied",
                    "Reverb=${(outcome.project.mix.reverbMix * 100).toInt()}% • Sidechain=${(outcome.project.mix.sidechainAmount * 100).toInt()}%",
                    "Stereo width ${(outcome.project.mix.stereoWidth * 100).toInt()}% balanced",
                    "Target ${outcome.project.mastering.targetLufs} LUFS • ${outcome.project.mastering.presetName}",
                    "AI Music Script compiled (${outcome.project.script.lines().size} lines)",
                    "Snapshot v${outcome.project.versionNumber} saved locally",
                    "MIDI & WAV render pipeline ready",
                )

                markStep(1, AutopilotStepStatus.DONE, outcome.sourceLabel)
                for (stepNum in 2..17) {
                    while (_uiState.value.autopilotPaused) {
                        markStep(stepNum, AutopilotStepStatus.PAUSED, "Paused by user")
                        delay(200)
                    }
                    markStep(stepNum, AutopilotStepStatus.RUNNING, details[stepNum - 2])
                    delay(140)
                    markStep(stepNum, AutopilotStepStatus.DONE, details[stepNum - 2])
                }

                // Commit validated project to workspace & Room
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
                        copilotSuggestions = director.generateCopilotSuggestions(outcome.project),
                        autopilotRunning = false,
                        autopilotPaused = false,
                        bannerMessage = outcome.errorBanner ?: "Created '${outcome.project.title}' (${outcome.project.bpm} BPM, ${outcome.project.rootKey.displayName} ${outcome.project.scale.displayName}).",
                        isErrorBanner = outcome.errorBanner != null,
                    )
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(autopilotRunning = false, autopilotPaused = false) }
                throw e
            } catch (e: Exception) {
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

    fun pauseAutopilot() {
        _uiState.update { it.copy(autopilotPaused = true) }
    }

    fun resumeAutopilot() {
        _uiState.update { it.copy(autopilotPaused = false) }
    }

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
                    randomConfig = it.randomConfig.copy(seed = nextSeed),
                    copilotSuggestions = director.generateCopilotSuggestions(nextProject),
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
            _uiState.update { it.copy(bannerMessage = "Saved snapshot '$label v${cur.versionNumber}'.", isErrorBanner = false) }
        }
    }

    fun restoreSnapshot(snapshot: ProjectSnapshot) {
        viewModelScope.launch {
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
                    copilotSuggestions = director.generateCopilotSuggestions(restored),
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
                copilotSuggestions = director.generateCopilotSuggestions(project),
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
            repository.saveSnapshot(prev, "Before Surprise Me", "Safety backup before random track", "Safety Backup")
            val genres = listOf("Deep House", "Synthwave", "Lo-Fi Chill", "Techno", "Ambient", "Trap", "Jazz Hop")
            val keys = listOf("F#", "A", "C", "D", "E", "G", "B")
            val rng = kotlin.random.Random(seed)
            val brief = "Surprise ${genres.random(rng)} track in ${keys.random(rng)} minor"
            val plan = com.example.domain.ai.BriefParser.parseToPlan(brief)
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
            repository.logActivity(
                AiActivityEntry(
                    id = "rnd_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.CREATIVE_ASSISTANT,
                    title = "Generated Random Track (Seed $seed)",
                    detail = "${nextProject.genre} • ${nextProject.bpm} BPM • ${nextProject.rootKey.displayName} ${nextProject.scale.displayName}",
                    sourceLabel = "Random Creative",
                )
            )
            _uiState.update {
                it.copy(
                    currentProject = nextProject,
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
            repository.logActivity(
                AiActivityEntry(
                    id = "exp_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.DECISION_ENGINE,
                    title = "Exported MIDI file",
                    detail = "${artifact.fileName} • SHA-256 ${artifact.sha256.take(12)}...",
                    sourceLabel = "Audio Renderer",
                )
            )
        }
    }

    fun exportWav() {
        viewModelScope.launch {
            val artifact = withContext(Dispatchers.IO) {
                AudioAndMidiExporter.exportWavLoop(context, _uiState.value.currentProject, audioEngine, loops = 2)
            }
            _uiState.update {
                it.copy(
                    lastExport = artifact,
                    bannerMessage = "Rendered ${artifact.fileName} (${artifact.sizeBytes / 1024} KB PCM WAV).",
                    isErrorBanner = false,
                )
            }
            repository.logActivity(
                AiActivityEntry(
                    id = "wav_${UUID.randomUUID().toString().take(6)}",
                    timestampMs = System.currentTimeMillis(),
                    role = AiRole.DECISION_ENGINE,
                    title = "Rendered WAV audio",
                    detail = "${artifact.fileName} • SHA-256 ${artifact.sha256.take(12)}...",
                    sourceLabel = "Audio Renderer",
                )
            )
        }
    }

    fun shareScriptIntent(): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "${_uiState.value.currentProject.title} — AI Music Script")
            putExtra(Intent.EXTRA_TEXT, _uiState.value.currentProject.script)
        }
    }

    // --- Local LLM Manager actions ---
    fun activateLocalModel(modelId: String) {
        val ok = modelManager.activateModel(modelId)
        if (ok) {
            viewModelScope.launch {
                prefs.setActiveLocalModelId(modelId)
                repository.logActivity(
                    AiActivityEntry(
                        id = "llm_${UUID.randomUUID().toString().take(6)}",
                        timestampMs = System.currentTimeMillis(),
                        role = AiRole.DECISION_ENGINE,
                        title = "Activated Local LLM",
                        detail = "Single-model RAM policy active: $modelId",
                        sourceLabel = "Local AI Manager",
                    )
                )
            }
        }
    }

    fun deactivateLocalModel(modelId: String) {
        modelManager.deactivateModel(modelId)
        viewModelScope.launch { prefs.setActiveLocalModelId(null) }
    }

    // --- Theme & Preferences ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setAccentPalette(accent: AccentPalette) = viewModelScope.launch { prefs.setAccentPalette(accent) }
    fun setPreferredProvider(provider: PreferredAiProvider) = viewModelScope.launch { prefs.setPreferredProvider(provider) }
    fun setLowRamMode(enabled: Boolean) = viewModelScope.launch { prefs.setLowRamMode(enabled) }
    fun setAiMemoryEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setAiMemoryEnabled(enabled) }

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

    private fun mutateProject(saveSnapshot: Boolean, transform: (MusicProject) -> MusicProject) {
        val next = transform(_uiState.value.currentProject).copy(updatedAtMs = System.currentTimeMillis())
        audioEngine.updateProject(next)
        _uiState.update { it.copy(currentProject = next) }
        viewModelScope.launch {
            repository.saveProject(next)
            if (saveSnapshot) {
                repository.saveSnapshot(next, "Edit v${next.versionNumber}", "User edit", "Studio")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
