package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.ui.screens.workspace.AudioLoopTrackCard
import com.example.ui.screens.workspace.MidiHardwareCard
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.audio.AudioSlice
import com.example.domain.audio.FreesoundSampleResult
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.FilterType
import com.example.domain.model.ModMatrixRoute
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.SynthPreset
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import com.example.domain.music.SynthPresetLibrary
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainViewModel
import com.example.ui.StudioUiState
import com.example.ui.components.CompactTransportBar
import com.example.ui.components.UndoHistoryBottomSheet
import com.example.ui.screens.workspace.DrumSequencerV2Section
import com.example.domain.model.ChordEvent
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.StudioStrings
import com.example.domain.arrange.ArrangeCommand
import com.example.domain.model.ArrangeBlock
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.ArpSettings
import com.example.domain.model.SectionType
import com.example.ui.screens.workspace.ArpAndStrumCard
import com.example.ui.screens.workspace.ArrangementEditorSection
import com.example.ui.screens.workspace.ArrangeurTimelineSection
import com.example.ui.screens.workspace.BpmStereoDelayCard
import com.example.ui.screens.workspace.ExtraDspFxCard
import com.example.ui.screens.workspace.FmWavetableModMatrixCard
import com.example.ui.screens.workspace.LiveKeyboardAndChordsSection
import com.example.ui.screens.workspace.LivePerformAndXyPadSection
import com.example.ui.screens.workspace.LiveSpectrumAndStereoMeterCard
import com.example.ui.screens.workspace.MasterCompressorLimiterCard
import com.example.ui.screens.workspace.MasterEqVisualCard
import com.example.ui.screens.workspace.MicSampleRecorderCard
import com.example.ui.screens.workspace.TrackSendAutomationCard
import com.example.ui.screens.workspace.MixConsoleSection
import com.example.ui.screens.workspace.PianoRollV2Section
import com.example.domain.music.SoundPresetBundle
import com.example.domain.music.SoundPresetKind
import com.example.ui.screens.workspace.SampleLibrarySection
import com.example.ui.screens.workspace.SampleSlicerCard
import com.example.ui.screens.workspace.SoundPresetManagerSection

private enum class WorkspaceTab(val label: String) {
    LIVE("Live"),
    DRUMS("Drums V2"),
    PIANO_ROLL("Piano Roll"),
    SYNTH("Synth"),
    ARRANGE("Arrange"),
    MIX_EXPORT("Mix & Export"),
    PRESETS("Presets"),
    SAMPLES("Samples"),
}

@Composable
fun StudioWorkspaceScreen(
    vm: MainViewModel,
    uiState: StudioUiState,
    isPlaying: Boolean,
    currentStep: Int,
    activeChainSlot: PatternSlot,
    peakLevel: Float,
    isClipping: Boolean,
    compactStudioMode: Boolean = false,
    onOpenSmartPopup: () -> Unit = {},
    onOpenThemePicker: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeArrangementLabel by vm.activeArrangementLabel.collectAsStateWithLifecycle()
    val sidechainGainReduction by vm.sidechainGainReduction.collectAsStateWithLifecycle()
    val sidechainGainReductionDb by vm.sidechainGainReductionDb.collectAsStateWithLifecycle()
    val trackPeakLevels by vm.trackPeakLevels.collectAsStateWithLifecycle()
    val samples by vm.samples.collectAsStateWithLifecycle()
    val waveform by vm.waveform.collectAsStateWithLifecycle()
    val userPresets by vm.userPresets.collectAsStateWithLifecycle()
    val favoritePresetIds by vm.favoritePresetIds.collectAsStateWithLifecycle()
    val soundPresets by vm.soundPresets.collectAsStateWithLifecycle()
    val favoriteSoundPresetIds by vm.favoriteSoundPresetIds.collectAsStateWithLifecycle()
    val spectrumBands by vm.spectrumBands.collectAsStateWithLifecycle()
    val stereoCorrelation by vm.stereoCorrelation.collectAsStateWithLifecycle()
    val lufsEstimate by vm.lufsEstimate.collectAsStateWithLifecycle()
    val compGainReductionDb by vm.compGainReductionDb.collectAsStateWithLifecycle()
    val micIsRecording by vm.micIsRecording.collectAsStateWithLifecycle()
    val micInputLevel by vm.micInputLevel.collectAsStateWithLifecycle()
    val micRecordedMs by vm.micRecordedMs.collectAsStateWithLifecycle()
    val countInBeat by vm.countInBeat.collectAsStateWithLifecycle()
    val isRecordingAudioLoop by vm.isRecordingAudioLoop.collectAsStateWithLifecycle()
    val midiSupported by vm.midiSupported.collectAsStateWithLifecycle()
    val midiDevices by vm.midiDevices.collectAsStateWithLifecycle()
    val midiConnectedName by vm.midiConnectedName.collectAsStateWithLifecycle()
    val midiLastActivity by vm.midiLastActivity.collectAsStateWithLifecycle()
    val midiTargetTrack by vm.midiTargetTrack.collectAsStateWithLifecycle()
    val midiArmLiveRecord by vm.midiArmLiveRecord.collectAsStateWithLifecycle()
    val playheadSample by vm.playheadSample.collectAsStateWithLifecycle()
    val playheadBar by vm.playheadBar.collectAsStateWithLifecycle()

    val onTogglePlay = vm::togglePlayback
    val onUndo = vm::undo
    val onRedo = vm::redo
    val onDuplicateProject = vm::duplicateCurrentProject
    val onToggleFavorite = vm::toggleProjectFavorite
    val onBpmChange = vm::updateBpm
    val onSetStepCount = vm::setSequencerStepCount
    val onSelectPatternSlot = vm::selectPatternSlot
    val onApplyGroovePreset = vm::applyGroovePreset
    val onToggleDrumStep = vm::toggleDrumStep
    val onUpdateStepDetail = vm::updateStepDetail
    val onApplyEuclidean = vm::applyEuclidean
    val onReverseRow = vm::reverseDrumRow
    val onShiftRow = vm::shiftDrumRow
    val onDuplicateFirstBar = vm::duplicateFirstBar
    val onClearRow = vm::clearDrumRow
    val onToggleRowMute = vm::toggleDrumRowMute
    val onToggleRowSolo = vm::toggleDrumRowSolo
    val onToggleRowLock = vm::toggleDrumRowLock
    val onHumanizeBank = vm::humanizeBank
    val onApplyFill = vm::applyFillToBank
    val onSaveDrumPreset = vm::saveCurrentDrumPreset
    val onAuditionDrum: (DrumVoice) -> Unit = { voice -> vm.auditionDrum(voice) }
    val onUpdatePatternChain = vm::updatePatternChain
    val onSetPatternChainEnabled = vm::setPatternChainEnabled
    val onSetPatternChainRepeats = vm::setPatternChainRepeats
    val onSetArrangementMode = vm::setArrangementPlaybackEnabled
    val onSetMasterGain = vm::setMasterGain
    val onCopySlot = vm::copyCurrentPatternSlot
    val onPasteSlot = vm::pasteClipboardToCurrentSlot
    val onTogglePianoRollNote = vm::togglePianoRollNote
    val onUpdateNoteVelocity = vm::updateNoteVelocityAtStep
    val onSetLoopRegion = vm::setLoopRegion
    val onPickAudioToTranscribe = vm::transcribeAudioUri
    val onApplyDetectedTempoAndKey = vm::applyDetectedTempoAndKey
    val onRunSelfTestPhrase = vm::runSyntheticAudioToMidiSelfTest
    val onSendTranscribedToMelody = vm::sendTranscribedNotesToMelody
    val onExportTranscribedMidi = vm::exportTranscribedNotesMidi
    val onImportSampleUri = vm::importSampleUri
    val onUpdateSample = vm::updateSample
    val onDeleteSample = vm::deleteSample
    val onShowError = vm::showErrorBanner
    val onAuditionNote = vm::auditionNote
    val onAuditionChord = vm::auditionChord
    val onStampChordAtStep = vm::stampChordAtStep
    val onApplyChordProgression = vm::applyChordProgression
    val onUpdateWaveform = vm::updateTrackWaveform
    val onUpdateCutoff = vm::updateTrackCutoff
    val onUpdateTrackVolume = vm::updateTrackVolume
    val onUpdateTrackPan = vm::updateTrackPan
    val onUpdateTrackEq = vm::updateTrackEq
    val onToggleTrackMute = vm::toggleTrackMute
    val onToggleTrackSolo = vm::toggleTrackSolo
    val onToggleTrackLock = vm::toggleTrackLock
    val onUpdateMixSidechain = vm::updateMixSidechain
    val onUpdateMixReverb = vm::updateMixReverb
    val onUpdateMixChorus = vm::updateMixChorus
    val onUpdateMixDistortion = vm::updateMixDistortion
    val onUpdateMixStereoWidth = vm::updateMixStereoWidth
    val onUpdateMixDelay = vm::updateMixDelay
    val onUpdateMasterEq = vm::updateMasterEq
    val onUpdateMasteringLufs = vm::updateMasteringTargetLufs
    val onExportMidi = vm::exportMidi
    val onExportWav = vm::exportWav
    val onSetExportBitDepth = vm::setExportBitDepth
    val onExportArrangementWav = vm::exportArrangementWav
    val onExportTrackStems = vm::exportTrackStems
    val onExportStemsZip = vm::exportStemsZip
    val onExportFlac = vm::exportFlac
    val onExportCompressedAudio = vm::exportCompressedAudio
    val onTransformTrackNotes = vm::transformTrackNotes
    val onApplySynthPreset = vm::applySynthPreset
    val onUpdateFilterType = vm::updateTrackFilterType
    val onUpdateResonance = vm::updateTrackResonance
    val onUpdateDetune = vm::updateTrackDetune
    val onUpdateLfo = vm::updateTrackLfo
    val onUpdateAdsr = vm::updateTrackAdsr
    val onAssignSampleToVoice = vm::assignSampleToDrumVoice
    val onSaveFreesoundKey = vm::saveFreesoundKey
    val onSearchFreesound = vm::searchFreesound
    val onCacheFreesoundSample = vm::cacheFreesoundSample
    val onClearSampleCache = vm::clearSampleCache
    val onShareScript = vm::shareScriptIntent
    val onApplyQuickDirective = vm::applyDirective
    val onSaveOrDuplicatePreset = vm::saveOrDuplicateUserPreset
    val onDeleteUserPreset = vm::deleteUserPreset
    val onTogglePresetFavorite = vm::togglePresetFavorite
    val onUpdateCutoffAutomationStep = vm::updateTrackCutoffAutomationStep
    val onApplyCutoffAutomationPreset = vm::applyCutoffAutomationPreset
    val onToggleSectionFilterSweep = vm::toggleSectionFilterSweep
    val onApplyArrangementPreset = vm::applyArrangementPreset
    val onSaveSoundPreset = vm::saveSoundPreset
    val onLoadSoundPreset = vm::loadSoundPreset
    val onDuplicateSoundPreset = vm::duplicateSoundPreset
    val onDeleteSoundPreset = vm::deleteSoundPreset
    val onToggleSoundPresetFavorite = vm::toggleSoundPresetFavorite
    val onImportSoundPresetsJson = vm::importSoundPresetsJson
    val onExportAllSoundPresetsJson = vm::exportAllSoundPresetsJson
    val onExportSingleSoundPresetJson = vm::exportSingleSoundPresetJson
    val onShareSoundPresetIntent = vm::shareSoundPresetIntent
    val onShareAllSoundPresetsIntent = vm::shareAllSoundPresetsIntent
    val onUpdateTrackArp = vm::updateTrackArp
    val onRecordLiveNote = vm::recordLiveNote
    val onRecordLiveChord = vm::recordLiveChord
    val onAddArrangementSection = vm::addArrangementSection
    val onDuplicateArrangementSection = vm::duplicateArrangementSection
    val onDeleteArrangementSection = vm::deleteArrangementSection
    val onMoveArrangementSection = vm::moveArrangementSection
    val onUpdateArrangementSectionBars = vm::updateArrangementSectionBars
    val onUpdateArrangementSectionEnergy = vm::updateArrangementSectionEnergy
    val onToggleArrangementSectionTrack = vm::toggleArrangementSectionTrack
    val onUpdateMixExtraFx = vm::updateMixExtraFx
    val onUpdateTrackAutomationStep = vm::updateTrackAutomationStep
    val onApplyTrackAutomationPreset = vm::applyTrackAutomationPreset
    val onTapTempo = { vm.tapTempo() }
    val onResetMix = vm::resetMixToClean
    val onSetLiveXyFx = vm::setLiveXyFx
    val onResetLiveXyFx = vm::resetLiveXyFx
    val onUpdateMixCompressor = vm::updateMixCompressor
    val onStartMicRecording = vm::startMicRecording
    val onStopMicRecording = vm::stopMicRecording
    val onImportMidiBytes = vm::importMidiBytes
    val onUndoSteps = vm::undoSteps
    val onRedoSteps = vm::redoSteps
    val onUpdateFmAndWavetable = vm::updateTrackFmAndWavetable
    val onUpdateModMatrix = vm::updateTrackModMatrix
    val onSliceSample = vm::sliceAudioSample
    val onSliceDemoBreak = vm::sliceBuiltInBreakLoop
    val onAuditionSlice = vm::auditionAudioSlice
    val onAssignSliceToPad = vm::assignSliceToPad
    val onAutoMapSlices = vm::autoMapSlicesToPads
    val onGenerateAiSection = vm::generateAiSection
    val onGenerateFullSongArc = vm::generateFullAiSongArc
    val onToggleCompactStudioMode = vm::setCompactStudioMode
    val onToggleMetronome = vm::toggleMetronome
    val onToggleCountIn = vm::toggleCountIn
    val onStartAudioLoopRecord = vm::startAudioLoopOverdubRecording
    val onStopAudioLoopRecord = vm::stopAudioLoopOverdubRecording
    val onAuditionAudioLoopClip = vm::auditionAudioLoopClip
    val onUpdateAudioLoopClip = vm::updateAudioLoopClip
    val onDeleteAudioLoopClip = vm::deleteAudioLoopClip
    val onRefreshMidiDevices = vm::refreshMidiDevices
    val onConnectMidiDevice = vm::connectMidiDevice
    val onDisconnectMidiDevice = vm::disconnectMidiDevice
    val onSelectMidiTargetTrack = vm::setMidiTargetTrack
    val onSetMidiArmLiveRecord = vm::setMidiArmLiveRecord
    val onGenerateAiTransitions = vm::generateAiTransitionsAndFills
    val onNotify: (String) -> Unit = { msg -> vm.showBanner(msg) }
    val context = LocalContext.current
    val project = uiState.currentProject
    var selectedTab by remember { mutableStateOf(WorkspaceTab.DRUMS) }
    var selectedSynthTrack by remember { mutableStateOf(TrackType.MAIN_MELODY) }
    val midiImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()?.let { bytes ->
                onImportMidiBytes(selectedSynthTrack, bytes, true)
            }
        }
    }
    val arrangeMediaImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            vm.importExternalMediaToArrangeur(uri)
        }
    }
    val launchArrangeMediaImport: () -> Unit = {
        arrangeMediaImportLauncher.launch(
            arrayOf("audio/*", "audio/midi", "audio/x-midi", "application/octet-stream"),
        )
    }
    val handleOpenBlockInStudio: (ArrangeBlock) -> Unit = { block ->
        val (trackType, _) = vm.prepareStudioForBlock(block.id)
        when (block.kind) {
            ArrangeBlockKind.PATTERN -> selectedTab = WorkspaceTab.DRUMS
            ArrangeBlockKind.MIDI -> {
                if (trackType != null && !trackType.isPercussive) {
                    selectedSynthTrack = trackType
                }
                selectedTab = WorkspaceTab.PIANO_ROLL
            }
            ArrangeBlockKind.AUDIO -> selectedTab = WorkspaceTab.LIVE
        }
    }
    var keyboardOctave by remember { mutableStateOf(4) }
    var presetSearchQuery by remember { mutableStateOf("") }
    var selectedPresetCategory by remember { mutableStateOf("Tous") }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameDraft by remember { mutableStateOf("") }
    var showMixConsoleMode by remember { mutableStateOf(true) }
    var showUndoHistorySheet by remember { mutableStateOf(false) }
    var companionTabIdx by remember { mutableStateOf(0) }
    val appLang = LocalAppLanguage.current

    if (showUndoHistorySheet) {
        UndoHistoryBottomSheet(
            undoLabels = uiState.undoHistoryLabels,
            redoLabels = uiState.redoHistoryLabels,
            onUndoSteps = onUndoSteps,
            onRedoSteps = onRedoSteps,
            onDismiss = { showUndoHistorySheet = false },
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isSplitPane = maxWidth >= 840.dp

        Row(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = (if (isSplitPane) Modifier.weight(0.62f).fillMaxHeight() else Modifier.fillMaxSize())
                    .testTag("workspace_lazy_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
        item {
            CompactTransportBar(
                project = project,
                isPlaying = isPlaying,
                currentStep = currentStep,
                waveform = waveform,
                onTogglePlay = onTogglePlay,
            )
        }

        // Quick Actions Bar: Undo / Redo / Duplicate / Favorite + BPM
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onUndo,
                            enabled = uiState.canUndo,
                            modifier = Modifier.testTag("workspace_undo_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo")
                        }
                        IconButton(
                            onClick = onRedo,
                            enabled = uiState.canRedo,
                            modifier = Modifier.testTag("workspace_redo_btn"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo")
                        }
                        IconButton(
                            onClick = { showUndoHistorySheet = true },
                            modifier = Modifier.testTag("workspace_undo_history_btn"),
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = StudioStrings.undoHistoryTitle(appLang))
                        }
                        IconButton(
                            onClick = onDuplicateProject,
                            modifier = Modifier.testTag("workspace_duplicate_btn"),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate project")
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("workspace_favorite_btn"),
                        ) {
                            Icon(
                                if (project.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                contentDescription = "Toggle favorite",
                                tint = if (project.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${project.bpm} BPM • ${project.rootKey.displayName} ${project.scale.displayName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = uiState.autoSaveLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { onBpmChange((project.bpm - 1).coerceIn(60, 200)) },
                            modifier = Modifier.testTag("workspace_bpm_minus"),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Diminuer le BPM")
                        }
                        Slider(
                            value = project.bpm.toFloat(),
                            onValueChange = { onBpmChange(it.toInt()) },
                            valueRange = 60f..200f,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workspace_bpm_slider"),
                        )
                        IconButton(
                            onClick = { onBpmChange((project.bpm + 1).coerceIn(60, 200)) },
                            modifier = Modifier.testTag("workspace_bpm_plus"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Augmenter le BPM")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { onBpmChange((project.bpm - 5).coerceIn(60, 200)) },
                            label = { Text("−5") },
                            modifier = Modifier.testTag("workspace_bpm_minus_5"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = { onBpmChange((project.bpm + 5).coerceIn(60, 200)) },
                            label = { Text("+5") },
                            modifier = Modifier.testTag("workspace_bpm_plus_5"),
                        )
                        FilterChip(
                            selected = false,
                            onClick = onTapTempo,
                            label = { Text("Tap Tempo") },
                            modifier = Modifier.testTag("workspace_tap_tempo"),
                        )
                    }
                }
            }
        }

        // One-Tap Comfort & Sound Quick Strip
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = onOpenSmartPopup,
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (appLang == com.example.data.preferences.AppLanguage.FR) "Popup IA" else "AI Popup") },
                    modifier = Modifier.testTag("workspace_open_smart_popup"),
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("BALANCE_MIX", if (appLang == com.example.data.preferences.AppLanguage.FR) "Équilibrer Mix" else "Balance Mix") },
                    label = { Text(if (appLang == com.example.data.preferences.AppLanguage.FR) "Équilibrer Mix" else "Balance Mix") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("MASTER_WARM", "Warm Tape") },
                    label = { Text("Warm Tape") },
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("MASTER_CLUB", "Club Punch") },
                    label = { Text("Club Punch") },
                )
                FilterChip(
                    selected = false,
                    onClick = onResetMix,
                    label = { Text(if (appLang == com.example.data.preferences.AppLanguage.FR) "Réinit. Mix" else "Reset Mix") },
                    modifier = Modifier.testTag("workspace_reset_mix"),
                )
                FilterChip(
                    selected = false,
                    onClick = { onApplyQuickDirective("MASTER_CINEMA", "Wide Cinema") },
                    label = { Text("Wide Cinema") },
                )
                FilterChip(
                    selected = compactStudioMode,
                    onClick = { onToggleCompactStudioMode(!compactStudioMode) },
                    label = { Text(StudioStrings.compactStudioModeLabel(appLang)) },
                    modifier = Modifier.testTag("workspace_compact_mode_chip"),
                )
                FilterChip(
                    selected = false,
                    onClick = onOpenThemePicker,
                    leadingIcon = { Icon(Icons.Rounded.Palette, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Thèmes") },
                )
            }
        }

        // Workspace Module Tabs
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WorkspaceTab.entries.forEach { tab ->
                    FilterChip(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        label = { Text(StudioStrings.tabLabel(appLang, tab.name)) },
                        modifier = Modifier.testTag("workspace_tab_${tab.name.lowercase()}"),
                    )
                }
            }
        }

        if (uiState.editingArrangeBlockId != null) {
            val editingBlock = project.arrangeBlocks.firstOrNull { it.id == uiState.editingArrangeBlockId }
            if (editingBlock != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("isolated_block_edit_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Édition isolée : ${editingBlock.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            TextButton(
                                onClick = vm::clearEditingArrangeBlock,
                                modifier = Modifier.testTag("isolated_block_edit_exit_btn"),
                            ) {
                                Text("Quitter")
                            }
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            WorkspaceTab.LIVE -> {
                item {
                    LivePerformAndXyPadSection(
                        project = project,
                        activeChainSlot = activeChainSlot,
                        isPlaying = isPlaying,
                        trackPeakLevels = trackPeakLevels,
                        onSwitchPatternSlot = onSelectPatternSlot,
                        onToggleTrackMute = onToggleTrackMute,
                        onToggleTrackSolo = onToggleTrackSolo,
                        onSetLiveXyFx = onSetLiveXyFx,
                        onResetLiveXyFx = onResetLiveXyFx,
                    )
                }
                item {
                    AudioLoopTrackCard(
                        clips = project.audioLoopClips,
                        bpm = project.bpm,
                        rootKey = project.rootKey,
                        scale = project.scale,
                        metronomeEnabled = project.metronomeEnabled,
                        countInEnabled = project.countInEnabled,
                        countInBeat = countInBeat,
                        isRecordingLoop = isRecordingAudioLoop,
                        inputLevel = micInputLevel,
                        recordedMs = micRecordedMs,
                        onToggleMetronome = onToggleMetronome,
                        onToggleCountIn = onToggleCountIn,
                        onStartRecordLoop = onStartAudioLoopRecord,
                        onStopRecordLoop = onStopAudioLoopRecord,
                        onAuditionClip = onAuditionAudioLoopClip,
                        onUpdateClip = onUpdateAudioLoopClip,
                        onDeleteClip = onDeleteAudioLoopClip,
                        onPermissionDenied = { msg -> onNotify(msg) },
                    )
                }
                item {
                    MidiHardwareCard(
                        midiSupported = midiSupported,
                        devices = midiDevices,
                        connectedDeviceName = midiConnectedName,
                        lastActivityLabel = midiLastActivity,
                        targetTrack = midiTargetTrack,
                        armLiveRecord = midiArmLiveRecord,
                        onRefreshDevices = onRefreshMidiDevices,
                        onConnectDevice = onConnectMidiDevice,
                        onDisconnectDevice = onDisconnectMidiDevice,
                        onSelectTargetTrack = onSelectMidiTargetTrack,
                        onSetArmLiveRecord = onSetMidiArmLiveRecord,
                    )
                }
            }

            WorkspaceTab.DRUMS -> {
                item {
                    DrumSequencerV2Section(
                        project = project,
                        isPlaying = isPlaying,
                        currentStep = currentStep,
                        activeChainSlot = activeChainSlot,
                        activeArrangementLabel = activeArrangementLabel,
                        peakLevel = peakLevel,
                        isClipping = isClipping,
                        patternClipboardLabel = uiState.patternClipboardLabel,
                        onSetStepCount = onSetStepCount,
                        onSelectPatternSlot = onSelectPatternSlot,
                        onApplyGroovePreset = onApplyGroovePreset,
                        onToggleDrumStep = onToggleDrumStep,
                        onUpdateStepDetail = onUpdateStepDetail,
                        onApplyEuclidean = onApplyEuclidean,
                        onReverseRow = onReverseRow,
                        onShiftRow = onShiftRow,
                        onDuplicateFirstBar = onDuplicateFirstBar,
                        onClearRow = onClearRow,
                        onToggleRowMute = onToggleRowMute,
                        onToggleRowSolo = onToggleRowSolo,
                        onToggleRowLock = onToggleRowLock,
                        onHumanizeBank = onHumanizeBank,
                        onApplyFill = onApplyFill,
                        onSaveDrumPreset = onSaveDrumPreset,
                        onAuditionDrum = onAuditionDrum,
                        onUpdatePatternChain = onUpdatePatternChain,
                        onSetPatternChainEnabled = onSetPatternChainEnabled,
                        onSetPatternChainRepeats = onSetPatternChainRepeats,
                        onSetArrangementMode = onSetArrangementMode,
                        onSetMasterGain = onSetMasterGain,
                        onCopySlot = onCopySlot,
                        onPasteSlot = onPasteSlot,
                    )
                }
            }

            WorkspaceTab.PIANO_ROLL -> {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (appLang == com.example.data.preferences.AppLanguage.FR) "Importer un fichier MIDI (.mid)" else "Import MIDI File (.mid)",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = if (appLang == com.example.data.preferences.AppLanguage.FR) "Vers : ${selectedSynthTrack.displayName} (tempo & grille auto)" else "Target: ${selectedSynthTrack.displayName} (auto BPM & grid)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    midiImportLauncher.launch(arrayOf("audio/midi", "audio/x-midi", "application/octet-stream", "*/*"))
                                },
                                modifier = Modifier.testTag("piano_roll_import_midi_btn"),
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (appLang == com.example.data.preferences.AppLanguage.FR) "Ouvrir .MID" else "Open .MID")
                            }
                        }
                    }
                }
                item {
                    PianoRollV2Section(
                        project = project,
                        selectedSynthTrack = selectedSynthTrack,
                        transcribedNotes = uiState.transcribedNotes,
                        audioAnalysisReport = uiState.audioAnalysisReport,
                        isTranscribingAudio = uiState.isTranscribingAudio,
                        isPlaying = isPlaying,
                        currentStep = currentStep,
                        onSelectSynthTrack = { selectedSynthTrack = it },
                        onToggleNote = onTogglePianoRollNote,
                        onUpdateStepVelocity = onUpdateNoteVelocity,
                        onSetLoopRegion = onSetLoopRegion,
                        onPickAudioToTranscribe = onPickAudioToTranscribe,
                        onApplyDetectedTempoAndKey = onApplyDetectedTempoAndKey,
                        onRunSelfTestPhrase = onRunSelfTestPhrase,
                        onSendTranscribedToMelody = onSendTranscribedToMelody,
                        onExportTranscribedMidi = onExportTranscribedMidi,
                        onTransformNotes = onTransformTrackNotes,
                    )
                }
            }

            WorkspaceTab.SYNTH -> {
                val track = project.tracks.firstOrNull { it.type == selectedSynthTrack }
                    ?: project.tracks.first { !it.type.isPercussive }
                val pianoNotes = MusicTheory.scaleNotes(project.rootKey, project.scale, keyboardOctave) +
                    listOf(MusicTheory.scaleNotes(project.rootKey, project.scale, (keyboardOctave + 1).coerceAtMost(6)).first())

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
                            Text("Oscillator Synthesizer • ${track.name}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Preset: ${track.preset.name} • ${track.preset.filterType.label} ${track.preset.filterCutoffHz.toInt()} Hz • ADSR ${track.preset.attackMs}/${track.preset.decayMs}/${(track.preset.sustain * 100).toInt()}%/${track.preset.releaseMs}ms",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val isCurFav = track.preset.id in favoritePresetIds
                            val allAvailablePresets = remember(userPresets) { userPresets + SynthPresetLibrary.allPresets }
                            val filteredPresets = remember(allAvailablePresets, presetSearchQuery, selectedPresetCategory, favoritePresetIds) {
                                allAvailablePresets.filter { preset ->
                                    val matchesQuery = presetSearchQuery.isBlank() ||
                                        preset.name.contains(presetSearchQuery.trim(), ignoreCase = true) ||
                                        preset.waveform.label.contains(presetSearchQuery.trim(), ignoreCase = true)
                                    val matchesCat = when (selectedPresetCategory) {
                                        "Tous" -> true
                                        "Favoris" -> preset.id in favoritePresetIds
                                        "Perso" -> preset.id.startsWith("user_")
                                        else -> SynthPresetLibrary.presetCategory(preset) == selectedPresetCategory
                                    }
                                    matchesQuery && matchesCat
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${SynthPresetLibrary.allPresets.size} Presets + ${userPresets.size} Perso",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { onTogglePresetFavorite(track.preset.id) }) {
                                        Icon(
                                            imageVector = if (isCurFav) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = "Favori preset",
                                            tint = if (isCurFav) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            presetNameDraft = "${track.preset.name} Perso"
                                            showSavePresetDialog = true
                                        },
                                        modifier = Modifier.testTag("save_user_preset_btn"),
                                    ) {
                                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sauver / Dupliquer")
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = presetSearchQuery,
                                onValueChange = { presetSearchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                label = { Text("Rechercher preset synthé...") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                (SynthPresetLibrary.allCategories + listOf("Favoris", "Perso")).forEach { cat ->
                                    FilterChip(
                                        selected = selectedPresetCategory == cat,
                                        onClick = { selectedPresetCategory = cat },
                                        label = { Text(cat, maxLines = 1) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (filteredPresets.isEmpty()) {
                                    Text(
                                        "Aucun preset pour ce filtre.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    filteredPresets.forEach { preset ->
                                        val isUser = preset.id.startsWith("user_")
                                        val isFav = preset.id in favoritePresetIds
                                        FilterChip(
                                            selected = track.preset.id == preset.id,
                                            onClick = { onApplySynthPreset(track.type, preset) },
                                            label = {
                                                Text(
                                                    buildString {
                                                        if (isFav) append("★ ")
                                                        if (isUser) append("[Perso] ")
                                                        append(preset.name)
                                                    },
                                                    maxLines = 1,
                                                )
                                            },
                                            trailingIcon = if (isUser) {
                                                {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Supprimer preset",
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable { onDeleteUserPreset(preset.id) },
                                                    )
                                                }
                                            } else null,
                                        )
                                    }
                                }
                            }
                            if (showSavePresetDialog) {
                                AlertDialog(
                                    onDismissRequest = { showSavePresetDialog = false },
                                    title = { Text("Sauvegarder / Dupliquer Preset") },
                                    text = {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(
                                                "Enregistrez les réglages actuels (${track.preset.waveform.label}, ${track.preset.filterType.label} ${track.preset.filterCutoffHz.toInt()} Hz, ADSR) en tant que preset réutilisable.",
                                                style = MaterialTheme.typography.bodySmall,
                                            )
                                            OutlinedTextField(
                                                value = presetNameDraft,
                                                onValueChange = { presetNameDraft = it },
                                                label = { Text("Nom du preset") },
                                                singleLine = true,
                                            )
                                        }
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            onSaveOrDuplicatePreset(track.preset, presetNameDraft, null, track.type)
                                            showSavePresetDialog = false
                                        }) {
                                            Text("Créer copie")
                                        }
                                    },
                                    dismissButton = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (track.preset.id.startsWith("user_")) {
                                                TextButton(onClick = {
                                                    onSaveOrDuplicatePreset(track.preset, presetNameDraft, track.preset.id, track.type)
                                                    showSavePresetDialog = false
                                                }) {
                                                    Text("Écraser")
                                                }
                                            }
                                            TextButton(onClick = { showSavePresetDialog = false }) { Text("Annuler") }
                                        }
                                    },
                                )
                            }
                            Text("Oscillator Waveform", style = MaterialTheme.typography.labelMedium)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                OscillatorWaveform.entries.forEach { wf ->
                                    FilterChip(
                                        selected = track.preset.waveform == wf,
                                        onClick = { onUpdateWaveform(track.type, wf) },
                                        label = { Text(wf.label, maxLines = 1) },
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("SVF Filter", style = MaterialTheme.typography.labelMedium)
                                FilterType.entries.forEach { ft ->
                                    FilterChip(
                                        selected = track.preset.filterType == ft,
                                        onClick = { onUpdateFilterType(track.type, ft) },
                                        label = { Text(ft.label) },
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Cutoff: ${track.preset.filterCutoffHz.toInt()} Hz", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = track.preset.filterCutoffHz,
                                    onValueChange = { onUpdateCutoff(track.type, it) },
                                    valueRange = 80f..8500f,
                                )
                                Text("Resonance: ${(track.preset.resonance * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Slider(
                                    value = track.preset.resonance,
                                    onValueChange = { onUpdateResonance(track.type, it) },
                                    valueRange = 0f..0.86f,
                                )
                            }
                            // Per-step SVF Cutoff Automation (16 steps)
                            val autoCurve = remember(track.cutoffAutomation) {
                                if (track.cutoffAutomation.size == 16) track.cutoffAutomation else List(16) { 1.0f }
                            }
                            val hasActiveAuto = track.cutoffAutomation.isNotEmpty()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        if (hasActiveAuto) "Automation Cutoff (16 pas • active)" else "Automation Cutoff (16 pas)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (hasActiveAuto) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        "Tap pour cycler",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    val autoPresets = listOf(
                                        "FLAT" to "Plat",
                                        "RISE" to "Montée",
                                        "FALL" to "Descente",
                                        "PULSE" to "Pulse",
                                        "WAVE" to "Onde",
                                        "RANDOM" to "Aléa",
                                    )
                                    autoPresets.forEach { (key, label) ->
                                        FilterChip(
                                            selected = key == "FLAT" && !hasActiveAuto,
                                            onClick = { onApplyCutoffAutomationPreset(track.type, key) },
                                            label = { Text(label, maxLines = 1) },
                                            modifier = Modifier.testTag("cutoff_auto_preset_${key.lowercase()}"),
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    val activeStepMod = currentStep % 16
                                    autoCurve.forEachIndexed { stepIdx, mult ->
                                        val norm = ((mult - 0.25f) / 1.75f).coerceIn(0.08f, 1f)
                                        val isNow = isPlaying && stepIdx == activeStepMod
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .width(28.dp)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (isNow) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                )
                                                .clickable {
                                                    val next = when {
                                                        mult < 0.6f -> 1.0f
                                                        mult < 1.2f -> 1.55f
                                                        mult < 1.7f -> 1.95f
                                                        else -> 0.35f
                                                    }
                                                    onUpdateCutoffAutomationStep(track.type, stepIdx, next)
                                                }
                                                .testTag("cutoff_auto_step_$stepIdx"),
                                            contentAlignment = Alignment.BottomCenter,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height((48f * norm).dp)
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(
                                                        when {
                                                            isNow -> MaterialTheme.colorScheme.primary
                                                            hasActiveAuto -> MaterialTheme.colorScheme.secondary
                                                            else -> MaterialTheme.colorScheme.outline
                                                        }
                                                    ),
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    "Unison & Detune (${track.preset.unisonVoices}x • ${track.preset.detuneCents.toInt()} ct)",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                                FilterChip(
                                    selected = track.preset.unisonVoices >= 2,
                                    onClick = {
                                        val nextVoices = if (track.preset.unisonVoices >= 2) 1 else 2
                                        onUpdateDetune(track.type, if (nextVoices == 2) 12f else 0f, nextVoices)
                                    },
                                    label = { Text(if (track.preset.unisonVoices >= 2) "2x Unison" else "1x Mono") },
                                )
                            }
                            Slider(
                                value = track.preset.detuneCents,
                                onValueChange = { onUpdateDetune(track.type, it, track.preset.unisonVoices) },
                                valueRange = 0f..45f,
                            )
                            Text("LFO Vibrato / Tremolo", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Rate: ${"%.1f".format(track.preset.lfoRateHz)} Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.lfoRateHz,
                                        onValueChange = { onUpdateLfo(track.type, it, track.preset.lfoDepth) },
                                        valueRange = 0f..12f,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Depth: ${(track.preset.lfoDepth * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.lfoDepth,
                                        onValueChange = { onUpdateLfo(track.type, track.preset.lfoRateHz, it) },
                                        valueRange = 0f..1f,
                                    )
                                }
                            }
                            Text("Enveloppe ADSR", style = MaterialTheme.typography.labelMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Attack: ${track.preset.attackMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.attackMs.toFloat(),
                                        onValueChange = { onUpdateAdsr(track.type, it.toInt(), track.preset.decayMs, track.preset.sustain, track.preset.releaseMs) },
                                        valueRange = 4f..600f,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Decay: ${track.preset.decayMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.decayMs.toFloat(),
                                        onValueChange = { onUpdateAdsr(track.type, track.preset.attackMs, it.toInt(), track.preset.sustain, track.preset.releaseMs) },
                                        valueRange = 10f..1200f,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Sustain: ${(track.preset.sustain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.sustain,
                                        onValueChange = { onUpdateAdsr(track.type, track.preset.attackMs, track.preset.decayMs, it, track.preset.releaseMs) },
                                        valueRange = 0.05f..1f,
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Release: ${track.preset.releaseMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Slider(
                                        value = track.preset.releaseMs.toFloat(),
                                        onValueChange = { onUpdateAdsr(track.type, track.preset.attackMs, track.preset.decayMs, track.preset.sustain, it.toInt()) },
                                        valueRange = 25f..1500f,
                                    )
                                }
                            }
                            FmWavetableModMatrixCard(
                                trackType = track.type,
                                preset = track.preset,
                                onSelectWaveform = onUpdateWaveform,
                                onUpdateFmAndWavetable = onUpdateFmAndWavetable,
                                onUpdateModMatrix = onUpdateModMatrix,
                            )
                            ArpAndStrumCard(
                                trackType = track.type,
                                arp = track.arp,
                                onUpdateArp = onUpdateTrackArp,
                            )
                            LiveKeyboardAndChordsSection(
                                rootKey = project.rootKey,
                                scale = project.scale,
                                waveform = track.preset.waveform,
                                currentStep = currentStep,
                                onAuditionNote = onAuditionNote,
                                onAuditionChord = onAuditionChord,
                                onStampChordAtStep = onStampChordAtStep,
                                onApplyChordProgression = onApplyChordProgression,
                                onRecordLiveNote = { midi, step, quantize, overdub ->
                                    onRecordLiveNote(track.type, midi, step, quantize, overdub)
                                },
                                onRecordLiveChord = { midis, step, quantize, overdub ->
                                    onRecordLiveChord(track.type, midis, step, quantize, overdub)
                                },
                            )
                        }
                    }
                }
            }

            WorkspaceTab.ARRANGE -> {
                item {
                    ArrangeurTimelineSection(
                        project = project,
                        isPlaying = isPlaying,
                        playheadSample = playheadSample,
                        playheadBar = playheadBar,
                        crashRecoveryNotice = uiState.crashRecoveryNotice,
                        onDismissCrashRecovery = vm::dismissCrashRecoveryNotice,
                        onStartArrangementFromBar = vm::startArrangementFromBar,
                        onStopPlayback = { if (isPlaying) onTogglePlay() },
                        onSeekToBar = vm::seekArrangementToBar,
                        onSetLoopZone = vm::setArrangeLoopZone,
                        onSetTrackMute = { trackId, muted ->
                            vm.executeArrangeCommand(ArrangeCommand.SetTrackState(trackId = trackId, muted = muted))
                        },
                        onSetTrackSolo = { trackId, solo ->
                            vm.executeArrangeCommand(ArrangeCommand.SetTrackState(trackId = trackId, solo = solo))
                        },
                        audioBpmWarningMessage = uiState.audioBpmWarningMessage,
                        onDismissAudioBpmWarning = vm::dismissAudioBpmWarning,
                        onExecuteCommand = vm::executeArrangeCommand,
                        onOpenBlockInStudio = handleOpenBlockInStudio,
                        onPlacePatternSlot = { slot, trackId, bar ->
                            vm.addLibraryPatternToArrangeur(slot, trackId, bar)
                        },
                        onPlaceTrackLoop = { trackType, trackId, bar ->
                            vm.addLibraryTrackLoopToArrangeur(trackType, trackId, bar)
                        },
                        onPlaceAudioClip = vm::addLibraryAudioClipToArrangeur,
                        onImportWavMp3Midi = launchArrangeMediaImport,
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "Arrangement Timeline (${project.totalBars} bars • ~${project.durationSeconds}s)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                "Chords: ${project.chords.joinToString("  |  ") { it.symbol }}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    "RADIO_2M" to "Radio 2m",
                                    "CLUB_EXT" to "Club Extended",
                                    "QUICK_DROP" to "Intro → Drop",
                                    "AMBIENT_FLOW" to "Ambient Flow",
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onApplyArrangementPreset(key) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("arrange_preset_${key.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    ArrangementEditorSection(
                        sections = project.arrangement,
                        availableTrackTypes = project.tracks.map { it.type }.distinct(),
                        onAddSection = onAddArrangementSection,
                        onDuplicateSection = onDuplicateArrangementSection,
                        onDeleteSection = onDeleteArrangementSection,
                        onMoveSection = onMoveArrangementSection,
                        onUpdateBars = onUpdateArrangementSectionBars,
                        onUpdateEnergy = onUpdateArrangementSectionEnergy,
                        onToggleTrack = onToggleArrangementSectionTrack,
                        onToggleFilterSweep = onToggleSectionFilterSweep,
                        onGenerateAiSection = onGenerateAiSection,
                        onGenerateFullSongArc = onGenerateFullSongArc,
                        onGenerateAiTransitions = onGenerateAiTransitions,
                        onRenameSection = vm::renameArrangementSection,
                        onDoubleSection = vm::doubleArrangementSection,
                        onInsertBarsAt = vm::insertArrangementBars,
                        includeSectionCards = false,
                    )
                }
                items(
                    count = project.arrangement.size,
                    key = { idx -> project.arrangement[idx].id },
                ) { idx ->
                    val section = project.arrangement[idx]
                    val startBar = project.arrangement.take(idx).sumOf { it.bars }
                    com.example.ui.screens.workspace.ArrangementSectionCard(
                        idx = idx,
                        section = section,
                        totalSections = project.arrangement.size,
                        availableTrackTypes = project.tracks.map { it.type }.distinct(),
                        onMoveSection = onMoveArrangementSection,
                        onDuplicateSection = onDuplicateArrangementSection,
                        onDeleteSection = onDeleteArrangementSection,
                        onUpdateBars = onUpdateArrangementSectionBars,
                        onUpdateEnergy = onUpdateArrangementSectionEnergy,
                        onToggleTrack = onToggleArrangementSectionTrack,
                        onToggleFilterSweep = onToggleSectionFilterSweep,
                        onRenameSection = vm::renameArrangementSection,
                        onDoubleSection = vm::doubleArrangementSection,
                        onInsertBarsAt = { bars -> vm.insertArrangementBars(startBar, bars) },
                    )
                }
            }

            WorkspaceTab.MIX_EXPORT -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = showMixConsoleMode,
                            onClick = { showMixConsoleMode = true },
                            label = { Text(StudioStrings.viewConsole(appLang)) },
                            modifier = Modifier.testTag("mix_view_console"),
                        )
                        FilterChip(
                            selected = !showMixConsoleMode,
                            onClick = { showMixConsoleMode = false },
                            label = { Text(StudioStrings.viewDetailed(appLang)) },
                            modifier = Modifier.testTag("mix_view_detailed"),
                        )
                    }
                }

                if (showMixConsoleMode) {
                    item {
                        MixConsoleSection(
                            tracks = project.tracks,
                            trackPeakLevels = trackPeakLevels,
                            masterGain = project.masterGain,
                            masterPeak = peakLevel,
                            isClipping = isClipping,
                            onVolumeChange = onUpdateTrackVolume,
                            onToggleMute = onToggleTrackMute,
                            onToggleSolo = onToggleTrackSolo,
                            onToggleLock = onToggleTrackLock,
                            onMasterGainChange = onSetMasterGain,
                            onPanChange = onUpdateTrackPan,
                            onEqChange = onUpdateTrackEq,
                        )
                    }
                } else {
                    items(project.tracks, key = { it.id }) { trk ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(trk.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${trk.preset.name} • ${(trk.volume * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onToggleTrackMute(trk.id) }) {
                                    Icon(
                                        if (trk.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (trk.muted) "Unmute ${trk.name}" else "Mute ${trk.name}",
                                        tint = if (trk.muted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(onClick = { onToggleTrackSolo(trk.id) }) {
                                    Text(
                                        "S",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = if (trk.solo) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onToggleTrackLock(trk.id) }) {
                                    Icon(
                                        if (trk.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = if (trk.locked) "Unlock ${trk.name}" else "Lock ${trk.name}",
                                        tint = if (trk.locked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Slider(
                                value = trk.volume,
                                onValueChange = { onUpdateTrackVolume(trk.id, it) },
                                valueRange = 0f..1f,
                            )
                            val panText = when {
                                trk.pan < -0.05f -> "L ${(kotlin.math.abs(trk.pan) * 100).toInt()}"
                                trk.pan > 0.05f -> "R ${(trk.pan * 100).toInt()}"
                                else -> "C"
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("Pan $panText", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = trk.pan,
                                    onValueChange = { onUpdateTrackPan(trk.id, it) },
                                    valueRange = -1f..1f,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("EQ 3 bandes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    TextButton(
                                        onClick = { onUpdateTrackEq(trk.id, 0f, 0f, 0f) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    ) {
                                        Text("Reset EQ", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Low ${trk.eqLowDb.toInt()} dB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                                    Slider(
                                        value = trk.eqLowDb,
                                        onValueChange = { onUpdateTrackEq(trk.id, it, trk.eqMidDb, trk.eqHighDb) },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Mid ${trk.eqMidDb.toInt()} dB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                                    Slider(
                                        value = trk.eqMidDb,
                                        onValueChange = { onUpdateTrackEq(trk.id, trk.eqLowDb, it, trk.eqHighDb) },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("High ${trk.eqHighDb.toInt()} dB", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp))
                                    Slider(
                                        value = trk.eqHighDb,
                                        onValueChange = { onUpdateTrackEq(trk.id, trk.eqLowDb, trk.eqMidDb, it) },
                                        valueRange = -12f..12f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
                }

                // Real-time 24-band FFT Spectrum Analyzer & Stereo Phase Correlation
                item {
                    LiveSpectrumAndStereoMeterCard(
                        bands = spectrumBands,
                        stereoCorrelation = stereoCorrelation,
                        lufsEstimate = lufsEstimate,
                    )
                }

                // Master Bus Compressor & Brickwall Limiter
                if (!compactStudioMode) {
                    item {
                        MasterCompressorLimiterCard(
                            mix = project.mix,
                            compGainReductionDb = compGainReductionDb,
                            onUpdateCompressor = onUpdateMixCompressor,
                        )
                    }
                }

                // Master 3-Band Visual EQ
                item {
                    MasterEqVisualCard(
                        mix = project.mix,
                        onUpdateMasterEq = onUpdateMasterEq,
                    )
                }

                // BPM-Synced Stereo Ping-Pong Delay, Extra Analog FX & Send Automation (hidden in Compact Mode)
                if (!compactStudioMode) {
                    item {
                        BpmStereoDelayCard(
                            bpm = project.bpm,
                            mix = project.mix,
                            onUpdateDelay = onUpdateMixDelay,
                        )
                    }

                    item {
                        ExtraDspFxCard(
                            mix = project.mix,
                            onUpdateExtraFx = onUpdateMixExtraFx,
                        )
                    }

                    item {
                        TrackSendAutomationCard(
                            tracks = project.tracks,
                            onUpdateStep = onUpdateTrackAutomationStep,
                            onApplyPreset = onApplyTrackAutomationPreset,
                        )
                    }
                }

                // Master & Export
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Mastering, FX & Render", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Sidechain Depth: ${(project.mix.sidechainAmount * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    if (sidechainGainReduction > 0.005f) {
                                        "GR ${"%.1f".format(sidechainGainReductionDb)} dB (-${(sidechainGainReduction * 100).toInt()}%)"
                                    } else "GR 0.0 dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sidechainGainReduction > 0.005f) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(sidechainGainReduction.coerceIn(0f, 1f))
                                        .height(6.dp)
                                        .background(MaterialTheme.colorScheme.secondary),
                                )
                            }
                            Slider(value = project.mix.sidechainAmount, onValueChange = onUpdateMixSidechain, valueRange = 0f..0.9f)
                            Text("Reverb Mix: ${(project.mix.reverbMix * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.reverbMix, onValueChange = onUpdateMixReverb, valueRange = 0.05f..0.75f)
                            Text("Chorus Depth: ${(project.mix.chorusDepth * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.chorusDepth, onValueChange = onUpdateMixChorus, valueRange = 0f..1f)
                            Text("Warm Drive / Saturation: ${(project.mix.distortionDrive * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mix.distortionDrive, onValueChange = onUpdateMixDistortion, valueRange = 0f..1f)
                            Text("Largeur Stéréo (Mid/Side): ${(project.mix.stereoWidth * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                            Slider(
                                value = project.mix.stereoWidth.coerceIn(0f, 1.2f),
                                onValueChange = onUpdateMixStereoWidth,
                                valueRange = 0f..1.2f,
                                modifier = Modifier.testTag("mix_stereo_width_slider"),
                            )
                            Text("Master Loudness Target: ${"%.1f".format(project.mastering.targetLufs)} LUFS", style = MaterialTheme.typography.labelMedium)
                            Slider(value = project.mastering.targetLufs, onValueChange = onUpdateMasteringLufs, valueRange = -18f..-7f)

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text("WAV / FLAC Depth:", style = MaterialTheme.typography.labelMedium)
                                listOf(16, 24).forEach { bits ->
                                    FilterChip(
                                        selected = uiState.exportBitDepth == bits,
                                        onClick = { onSetExportBitDepth(bits) },
                                        label = { Text("$bits-bit") },
                                        modifier = Modifier.testTag("export_depth_${bits}"),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = onExportMidi,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_midi_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Export .MID")
                                }
                                Button(
                                    onClick = { onExportWav(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_wav_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Loop WAV")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onExportArrangementWav(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_arrangement_wav_button"),
                                ) {
                                    Text("Full Arrange WAV")
                                }
                                OutlinedButton(
                                    onClick = { onExportTrackStems(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_stems_button"),
                                ) {
                                    Text("Export Stems")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(
                                    onClick = { onExportFlac(uiState.exportBitDepth) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_flac_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Lossless FLAC")
                                }
                                Button(
                                    onClick = onExportCompressedAudio,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_compressed_button"),
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Compressed M4A")
                                }
                            }
                            OutlinedButton(
                                onClick = { onExportStemsZip(uiState.exportBitDepth) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("export_stems_zip_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pack Stems + MIDI (.ZIP)")
                            }
                            if (uiState.lastStemExports.isNotEmpty()) {
                                Text(
                                    "Stems exported: ${uiState.lastStemExports.size} files (${uiState.lastStemExports.joinToString { it.fileName }})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            uiState.lastExport?.let { exp ->
                                Text(
                                    "Saved ${exp.format}: ${exp.fileName} (${exp.sizeBytes} B)\nSHA-256: ${exp.sha256.take(24)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }

                // AI Music Script preview
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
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
                                Text("Structured Music Script", style = MaterialTheme.typography.titleMedium)
                                OutlinedButton(onClick = {
                                    val share = Intent.createChooser(onShareScript(), "Share Music Script")
                                    context.startActivity(share)
                                }) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share TXT")
                                }
                            }
                            Text(
                                text = uiState.scriptBundle.structuredScript,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            WorkspaceTab.PRESETS -> {
                item {
                    SoundPresetManagerSection(
                        project = project,
                        soundPresets = soundPresets,
                        favoriteIds = favoriteSoundPresetIds,
                        onSavePreset = onSaveSoundPreset,
                        onLoadPreset = onLoadSoundPreset,
                        onDuplicatePreset = onDuplicateSoundPreset,
                        onDeletePreset = onDeleteSoundPreset,
                        onToggleFavorite = onToggleSoundPresetFavorite,
                        onAuditionChord = onAuditionChord,
                        onImportJson = onImportSoundPresetsJson,
                        onExportAllJson = onExportAllSoundPresetsJson,
                        onExportSingleJson = onExportSingleSoundPresetJson,
                        onSharePresetIntent = onShareSoundPresetIntent,
                        onShareAllIntent = onShareAllSoundPresetsIntent,
                        onNotify = onNotify,
                    )
                }
            }

            WorkspaceTab.SAMPLES -> {
                item {
                    SampleSlicerCard(
                        samples = samples,
                        slicedAudioName = uiState.slicedAudioName,
                        audioSlices = uiState.audioSlices,
                        waveformPeaks = uiState.slicedWaveformPeaks,
                        isSlicing = uiState.isSlicingAudio,
                        onSliceSample = onSliceSample,
                        onSliceDemoBreak = onSliceDemoBreak,
                        onAuditionSlice = onAuditionSlice,
                        onAssignSliceToPad = onAssignSliceToPad,
                        onAutoMapSlices = onAutoMapSlices,
                    )
                }
                item {
                    MicSampleRecorderCard(
                        isRecording = micIsRecording,
                        inputLevel = micInputLevel,
                        recordedMs = micRecordedMs,
                        onStartRecording = onStartMicRecording,
                        onStopRecording = onStopMicRecording,
                        onAuditionVoice = onAuditionDrum,
                    )
                }
                item {
                    SampleLibrarySection(
                        samples = samples,
                        onImportSampleUri = onImportSampleUri,
                        onUpdateSample = onUpdateSample,
                        onDeleteSample = onDeleteSample,
                        onError = onShowError,
                        freesoundKeyConfigured = uiState.freesoundKeyConfigured,
                        freesoundResults = uiState.freesoundResults,
                        freesoundSearching = uiState.freesoundSearching,
                        freesoundStatus = uiState.freesoundStatus,
                        sampleCacheSizeBytes = uiState.sampleCacheSizeBytes,
                        onSaveFreesoundKey = onSaveFreesoundKey,
                        onSearchFreesound = onSearchFreesound,
                        onCacheFreesoundSample = onCacheFreesoundSample,
                        onClearSampleCache = onClearSampleCache,
                        onAssignSampleToVoice = onAssignSampleToVoice,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
            }

            if (isSplitPane) {
                Column(
                    modifier = Modifier
                        .weight(0.38f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(top = 14.dp, end = 16.dp, bottom = 76.dp)
                        .testTag("studio_split_companion_pane"),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = StudioStrings.companionPaneTitle(appLang),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(
                                    if (appLang == AppLanguage.FR) "Console & EQ" else "Console & EQ",
                                    if (appLang == AppLanguage.FR) "Spectre & Master" else "Meters & Master",
                                    if (appLang == AppLanguage.FR) "Arrange IA" else "AI Arrange",
                                ).forEachIndexed { idx, label ->
                                    FilterChip(
                                        selected = companionTabIdx == idx,
                                        onClick = { companionTabIdx = idx },
                                        label = { Text(label) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("companion_pane_tab_$idx"),
                                    )
                                }
                            }
                        }
                    }

                    when (companionTabIdx) {
                        0 -> {
                            MixConsoleSection(
                                tracks = project.tracks,
                                trackPeakLevels = trackPeakLevels,
                                masterGain = project.masterGain,
                                masterPeak = peakLevel,
                                isClipping = isClipping,
                                onVolumeChange = onUpdateTrackVolume,
                                onToggleMute = onToggleTrackMute,
                                onToggleSolo = onToggleTrackSolo,
                                onToggleLock = onToggleTrackLock,
                                onMasterGainChange = onSetMasterGain,
                                onPanChange = onUpdateTrackPan,
                                onEqChange = onUpdateTrackEq,
                            )
                        }
                        1 -> {
                            LiveSpectrumAndStereoMeterCard(
                                bands = spectrumBands,
                                stereoCorrelation = stereoCorrelation,
                                lufsEstimate = lufsEstimate,
                            )
                            if (!compactStudioMode) {
                                MasterCompressorLimiterCard(
                                    mix = project.mix,
                                    compGainReductionDb = compGainReductionDb,
                                    onUpdateCompressor = onUpdateMixCompressor,
                                )
                            }
                            MasterEqVisualCard(
                                mix = project.mix,
                                onUpdateMasterEq = onUpdateMasterEq,
                            )
                        }
                        else -> {
                            ArrangeurTimelineSection(
                                project = project,
                                isPlaying = isPlaying,
                                playheadSample = playheadSample,
                                playheadBar = playheadBar,
                                crashRecoveryNotice = uiState.crashRecoveryNotice,
                                onDismissCrashRecovery = vm::dismissCrashRecoveryNotice,
                                onStartArrangementFromBar = vm::startArrangementFromBar,
                                onStopPlayback = { if (isPlaying) onTogglePlay() },
                                onSeekToBar = vm::seekArrangementToBar,
                                onSetLoopZone = vm::setArrangeLoopZone,
                                onSetTrackMute = { trackId, muted ->
                                    vm.executeArrangeCommand(ArrangeCommand.SetTrackState(trackId = trackId, muted = muted))
                                },
                                onSetTrackSolo = { trackId, solo ->
                                    vm.executeArrangeCommand(ArrangeCommand.SetTrackState(trackId = trackId, solo = solo))
                                },
                                audioBpmWarningMessage = uiState.audioBpmWarningMessage,
                                onDismissAudioBpmWarning = vm::dismissAudioBpmWarning,
                                onExecuteCommand = vm::executeArrangeCommand,
                                onOpenBlockInStudio = handleOpenBlockInStudio,
                                onPlacePatternSlot = { slot, trackId, bar ->
                                    vm.addLibraryPatternToArrangeur(slot, trackId, bar)
                                },
                                onPlaceTrackLoop = { trackType, trackId, bar ->
                                    vm.addLibraryTrackLoopToArrangeur(trackType, trackId, bar)
                                },
                                onPlaceAudioClip = vm::addLibraryAudioClipToArrangeur,
                                onImportWavMp3Midi = launchArrangeMediaImport,
                            )
                            ArrangementEditorSection(
                                sections = project.arrangement,
                                availableTrackTypes = project.tracks.map { it.type }.distinct(),
                                onAddSection = onAddArrangementSection,
                                onDuplicateSection = onDuplicateArrangementSection,
                                onDeleteSection = onDeleteArrangementSection,
                                onMoveSection = onMoveArrangementSection,
                                onUpdateBars = onUpdateArrangementSectionBars,
                                onUpdateEnergy = onUpdateArrangementSectionEnergy,
                                onToggleTrack = onToggleArrangementSectionTrack,
                                onToggleFilterSweep = onToggleSectionFilterSweep,
                                onGenerateAiSection = onGenerateAiSection,
                                onGenerateFullSongArc = onGenerateFullSongArc,
                                onGenerateAiTransitions = onGenerateAiTransitions,
                                onRenameSection = vm::renameArrangementSection,
                                onDoubleSection = vm::doubleArrangementSection,
                                onInsertBarsAt = vm::insertArrangementBars,
                            )
                        }
                    }
                }
            }
        }
    }
}
