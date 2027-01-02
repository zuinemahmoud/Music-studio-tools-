package com.example.domain.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.model.ArpMode
import com.example.domain.model.ArrangementSection
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.FilterType
import com.example.domain.model.ModSource
import com.example.domain.model.ModTarget
import com.example.domain.model.MusicProject
import com.example.domain.model.NoteEvent
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.TrackModel
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * V2.1 True Stereo PCM 16-bit DSP Synthesizer & 16/32/64-Step Sequencer.
 *
 * Real DSP execution for every exposed UI control:
 * - True interleaved Stereo output (CHANNEL_OUT_STEREO) with equal-power pan law (L=cos, R=sin)
 * - Micro-timing offset (-25..+25 ms) shifted in exact sample frames
 * - Velocity, Probability (0..100%), Ratchet (1..4), Flam, and Accent
 * - Real Pattern Chain execution (A -> B -> C -> D with configurable repeats per slot)
 * - Arrangement Playback mode (respects activeTracks & section energy)
 * - Loop region support (loopStartStep..loopEndStep)
 * - Master Gain + live Peak & Clipping telemetry
 */
class DspAudioEngine {
    companion object {
        const val SAMPLE_RATE = 22050
        private const val TAG = "DspAudioEngine"
        private val SIDECHAIN_TARGET_TYPES = setOf(
            TrackType.SUB_BASS,
            TrackType.MAIN_BASS,
            TrackType.CHORDS,
            TrackType.ATMOSPHERIC_PADS,
            TrackType.MAIN_MELODY,
            TrackType.ARPEGGIATOR,
        )

        fun equalPowerGains(pan: Float): Pair<Float, Float> {
            val angle = ((pan.coerceIn(-1f, 1f) + 1f) * 0.5f) * (PI / 2.0)
            return cos(angle).toFloat() to sin(angle).toFloat()
        }

        fun linearReductionToDb(reductionFraction: Float): Float {
            val gain = (1f - reductionFraction.coerceIn(0f, 0.99f)).coerceAtLeast(0.01f)
            return (20.0 * log10(gain.toDouble())).toFloat()
        }

        data class AssignedDrumSample(
            val pcmMono: ShortArray,
            val sampleRate: Int = SAMPLE_RATE,
        )

        private val customVoiceSamples = java.util.concurrent.ConcurrentHashMap<DrumVoice, AssignedDrumSample>()

        fun assignSampleToVoice(voice: DrumVoice, pcm: ShortArray, sampleRate: Int = SAMPLE_RATE) {
            customVoiceSamples[voice] = AssignedDrumSample(
                pcmMono = pcm,
                sampleRate = sampleRate.coerceIn(8000, 192000),
            )
        }

        fun clearSampleForVoice(voice: DrumVoice) {
            customVoiceSamples.remove(voice)
        }

        fun getAssignedSample(voice: DrumVoice): ShortArray? = customVoiceSamples[voice]?.pcmMono

        fun getAssignedSampleEntry(voice: DrumVoice): AssignedDrumSample? = customVoiceSamples[voice]

        fun isSampleAssigned(voice: DrumVoice): Boolean = customVoiceSamples.containsKey(voice)

        data class RegisteredLoop(
            val left: ShortArray,
            val right: ShortArray,
            val sampleRate: Int = SAMPLE_RATE,
        )

        private val registeredLoops = java.util.concurrent.ConcurrentHashMap<String, RegisteredLoop>()

        fun registerAudioLoop(id: String, left: ShortArray, right: ShortArray, sampleRate: Int = SAMPLE_RATE) {
            registeredLoops[id] = RegisteredLoop(left, right, sampleRate)
        }

        fun unregisterAudioLoop(id: String) {
            registeredLoops.remove(id)
        }

        fun getRegisteredLoopEntry(id: String): RegisteredLoop? = registeredLoops[id]

        fun clearAudioLoops() {
            registeredLoops.clear()
        }

        fun apply3BandEq(sample: Float, lowDb: Float, midDb: Float, highDb: Float): Float {
            if (abs(lowDb) < 0.1f && abs(midDb) < 0.1f && abs(highDb) < 0.1f) return sample
            val gLow = 10.0.pow(lowDb / 20.0).toFloat()
            val gMid = 10.0.pow(midDb / 20.0).toFloat()
            val gHigh = 10.0.pow(highDb / 20.0).toFloat()
            val totalScale = (gLow * 0.33f + gMid * 0.44f + gHigh * 0.23f)
            return sample * totalScale
        }

        fun delayDivisionToBeats(division: String): Double = when (division.trim().uppercase()) {
            "1/4" -> 1.0
            "1/8" -> 0.5
            "1/8D" -> 0.75
            "1/16" -> 0.25
            else -> 0.75
        }

        fun delayDivisionToMs(bpm: Int, division: String): Int {
            val beatMs = 60_000.0 / bpm.coerceIn(60, 200)
            return (beatMs * delayDivisionToBeats(division)).toInt().coerceIn(40, 1400)
        }
    }

    /**
     * Stateful 3-band Linkwitz-style 1st-order crossover EQ (~260 Hz low split, ~3200 Hz high split)
     * so boosting bass, mid, or treble modifies real frequency bands independently.
     */
    class ThreeBandEqFilter(sampleRate: Int = SAMPLE_RATE) {
        private val lowAlpha = (1.0 - exp(-2.0 * PI * 260.0 / sampleRate)).toFloat()
        private val highAlpha = (1.0 - exp(-2.0 * PI * 3200.0 / sampleRate)).toFloat()
        private var lowState = 0f
        private var highLpState = 0f

        fun reset() {
            lowState = 0f
            highLpState = 0f
        }

        fun process(sample: Float, lowDb: Float, midDb: Float, highDb: Float): Float {
            if (abs(lowDb) < 0.1f && abs(midDb) < 0.1f && abs(highDb) < 0.1f) return sample
            lowState += lowAlpha * (sample - lowState)
            highLpState += highAlpha * (sample - highLpState)
            val lowBand = lowState
            val highBand = sample - highLpState
            val midBand = highLpState - lowState

            val gLow = 10.0.pow(lowDb.coerceIn(-12f, 12f) / 20.0).toFloat()
            val gMid = 10.0.pow(midDb.coerceIn(-12f, 12f) / 20.0).toFloat()
            val gHigh = 10.0.pow(highDb.coerceIn(-12f, 12f) / 20.0).toFloat()
            return lowBand * gLow + midBand * gMid + highBand * gHigh
        }
    }

    private val trackEqFiltersL = Array(TrackType.entries.size) { ThreeBandEqFilter(SAMPLE_RATE) }
    private val trackEqFiltersR = Array(TrackType.entries.size) { ThreeBandEqFilter(SAMPLE_RATE) }
    private val masterEqL = ThreeBandEqFilter(SAMPLE_RATE)
    private val masterEqR = ThreeBandEqFilter(SAMPLE_RATE)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null
    private val sessionEpoch = AtomicLong(0L)
    private val dspLock = Any()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentStep = MutableStateFlow(0)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _activeChainSlot = MutableStateFlow(PatternSlot.A)
    val activeChainSlot: StateFlow<PatternSlot> = _activeChainSlot.asStateFlow()

    private val _activeArrangementLabel = MutableStateFlow<String?>(null)
    val activeArrangementLabel: StateFlow<String?> = _activeArrangementLabel.asStateFlow()

    private val _playheadSample = MutableStateFlow(0L)
    val playheadSample: StateFlow<Long> = _playheadSample.asStateFlow()

    private val _playheadBar = MutableStateFlow(0)
    val playheadBar: StateFlow<Int> = _playheadBar.asStateFlow()

    private val compiledArrangementRef = java.util.concurrent.atomic.AtomicReference<CompiledArrangementSnapshot?>(null)
    private val pendingArrangementSeekSample = AtomicLong(-1L)
    private val arrangementScratch = ArrangementRenderScratch(maxFrames = 1024)

    private val _waveform = MutableStateFlow(FloatArray(64) { 0f })
    val waveform: StateFlow<FloatArray> = _waveform.asStateFlow()

    private val _peakLevel = MutableStateFlow(0f)
    val peakLevel: StateFlow<Float> = _peakLevel.asStateFlow()

    private val _isClipping = MutableStateFlow(false)
    val isClipping: StateFlow<Boolean> = _isClipping.asStateFlow()

    // Measured ACTUAL gain reduction applied to targeted tracks (0f = none, 0.9f = -20 dB)
    private val _sidechainGainReduction = MutableStateFlow(0f)
    val sidechainGainReduction: StateFlow<Float> = _sidechainGainReduction.asStateFlow()

    private val _sidechainGainReductionDb = MutableStateFlow(0f)
    val sidechainGainReductionDb: StateFlow<Float> = _sidechainGainReductionDb.asStateFlow()

    private val _trackPeakLevels = MutableStateFlow<Map<String, Float>>(emptyMap())
    val trackPeakLevels: StateFlow<Map<String, Float>> = _trackPeakLevels.asStateFlow()

    // V2.5 Real-time Spectrum Analyzer (24 bands), Stereo Correlation (-1..+1), LUFS Estimate, Compressor GR
    private val _spectrumBands = MutableStateFlow(FloatArray(24))
    val spectrumBands: StateFlow<FloatArray> = _spectrumBands.asStateFlow()

    private val _stereoCorrelation = MutableStateFlow(0.8f)
    val stereoCorrelation: StateFlow<Float> = _stereoCorrelation.asStateFlow()

    private val _lufsEstimate = MutableStateFlow(-18.0f)
    val lufsEstimate: StateFlow<Float> = _lufsEstimate.asStateFlow()

    private val _compGainReductionDb = MutableStateFlow(0f)
    val compGainReductionDb: StateFlow<Float> = _compGainReductionDb.asStateFlow()

    // V2.5 Real-time XY Performance FX Pad controls
    @Volatile var liveXyActive: Boolean = false
    @Volatile var liveFilterCutoffHz: Float = 10000f
    @Volatile var liveFxThrow: Float = 0f

    fun setLiveXyFx(active: Boolean, filterCutoffHz: Float, fxThrow: Float) {
        liveXyActive = active
        liveFilterCutoffHz = filterCutoffHz.coerceIn(180f, 10500f)
        liveFxThrow = fxThrow.coerceIn(0f, 0.72f)
    }

    fun resetLiveXyFx() {
        liveXyActive = false
        liveFilterCutoffHz = 10500f
        liveFxThrow = 0f
    }

    // Guarded by dspLock — single active session ownership prevents races with stop()/restart
    private data class VoiceKey(val trackOrdinal: Int, val midiNote: Int, val startStep: Int)
    private data class VoiceState(
        var phase1: Double = 0.0,
        var phase2: Double = 0.25,
        var fmModPhase1: Double = 0.0,
        var fmModPhase2: Double = 0.125,
        var svfLow: Float = 0f,
        var svfBand: Float = 0f,
        var lastStep: Int = -1,
    )
    private val activeVoiceStates = HashMap<VoiceKey, VoiceState>(32)
    private var lastRenderedStep: Int = -1

    private val reverbDelayL = FloatArray((SAMPLE_RATE * 0.089).toInt())
    private val reverbDelayR = FloatArray((SAMPLE_RATE * 0.127).toInt())
    private val reverbDiffL = FloatArray((SAMPLE_RATE * 0.037).toInt())
    private val reverbDiffR = FloatArray((SAMPLE_RATE * 0.043).toInt())
    private var reverbWriteL = 0
    private var reverbWriteR = 0
    private var reverbDiffWriteL = 0
    private var reverbDiffWriteR = 0
    private var reverbLpL = 0f
    private var reverbLpR = 0f
    private val chorusDelayL = FloatArray((SAMPLE_RATE * 0.032).toInt())
    private val chorusDelayR = FloatArray((SAMPLE_RATE * 0.032).toInt())
    private var chorusWriteIdx = 0
    private var chorusPhase = 0.0
    private val stereoDelayL = FloatArray((SAMPLE_RATE * 1.5).toInt())
    private val stereoDelayR = FloatArray((SAMPLE_RATE * 1.5).toInt())
    private var stereoDelayWriteIdx = 0
    private var sidechainEnvState = 1.0f // 1.0 = no ducking; < 1.0 = ducked

    // V2.4 Extra analog & lo-fi DSP FX state
    private val tapeWobbleBufL = FloatArray((SAMPLE_RATE * 0.04).toInt())
    private val tapeWobbleBufR = FloatArray((SAMPLE_RATE * 0.04).toInt())
    private var tapeWobbleWriteIdx = 0
    private var tapeWobblePhase = 0.0
    private var phaserPhase = 0.0
    private val phaserApL = FloatArray(4)
    private val phaserApR = FloatArray(4)
    private var phaserFbL = 0f
    private var phaserFbR = 0f
    private var bitcrushHoldL = 0f
    private var bitcrushHoldR = 0f
    private var bitcrushCounter = 0

    // V2.5 Master Compressor, Live XY LP Filter & FFT scratch buffers
    private var compEnvState = 0f
    private var liveLpStateL = 0f
    private var liveLpStateR = 0f
    private val fftRe = DoubleArray(128)
    private val fftIm = DoubleArray(128)
    private val smoothedSpectrum = FloatArray(24)

    // Reusable scratch buffers (guarded by dspLock) to eliminate GC pauses in audio loop
    private var scratchLeft = FloatArray(4096)
    private var scratchRight = FloatArray(4096)
    private var scratchRevSendL = FloatArray(4096)
    private var scratchRevSendR = FloatArray(4096)
    private var scratchDelSendL = FloatArray(4096)
    private var scratchDelSendR = FloatArray(4096)
    private var scratchTrackLeft = FloatArray(4096)
    private var scratchTrackRight = FloatArray(4096)
    private var scratchSidechain = FloatArray(4096)
    private var scratchDrumMono = FloatArray(4096)
    private val scratchWaveform = FloatArray(64)

    // Reusable single-slot audition tracking to prevent overlapping AudioTrack crackles
    private var activeAuditionJob: Job? = null

    @Volatile
    var economyMode: Boolean = false

    @Volatile
    var focusDuckGain: Float = 1.0f

    @Volatile
    var metronomeEnabled: Boolean = false

    @Volatile
    var metronomeVolume: Float = 0.75f

    @Volatile
    private var activeProject: MusicProject? = null

    fun updateProject(project: MusicProject) {
        activeProject = project
        compiledArrangementRef.set(
            ArrangementSnapshotCompiler.compile(
                rawProject = project,
                sampleRate = SAMPLE_RATE,
                metronomeOverride = metronomeEnabled,
                metronomeVolume = metronomeVolume,
            )
        )
        if (!_isPlaying.value) {
            _activeChainSlot.value = project.activePatternSlot
            val bar = project.arrangePlayheadBar.coerceIn(0, project.totalBars.coerceAtLeast(1))
            _playheadBar.value = bar
            _playheadSample.value = com.example.domain.model.SongSampleClock.barStartSample(
                barIndex = bar,
                bpm = project.bpm,
                sampleRate = SAMPLE_RATE,
                timeSignatureNumerator = project.timeSignatureNumerator,
            )
        }
    }

    fun seekToBar(bar: Int, project: MusicProject? = activeProject) {
        val p = project ?: return
        val safeBar = bar.coerceIn(0, p.totalBars.coerceAtLeast(1))
        val targetSample = com.example.domain.model.SongSampleClock.barStartSample(
            barIndex = safeBar,
            bpm = p.bpm,
            sampleRate = SAMPLE_RATE,
            timeSignatureNumerator = p.timeSignatureNumerator,
        )
        seekToSample(targetSample, p)
    }

    fun seekToSample(sample: Long, project: MusicProject? = activeProject) {
        val p = project ?: return
        val safeSample = sample.coerceAtLeast(0L)
        pendingArrangementSeekSample.set(safeSample)
        _playheadSample.value = safeSample
        _playheadBar.value = com.example.domain.model.SongSampleClock.sampleToBar(
            sampleIndex = safeSample,
            bpm = p.bpm,
            sampleRate = SAMPLE_RATE,
            timeSignatureNumerator = p.timeSignatureNumerator,
        )
    }

    fun start(project: MusicProject) {
        if (project.arrangePlaybackMode) {
            startArrangement(project, project.arrangePlayheadBar)
            return
        }
        activeProject = project
        if (_isPlaying.value) return
        val myEpoch = sessionEpoch.incrementAndGet()
        synchronized(dspLock) { resetFxBuffersLocked() }
        _isPlaying.value = true
        _activeChainSlot.value = if (project.patternChainEnabled && project.patternChain.isNotEmpty()) {
            project.patternChain.first()
        } else {
            project.activePatternSlot
        }

        playbackJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)

            val audioTrack = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 3)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.onFailure {
                Log.w(TAG, "Stereo AudioTrack unavailable on host; running silent clock", it)
                StudioErrorLogger.warn("DSP Audio", "AudioTrack stéréo indisponible (clock silencieux)", it)
            }.getOrNull()

            runCatching { audioTrack?.play() }
                .onFailure { StudioErrorLogger.warn("DSP Audio", "Erreur au démarrage AudioTrack", it) }

            var step = project.loopStartStep.coerceIn(0, (project.sequencerStepCount - 1).coerceAtLeast(0))
            var chainIndex = 0
            var patternRepeatCounter = 0
            var globalBar = 0
            var writeErrorCount = 0

            try {
                while (isActive && _isPlaying.value) {
                    val p = activeProject ?: break
                    val totalSteps = p.sequencerStepCount.coerceIn(16, 64)
                    val loopStart = p.loopStartStep.coerceIn(0, totalSteps - 1)
                    val loopEnd = p.loopEndStep.coerceIn(loopStart + 1, totalSteps)
                    if (step !in loopStart until loopEnd) step = loopStart
                    _currentStep.value = step

                    val slotForStep = if (p.patternChainEnabled && p.patternChain.isNotEmpty()) {
                        p.patternChain[chainIndex % p.patternChain.size]
                    } else {
                        p.activePatternSlot
                    }
                    _activeChainSlot.value = slotForStep

                    val sectionForStep = if (p.arrangementPlaybackEnabled && p.arrangement.isNotEmpty()) {
                        resolveArrangementSection(p, globalBar)
                    } else null
                    _activeArrangementLabel.value = sectionForStep?.label

                    val stepDurationSec = (60.0 / p.bpm.coerceIn(60, 200)) / 4.0
                    val swingFactor = if (step % 2 == 1) 1.0 + (p.swing * 0.35) else 1.0 - (p.swing * 0.35)
                    val samplesInStep = (SAMPLE_RATE * stepDurationSec * swingFactor).toInt().coerceAtLeast(512)
                    val stereoPcm = renderStepStereoPcm(
                        project = p,
                        step = step,
                        sampleCount = samplesInStep,
                        overrideSlot = slotForStep,
                        sectionOverride = sectionForStep,
                        includeMetronomeClick = true,
                    )

                    if (!economyMode || step % 2 == 0) {
                        val stride = (samplesInStep / 64).coerceAtLeast(1)
                        for (i in 0 until 64) {
                            val frame = (i * stride).coerceAtMost(samplesInStep - 1)
                            val l = stereoPcm[frame * 2] / 32767f
                            val r = stereoPcm[frame * 2 + 1] / 32767f
                            scratchWaveform[i] = (l + r) * 0.5f
                        }
                        _waveform.value = scratchWaveform.copyOf()
                    }

                    if (audioTrack != null) {
                        val written = runCatching { audioTrack.write(stereoPcm, 0, stereoPcm.size) }.getOrDefault(-1)
                        if (written < 0) {
                            writeErrorCount++
                            Log.w(TAG, "AudioTrack write error code=$written")
                            if (writeErrorCount == 1 || writeErrorCount % 8 == 0) {
                                StudioErrorLogger.warn("DSP Audio", "Erreur d'écriture AudioTrack code=$written")
                            }
                            kotlinx.coroutines.delay((stepDurationSec * 1000).toLong().coerceAtLeast(10L))
                        } else {
                            writeErrorCount = 0
                        }
                    } else {
                        kotlinx.coroutines.delay((stepDurationSec * 1000).toLong())
                    }

                    step++
                    if (step % 16 == 0) globalBar++
                    if (step >= loopEnd) {
                        step = loopStart
                        if (p.patternChainEnabled && p.patternChain.isNotEmpty()) {
                            patternRepeatCounter++
                            if (patternRepeatCounter >= p.patternChainRepeats.coerceIn(1, 8)) {
                                patternRepeatCounter = 0
                                chainIndex = (chainIndex + 1) % p.patternChain.size
                            }
                        }
                    }
                }
            } finally {
                runCatching { audioTrack?.stop() }
                runCatching { audioTrack?.release() }
                // Only clear shared FX state if this coroutine still owns the active session epoch
                if (myEpoch == sessionEpoch.get()) {
                    _isPlaying.value = false
                    _currentStep.value = 0
                    _peakLevel.value = 0f
                    _isClipping.value = false
                    _sidechainGainReduction.value = 0f
                    _sidechainGainReductionDb.value = 0f
                    _trackPeakLevels.value = emptyMap()
                    _activeArrangementLabel.value = null
                    _waveform.value = FloatArray(64) { 0f }
                    _spectrumBands.value = FloatArray(24)
                    _compGainReductionDb.value = 0f
                    _stereoCorrelation.value = 0.8f
                    _lufsEstimate.value = -60f
                    synchronized(dspLock) { resetFxBuffersLocked() }
                }
            }
        }
    }

    /**
     * Plays the entire Arrangeur song timeline with sample-accurate bar/step timing,
     * zero coroutine delay() note scheduling, and lock-free zero-alloc buffer rendering.
     */
    fun startArrangement(project: MusicProject, startBar: Int = project.arrangePlayheadBar) {
        activeProject = project
        if (_isPlaying.value) stop()
        val initialSnap = ArrangementSnapshotCompiler.compile(
            rawProject = project,
            sampleRate = SAMPLE_RATE,
            metronomeOverride = metronomeEnabled,
            metronomeVolume = metronomeVolume,
        )
        compiledArrangementRef.set(initialSnap)
        arrangementScratch.reset()
        pendingArrangementSeekSample.set(-1L)

        val safeStartBar = startBar.coerceIn(0, initialSnap.totalBars.coerceAtLeast(1))
        var cursorSample = com.example.domain.model.SongSampleClock.barStartSample(
            barIndex = safeStartBar,
            bpm = initialSnap.bpm,
            sampleRate = SAMPLE_RATE,
            timeSignatureNumerator = initialSnap.timeSignatureNumerator,
        )
        _playheadSample.value = cursorSample
        _playheadBar.value = safeStartBar

        val myEpoch = sessionEpoch.incrementAndGet()
        _isPlaying.value = true

        playbackJob = scope.launch {
            val frameChunk = 512
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(frameChunk * 4)

            val audioTrack = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 3)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.onFailure {
                Log.w(TAG, "Stereo AudioTrack unavailable on host; arrangement clock running headless", it)
            }.getOrNull()

            runCatching { audioTrack?.play() }

            val stereoOut = arrangementScratch.stereoOut
            val pcmOut = arrangementScratch.pcmOut
            var uiTickCounter = 0

            try {
                while (isActive && _isPlaying.value) {
                    val seekReq = pendingArrangementSeekSample.getAndSet(-1L)
                    if (seekReq >= 0L) {
                        cursorSample = seekReq
                        arrangementScratch.reset()
                    }
                    val snap = compiledArrangementRef.get() ?: initialSnap
                    val nextSample = ArrangementPlaybackEngine.renderWindowLockFree(
                        rawStartSample = cursorSample,
                        frameCount = frameChunk,
                        snap = snap,
                        scratch = arrangementScratch,
                    )
                    for (sIdx in 0 until frameChunk * 2) {
                        pcmOut[sIdx] = (stereoOut[sIdx].coerceIn(-1f, 1f) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
                    }

                    cursorSample = nextSample
                    if ((uiTickCounter++ and 1) == 0) {
                        _playheadSample.value = cursorSample
                        val curBar = com.example.domain.model.SongSampleClock.sampleToBar(
                            sampleIndex = cursorSample,
                            bpm = snap.bpm,
                            sampleRate = SAMPLE_RATE,
                            timeSignatureNumerator = snap.timeSignatureNumerator,
                        )
                        _playheadBar.value = curBar
                        _currentStep.value = com.example.domain.model.SongSampleClock.sampleToGlobalStep(
                            sampleIndex = cursorSample,
                            bpm = snap.bpm,
                            sampleRate = SAMPLE_RATE,
                        ).toInt() % snap.stepsPerBar.coerceAtLeast(1)
                    }

                    if (audioTrack != null) {
                        val written = runCatching { audioTrack.write(pcmOut, 0, frameChunk * 2) }.getOrDefault(-1)
                        if (written < 0) {
                            kotlinx.coroutines.delay((frameChunk * 1000L) / SAMPLE_RATE)
                        }
                    } else {
                        kotlinx.coroutines.delay((frameChunk * 1000L) / SAMPLE_RATE)
                    }
                }
            } finally {
                runCatching { audioTrack?.stop() }
                runCatching { audioTrack?.release() }
                if (myEpoch == sessionEpoch.get()) {
                    _isPlaying.value = false
                    _peakLevel.value = 0f
                    _isClipping.value = false
                    _activeArrangementLabel.value = null
                    _waveform.value = FloatArray(64) { 0f }
                }
            }
        }
    }

    private fun resetFxBuffersLocked() {
        activeVoiceStates.clear()
        lastRenderedStep = -1
        reverbDelayL.fill(0f)
        reverbDelayR.fill(0f)
        reverbDiffL.fill(0f)
        reverbDiffR.fill(0f)
        reverbWriteL = 0
        reverbWriteR = 0
        reverbDiffWriteL = 0
        reverbDiffWriteR = 0
        reverbLpL = 0f
        reverbLpR = 0f
        chorusDelayL.fill(0f)
        chorusDelayR.fill(0f)
        chorusWriteIdx = 0
        chorusPhase = 0.0
        stereoDelayL.fill(0f)
        stereoDelayR.fill(0f)
        stereoDelayWriteIdx = 0
        sidechainEnvState = 1.0f
        tapeWobbleBufL.fill(0f)
        tapeWobbleBufR.fill(0f)
        tapeWobbleWriteIdx = 0
        tapeWobblePhase = 0.0
        phaserPhase = 0.0
        phaserApL.fill(0f)
        phaserApR.fill(0f)
        phaserFbL = 0f
        phaserFbR = 0f
        bitcrushHoldL = 0f
        bitcrushHoldR = 0f
        bitcrushCounter = 0
        compEnvState = 0f
        liveLpStateL = 0f
        liveLpStateR = 0f
        smoothedSpectrum.fill(0f)
        trackEqFiltersL.forEach { it.reset() }
        trackEqFiltersR.forEach { it.reset() }
        masterEqL.reset()
        masterEqR.reset()
    }

    fun resetFxBuffers() {
        synchronized(dspLock) { resetFxBuffersLocked() }
    }

    private fun resolveArrangementSection(project: MusicProject, bar: Int): ArrangementSection {
        val totalBars = project.arrangement.sumOf { it.bars }.coerceAtLeast(1)
        val wrappedBar = bar % totalBars
        var acc = 0
        for (sec in project.arrangement) {
            if (wrappedBar < acc + sec.bars) return sec
            acc += sec.bars
        }
        return project.arrangement.last()
    }

    fun stop() {
        sessionEpoch.incrementAndGet()
        _isPlaying.value = false
        focusDuckGain = 1.0f
        playbackJob?.cancel()
        playbackJob = null
        _currentStep.value = 0
        _peakLevel.value = 0f
        _isClipping.value = false
        _sidechainGainReduction.value = 0f
        _sidechainGainReductionDb.value = 0f
        _trackPeakLevels.value = emptyMap()
        _activeArrangementLabel.value = null
        _waveform.value = FloatArray(64) { 0f }
        synchronized(dspLock) { resetFxBuffersLocked() }
    }

    fun auditionNote(midiNote: Int, waveform: OscillatorWaveform, durationMs: Int = 280, volume: Float = 0.50f) {
        activeAuditionJob?.cancel()
        activeAuditionJob = scope.launch {
            val count = (SAMPLE_RATE * (durationMs / 1000.0)).toInt().coerceAtLeast(256)
            val freq = MusicTheory.midiToFrequency(midiNote)
            val dt = freq / SAMPLE_RATE
            val pcm = ShortArray(count * 2)
            var phase = 0.0
            var lp = 0.0
            val lpAlpha = 0.36
            val attackSamples = (SAMPLE_RATE * 0.008).toInt().coerceAtLeast(16)
            val releaseSamples = (SAMPLE_RATE * 0.045).toInt().coerceAtLeast(32)
            for (i in 0 until count) {
                phase += dt
                val raw = sampleOsc(waveform, phase, dt)
                lp += lpAlpha * (raw - lp)
                val attack = (i.toDouble() / attackSamples).coerceIn(0.0, 1.0)
                val decay = exp(-3.0 * i.toDouble() / count)
                val tailFade = ((count - 1 - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                val env = attack * decay * tailFade
                val s = (tanh(lp * env * volume * 1.1) * 26000.0).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i * 2] = s
                pcm[i * 2 + 1] = s
            }
            playOneShotStereo(pcm, durationMs)
        }
    }

    fun auditionChord(
        midiNotes: List<Int>,
        waveform: OscillatorWaveform = OscillatorWaveform.SAW,
        durationMs: Int = 550,
        volume: Float = 0.44f,
    ) {
        if (midiNotes.isEmpty()) return
        activeAuditionJob?.cancel()
        activeAuditionJob = scope.launch {
            val count = (SAMPLE_RATE * (durationMs / 1000.0)).toInt().coerceAtLeast(512)
            val notes = midiNotes.take(6)
            val dts = DoubleArray(notes.size) { MusicTheory.midiToFrequency(notes[it]) / SAMPLE_RATE }
            val phases = DoubleArray(notes.size) { idx -> idx * 0.13 }
            val pcm = ShortArray(count * 2)
            var lpL = 0.0
            var lpR = 0.0
            val lpAlpha = 0.30
            val attackSamples = (SAMPLE_RATE * 0.018).toInt().coerceAtLeast(32)
            val releaseSamples = (SAMPLE_RATE * 0.12).toInt().coerceAtLeast(64)
            val norm = 1.0 / notes.size.coerceAtLeast(1)
            for (i in 0 until count) {
                var sumL = 0.0
                var sumR = 0.0
                for (nIdx in notes.indices) {
                    phases[nIdx] += dts[nIdx]
                    val s = sampleOsc(waveform, phases[nIdx], dts[nIdx])
                    val spread = if (notes.size > 1) (nIdx.toDouble() / (notes.size - 1)) * 0.7 + 0.15 else 0.5
                    sumL += s * (1.0 - spread * 0.5)
                    sumR += s * (0.5 + spread * 0.5)
                }
                lpL += lpAlpha * (sumL * norm - lpL)
                lpR += lpAlpha * (sumR * norm - lpR)
                val attack = (i.toDouble() / attackSamples).coerceIn(0.0, 1.0)
                val decay = exp(-1.6 * i.toDouble() / count)
                val tail = ((count - 1 - i).toDouble() / releaseSamples).coerceIn(0.0, 1.0)
                val env = attack * decay * tail
                pcm[i * 2] = (tanh(lpL * env * volume * 1.4) * 26500.0).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i * 2 + 1] = (tanh(lpR * env * volume * 1.4) * 26500.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playOneShotStereo(pcm, durationMs)
        }
    }

    fun auditionDrum(voice: DrumVoice, gain: Float = 0.85f, pan: Float = 0f) {
        activeAuditionJob?.cancel()
        activeAuditionJob = scope.launch {
            val count = (SAMPLE_RATE * 0.26).toInt()
            val left = FloatArray(count)
            val right = FloatArray(count)
            val (lg, rg) = equalPowerGains(pan)
            synchronized(dspLock) {
                addDrumVoiceStereo(left, right, voice, gain * 0.62f, lg, rg, Random(voice.midiNote), 0, count)
            }
            val pcm = ShortArray(count * 2)
            val fadeOut = (SAMPLE_RATE * 0.015).toInt().coerceAtLeast(16)
            for (i in 0 until count) {
                val tail = ((count - 1 - i).toFloat() / fadeOut).coerceIn(0f, 1f)
                pcm[i * 2] = (tanh((left[i] * tail).toDouble()) * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i * 2 + 1] = (tanh((right[i] * tail).toDouble()) * 27000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playOneShotStereo(pcm, 260)
        }
    }

    fun auditionPcmMono(pcmMono: ShortArray, sampleRate: Int = SAMPLE_RATE, gain: Float = 0.85f) {
        if (pcmMono.isEmpty()) return
        activeAuditionJob?.cancel()
        activeAuditionJob = scope.launch {
            val ratio = sampleRate.coerceIn(8000, 192000).toDouble() / SAMPLE_RATE.toDouble()
            val outFrames = ((pcmMono.size / ratio).toInt()).coerceIn(256, SAMPLE_RATE * 4)
            val stereo = ShortArray(outFrames * 2)
            for (i in 0 until outFrames) {
                val srcPos = i * ratio
                val i0 = srcPos.toInt().coerceIn(0, pcmMono.lastIndex)
                val i1 = (i0 + 1).coerceIn(0, pcmMono.lastIndex)
                val frac = (srcPos - i0).toFloat()
                val raw = pcmMono[i0] + (pcmMono[i1] - pcmMono[i0]) * frac
                val s = (raw * gain).toInt().coerceIn(-32767, 32767).toShort()
                stereo[i * 2] = s
                stereo[i * 2 + 1] = s
            }
            val durationMs = ((outFrames * 1000L) / SAMPLE_RATE).toInt().coerceIn(80, 4000)
            playOneShotStereo(stereo, durationMs)
        }
    }

    private suspend fun playOneShotStereo(stereoPcm: ShortArray, durationMs: Int) {
        val frames = (stereoPcm.size / 2).coerceAtLeast(1)
        val wave = FloatArray(64) { idx ->
            val f = (idx * frames / 64).coerceAtMost(frames - 1)
            (stereoPcm[f * 2] + stereoPcm[f * 2 + 1]) / 65534f
        }
        _waveform.value = wave
        var track: AudioTrack? = null
        try {
            track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(stereoPcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
            }.onFailure {
                Log.w(TAG, "Stereo one-shot skipped on headless device", it)
            }.getOrNull()

            if (track != null) {
                runCatching {
                    track.write(stereoPcm, 0, stereoPcm.size)
                    track.play()
                }.onFailure {
                    StudioErrorLogger.warn("DSP OneShot", "Erreur lecture note/drum", it)
                }
                kotlinx.coroutines.delay(durationMs.toLong() + 40L)
            }
        } finally {
            if (track != null) {
                withContext(NonCancellable) {
                    runCatching { track.pause() }
                    runCatching { track.flush() }
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }
        }
    }

    /**
     * Backwards-compatible mono downmix helper.
     */
    fun renderStepPcm(project: MusicProject, step: Int, sampleCount: Int): ShortArray {
        val stereo = renderStepStereoPcm(project, step, sampleCount)
        return ShortArray(sampleCount) { i ->
            ((stereo[i * 2].toInt() + stereo[i * 2 + 1].toInt()) / 2).toShort()
        }
    }

    /**
     * Renders true interleaved 16-bit Stereo PCM (`[L0, R0, L1, R1, ...]`).
     * Deterministically applies: Pattern Bank slot, Velocity, Probability, Ratchet, Flam, Accent,
     * Micro-timing sample shift, Equal-power Stereo Pan, SVF Filter, ADSR, LFO, Master Gain, and Clipping telemetry.
     */
    fun renderStepStereoPcm(
        project: MusicProject,
        step: Int,
        sampleCount: Int,
        overrideSlot: PatternSlot? = null,
        sectionOverride: ArrangementSection? = null,
        includeMetronomeClick: Boolean = false,
    ): ShortArray {
        val floats = renderStepStereoFloats(project, step, sampleCount, overrideSlot, sectionOverride, includeMetronomeClick)
        return ShortArray(floats.size) { i ->
            (floats[i].coerceIn(-1f, 1f) * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    /**
     * Renders normalized interleaved stereo float samples (`[-1f..1f]`), allowing genuine
     * 16-bit AND 24-bit PCM export without intermediate 16-bit truncation.
     */
    fun renderStepStereoFloats(
        project: MusicProject,
        step: Int,
        sampleCount: Int,
        overrideSlot: PatternSlot? = null,
        sectionOverride: ArrangementSection? = null,
        includeMetronomeClick: Boolean = false,
    ): FloatArray = synchronized(dspLock) {
        if (sampleCount <= 0) return@synchronized FloatArray(0)
        if (scratchLeft.size < sampleCount) {
            scratchLeft = FloatArray(sampleCount)
            scratchRight = FloatArray(sampleCount)
            scratchTrackLeft = FloatArray(sampleCount)
            scratchTrackRight = FloatArray(sampleCount)
            scratchSidechain = FloatArray(sampleCount)
            scratchRevSendL = FloatArray(sampleCount)
            scratchRevSendR = FloatArray(sampleCount)
            scratchDelSendL = FloatArray(sampleCount)
            scratchDelSendR = FloatArray(sampleCount)
        }
        val left = scratchLeft
        val right = scratchRight
        left.fill(0f, 0, sampleCount)
        right.fill(0f, 0, sampleCount)
        scratchRevSendL.fill(0f, 0, sampleCount)
        scratchRevSendR.fill(0f, 0, sampleCount)
        scratchDelSendL.fill(0f, 0, sampleCount)
        scratchDelSendR.fill(0f, 0, sampleCount)

        // Purge stale voice states if playback jumped backwards/discontinuously
        val melodicLoopLenCheck = project.sequencerStepCount.coerceIn(16, 64)
        val curMelodicStep = step % melodicLoopLenCheck
        if (lastRenderedStep >= 0 && curMelodicStep != (lastRenderedStep + 1) % melodicLoopLenCheck && curMelodicStep != lastRenderedStep) {
            activeVoiceStates.clear()
        }
        lastRenderedStep = curMelodicStep

        val hasSolo = project.tracks.any { it.solo }
        val rng = Random(step * 997 + project.randomSeed.toInt())
        val targetSlot = overrideSlot ?: project.activePatternSlot
        val activeBank = project.patternBanks.firstOrNull { it.slot == targetSlot }
        val melodicLoopLen = project.sequencerStepCount.coerceIn(16, 64)
        val melodicStep = step % melodicLoopLen
        val sectionEnergy = sectionOverride?.energy ?: 1.0f

        // Pre-compute drum rows & kick trigger with Mute, Solo, Arrangement, AND Probability checks
        val drumTrack = project.tracks.firstOrNull { it.type == TrackType.DRUMS }
        val drumTrackAudible = drumTrack != null &&
            !drumTrack.muted &&
            (!hasSolo || drumTrack.solo) &&
            drumTrack.volume > 0.01f &&
            (sectionOverride == null || TrackType.DRUMS in sectionOverride.activeTracks)
        val drumRows = if (drumTrackAudible) (activeBank?.rows ?: drumTrack.drumRows) else emptyList()
        val drumRowHasSolo = drumRows.any { it.solo }

        // Roll deterministic probability ONCE per row so drum trigger & sidechain agree 100%
        val rowFireFlags = BooleanArray(drumRows.size)
        var kickTriggered = false
        for (idx in drumRows.indices) {
            val row = drumRows[idx]
            if (row.muted || (drumRowHasSolo && !row.solo)) continue
            val len = row.steps.size.coerceAtLeast(1)
            val detail: DrumStepDetail = row.detailAt(step % len)
            if (!detail.active) continue
            val passesProb = detail.probability >= 100 || rng.nextInt(100) < detail.probability
            rowFireFlags[idx] = passesProb
            if (passesProb && row.voice == DrumVoice.KICK) {
                kickTriggered = true
            }
        }

        // Build continuous Attack/Release sidechain gain curve (prevents clicks/jumps across steps)
        val scDepth = project.mix.sidechainAmount.coerceIn(0f, 0.9f)
        val scCurve = scratchSidechain
        val attackSamples = (SAMPLE_RATE * 0.005).toInt().coerceAtLeast(1) // 5ms smooth attack
        val attackCoeff = exp(-1.0 / (SAMPLE_RATE * 0.0025)).toFloat()
        val releaseCoeff = exp(-1.0 / (SAMPLE_RATE * 0.12)).toFloat()
        val duckFloor = (1.0f - scDepth).coerceIn(0.1f, 1.0f)
        var env = sidechainEnvState
        var minCurveGain = 1.0f
        for (i in 0 until sampleCount) {
            val target = if (kickTriggered && scDepth > 0.01f && i < attackSamples * 3) duckFloor else 1.0f
            val coeff = if (target < env) attackCoeff else releaseCoeff
            env = target + (env - target) * coeff
            val clamped = env.coerceIn(0.1f, 1.0f)
            scCurve[i] = clamped
            if (clamped < minCurveGain) minCurveGain = clamped
        }
        sidechainEnvState = env

        var sidechainActuallyApplied = false
        var actualMinGainApplied = 1.0f
        val stepTrackPeaks = HashMap<String, Float>(project.tracks.size)

        for (track in project.tracks) {
            if (track.muted || (hasSolo && !track.solo) || track.volume <= 0.01f) {
                stepTrackPeaks[track.id] = 0f
                continue
            }
            if (sectionOverride != null && track.type !in sectionOverride.activeTracks) {
                stepTrackPeaks[track.id] = 0f
                continue
            }

            val trackVol = track.volume * 0.42f * sectionEnergy
            val (trkLeftGain, trkRightGain) = equalPowerGains(track.pan)

            if (track.type.isPercussive) {
                if (track.type != TrackType.DRUMS) continue
                var drumPeak = 0f
                val trackLeft = scratchTrackLeft
                val trackRight = scratchTrackRight
                trackLeft.fill(0f, 0, sampleCount)
                trackRight.fill(0f, 0, sampleCount)
                for (rIdx in drumRows.indices) {
                    if (!rowFireFlags[rIdx]) continue
                    val row = drumRows[rIdx]
                    val len = row.steps.size.coerceAtLeast(1)
                    val detail: DrumStepDetail = row.detailAt(step % len)
                    val accentBoost = if (detail.accent) 1.24f else 1.0f
                    val gain = (detail.velocity * accentBoost * trackVol).coerceIn(0f, 1.35f)
                    val (stepL, stepR) = equalPowerGains((track.pan + detail.pan).coerceIn(-1f, 1f))
                    val ratchets = detail.ratchet.coerceIn(1, 4)

                    val rawShiftSamples = (detail.microTimingMs.coerceIn(-25, 25) * SAMPLE_RATE) / 1000
                    val startOffset = rawShiftSamples.coerceIn(0, (sampleCount / 2).coerceAtLeast(1))
                    val availLen = (sampleCount - startOffset).coerceAtLeast(128)
                    val phaseTrim = if (rawShiftSamples < 0) (-rawShiftSamples).coerceAtMost(availLen / 3) else 0

                    if (detail.flam) {
                        val flamOffset = (SAMPLE_RATE * 0.018).toInt().coerceAtMost(availLen / 3)
                        addDrumVoiceStereo(trackLeft, trackRight, row.voice, gain * 0.48f, stepL, stepR, rng, startOffset, availLen, phaseTrim)
                        addDrumVoiceStereo(trackLeft, trackRight, row.voice, gain, stepL, stepR, rng, (startOffset + flamOffset).coerceAtMost(sampleCount - 1), (availLen - flamOffset).coerceAtLeast(64), phaseTrim)
                    } else if (ratchets > 1) {
                        val subLen = (availLen / ratchets).coerceAtLeast(128)
                        for (r in 0 until ratchets) {
                            val offset = (startOffset + r * subLen).coerceAtMost(sampleCount - 1)
                            addDrumVoiceStereo(trackLeft, trackRight, row.voice, gain * (0.72f + 0.28f * r / ratchets), stepL, stepR, rng, offset, subLen, phaseTrim)
                        }
                    } else {
                        addDrumVoiceStereo(trackLeft, trackRight, row.voice, gain, stepL, stepR, rng, startOffset, availLen, phaseTrim)
                    }
                }
                val drumRevMul = track.reverbSendAutomation.takeIf { it.isNotEmpty() }?.let { auto ->
                    auto[melodicStep % auto.size].coerceIn(0f, 1.25f)
                } ?: 1.0f
                val drumDelMul = track.delaySendAutomation.takeIf { it.isNotEmpty() }?.let { auto ->
                    auto[melodicStep % auto.size].coerceIn(0f, 1.25f)
                } ?: 1.0f
                val drumEqActive = abs(track.eqLowDb) >= 0.1f || abs(track.eqMidDb) >= 0.1f || abs(track.eqHighDb) >= 0.1f
                val drumEqL = trackEqFiltersL[track.type.ordinal]
                val drumEqR = trackEqFiltersR[track.type.ordinal]
                for (i in 0 until sampleCount) {
                    val dl = if (drumEqActive) drumEqL.process(trackLeft[i], track.eqLowDb, track.eqMidDb, track.eqHighDb) else trackLeft[i]
                    val dr = if (drumEqActive) drumEqR.process(trackRight[i], track.eqLowDb, track.eqMidDb, track.eqHighDb) else trackRight[i]
                    val pk = max(abs(dl), abs(dr))
                    if (pk > drumPeak) drumPeak = pk
                    left[i] += dl
                    right[i] += dr
                    scratchRevSendL[i] += dl * drumRevMul
                    scratchRevSendR[i] += dr * drumRevMul
                    scratchDelSendL[i] += dl * drumDelMul
                    scratchDelSendR[i] += dr * drumDelMul
                }
                stepTrackPeaks[track.id] = (drumPeak * 1.35f).coerceIn(0f, 1f)
            } else {
                val rawActiveNotes = track.notes.filter { n ->
                    val end = n.startStep + n.durationSteps
                    melodicStep in n.startStep until end
                }.take(4)
                val activeNotes = resolveArpNotes(track, rawActiveNotes, melodicStep, rng)
                if (activeNotes.isNotEmpty()) {
                    val volAutoMult = track.volumeAutomation.takeIf { it.isNotEmpty() }?.let { auto ->
                        auto[melodicStep % auto.size].coerceIn(0f, 1.35f)
                    } ?: 1.0f
                    val revSendMult = track.reverbSendAutomation.takeIf { it.isNotEmpty() }?.let { auto ->
                        auto[melodicStep % auto.size].coerceIn(0f, 1.25f)
                    } ?: (track.reverbSend.coerceIn(0f, 1f) * 2.5f).coerceIn(0.25f, 1.25f)
                    val delSendMult = track.delaySendAutomation.takeIf { it.isNotEmpty() }?.let { auto ->
                        auto[melodicStep % auto.size].coerceIn(0f, 1.25f)
                    } ?: (track.delaySend.coerceIn(0f, 1f) * 2.5f).coerceIn(0.2f, 1.25f)
                    val gateFrac = if (track.arp.enabled) track.arp.gate.coerceIn(0.15f, 1.0f) else 1.0f
                    val strumSamplesPerVoice = if (!track.arp.enabled && track.arp.strumMs > 0 && activeNotes.size > 1) {
                        ((track.arp.strumMs.coerceIn(0, 80) / 1000.0) * SAMPLE_RATE).toInt()
                    } else 0

                    val perNoteGain = (trackVol * volAutoMult) / activeNotes.size.toFloat().coerceAtLeast(1f) * when (track.type) {
                        TrackType.SUB_BASS -> 0.95f
                        TrackType.MAIN_BASS -> 0.72f
                        TrackType.ATMOSPHERIC_PADS -> 0.42f
                        else -> 0.58f
                    }
                    val autoMult = track.cutoffAutomation.takeIf { it.isNotEmpty() }?.let { auto ->
                        auto[melodicStep % auto.size].coerceIn(0.2f, 2.2f)
                    } ?: 1.0f
                    val sectionSweepMult = if (sectionOverride?.filterSweep == true) {
                        val progress = (melodicStep % 16) / 15.0
                        (0.45 + progress * 1.15).toFloat()
                    } else {
                        1.0f
                    }
                    val baseCutoffHz = (track.preset.filterCutoffHz * autoMult * sectionSweepMult)
                        .coerceIn(80f, (SAMPLE_RATE * 0.42f)).toDouble()
                    // 2x oversampled SVF coefficient (warm & unconditionally stable across full cutoff range)
                    val baseSvfF = (2.0 * sin(PI * baseCutoffHz / (SAMPLE_RATE * 2.0))).coerceIn(0.008, 0.85).toFloat()
                    val resQ = (1.0f - track.preset.resonance.coerceIn(0f, 0.86f) * 0.84f).coerceIn(0.16f, 1.0f)
                    val filterType = track.preset.filterType
                    val attackSec = (track.preset.attackMs.coerceIn(4, 2000) / 1000.0)
                    val decaySec = (track.preset.decayMs.coerceIn(10, 4000) / 1000.0)
                    val sustainLvl = track.preset.sustain.coerceIn(0.05f, 1.0f).toDouble()
                    val releaseSec = (track.preset.releaseMs.coerceIn(25, 4000) / 1000.0)
                    val stepDurSec = sampleCount.toDouble() / SAMPLE_RATE
                    val detuneRatio = 2.0.pow(track.preset.detuneCents.coerceIn(-100f, 100f) / 1200.0)
                    val unison = track.preset.unisonVoices.coerceIn(1, 2)
                    val lfoRate = track.preset.lfoRateHz.coerceIn(0f, 16f).toDouble()
                    val lfoDepth = track.preset.lfoDepth.coerceIn(0f, 1f).toDouble()
                    val baseWtPos = track.preset.wavetablePos.coerceIn(0f, 1f).toDouble()
                    val baseFmRatio = track.preset.fmRatio.coerceIn(0.25f, 8.0f).toDouble()
                    val baseFmIndex = track.preset.fmIndex.coerceIn(0f, 6.0f).toDouble()
                    val modMatrix = track.preset.modMatrix
                    val hasModMatrix = modMatrix.isNotEmpty()
                    val matrixUsesLfo = hasModMatrix && modMatrix.any { it.source == ModSource.LFO }
                    val effLfoRate = if (lfoRate > 0.05) lfoRate else if (matrixUsesLfo) 1.8 else 0.0

                    val applySidechain = scDepth > 0.01f && minCurveGain < 0.995f && track.type in SIDECHAIN_TARGET_TYPES
                    if (applySidechain) {
                        sidechainActuallyApplied = true
                        actualMinGainApplied = min(actualMinGainApplied, minCurveGain)
                    }
                    val trackLeft = scratchTrackLeft
                    val trackRight = scratchTrackRight
                    trackLeft.fill(0f, 0, sampleCount)
                    trackRight.fill(0f, 0, sampleCount)
                    val eqL = trackEqFiltersL[track.type.ordinal]
                    val eqR = trackEqFiltersR[track.type.ordinal]
                    val revSendActive = track.reverbSendAutomation.isNotEmpty()
                    val delSendActive = track.delaySendAutomation.isNotEmpty()
                    val eqActive = abs(track.eqLowDb) >= 0.1f || abs(track.eqMidDb) >= 0.1f || abs(track.eqHighDb) >= 0.1f
                    for ((nIdx, note) in activeNotes.withIndex()) {
                        val strumOffset = (nIdx * strumSamplesPerVoice).coerceAtMost((sampleCount * 0.6f).toInt())
                        val gateLimit = (sampleCount * gateFrac).toInt().coerceAtLeast(16)
                        val freq = MusicTheory.midiToFrequency(note.midiNote)
                        val noteStepOffset = if (track.arp.enabled) 0 else (melodicStep - note.startStep).coerceAtLeast(0)
                        val noteElapsedStart = noteStepOffset * stepDurSec
                        val totalNoteDur = if (track.arp.enabled) (stepDurSec * gateFrac) else note.durationSteps.coerceAtLeast(1) * stepDurSec
                        val vKey = VoiceKey(track.type.ordinal, note.midiNote, note.startStep)
                        val isContinuation = !track.arp.enabled && noteStepOffset > 0
                        val vState = activeVoiceStates.getOrPut(vKey) { VoiceState() }
                        var svfLow = if (isContinuation) vState.svfLow else 0f
                        var svfBand = if (isContinuation) vState.svfBand else 0f
                        var phase1 = if (isContinuation) vState.phase1 else 0.0
                        var phase2 = if (isContinuation) vState.phase2 else 0.25
                        var fmModPhase1 = if (isContinuation) vState.fmModPhase1 else 0.0
                        var fmModPhase2 = if (isContinuation) vState.fmModPhase2 else 0.125
                        val stepRandMod = (rng.nextDouble() * 2.0) - 1.0
                        for (i in strumOffset until sampleCount) {
                            if (track.arp.enabled && i >= gateLimit) break
                            val localT = (i - strumOffset).toDouble() / SAMPLE_RATE
                            val noteT = noteElapsedStart + localT
                            // True ADSR envelope across multi-step notes with gentle micro-click protection
                            val adsr = when {
                                noteT < attackSec -> (noteT / attackSec).coerceIn(0.0, 1.0)
                                noteT < attackSec + decaySec -> {
                                    val d = (noteT - attackSec) / decaySec
                                    1.0 - (1.0 - sustainLvl) * d
                                }
                                noteT < totalNoteDur - releaseSec -> sustainLvl
                                else -> {
                                    val r = ((noteT - (totalNoteDur - releaseSec)) / releaseSec).coerceIn(0.0, 1.0)
                                    sustainLvl * (1.0 - r)
                                }
                            }.coerceIn(0.0, 1.0)
                            val lfo = if (effLfoRate > 0.05 && (lfoDepth > 0.005 || matrixUsesLfo)) sin(2.0 * PI * effLfoRate * noteT) else 0.0

                            var cutoffMod = 0.0
                            var fmIndexDelta = 0.0
                            var wtPosDelta = 0.0
                            var pitchDelta = 0.0
                            var ampModDelta = 0.0
                            var panModDelta = 0.0
                            if (hasModMatrix) {
                                for (rIdx in modMatrix.indices) {
                                    val route = modMatrix[rIdx]
                                    val srcVal = when (route.source) {
                                        ModSource.LFO -> lfo
                                        ModSource.ENV_ADSR -> adsr
                                        ModSource.VELOCITY -> note.velocity.toDouble()
                                        ModSource.RANDOM_STEP -> stepRandMod
                                    }
                                    val scaled = srcVal * route.amount.coerceIn(-1f, 1f).toDouble()
                                    when (route.target) {
                                        ModTarget.FILTER_CUTOFF -> cutoffMod += scaled
                                        ModTarget.FM_INDEX -> fmIndexDelta += scaled
                                        ModTarget.WAVETABLE_POS -> wtPosDelta += scaled
                                        ModTarget.PITCH_CENTS -> pitchDelta += scaled
                                        ModTarget.AMP_TREMOLO -> ampModDelta += scaled
                                        ModTarget.PAN -> panModDelta += scaled
                                    }
                                }
                            }

                            val vibratoRatio = (1.0 + lfo * lfoDepth * 0.015) *
                                (if (pitchDelta != 0.0) 2.0.pow((pitchDelta * 100.0) / 1200.0) else 1.0)
                            val tremolo = (1.0 - (0.5 - 0.5 * lfo) * lfoDepth * 0.22) *
                                (1.0 + ampModDelta * 0.45).coerceIn(0.2, 1.45)

                            val effWtPos = (baseWtPos + wtPosDelta * 0.85).coerceIn(0.0, 1.0)
                            val effFmIndex = (baseFmIndex + fmIndexDelta * 3.8).coerceIn(0.0, 7.5)

                            val f1 = freq * vibratoRatio
                            val dt1 = f1 / SAMPLE_RATE
                            phase1 += dt1
                            if (phase1 >= 1.0) phase1 -= kotlin.math.floor(phase1)
                            fmModPhase1 += dt1 * baseFmRatio
                            if (fmModPhase1 >= 1.0) fmModPhase1 -= kotlin.math.floor(fmModPhase1)
                            val osc1 = sampleOsc(track.preset.waveform, phase1, dt1, effWtPos, fmModPhase1, effFmIndex)
                            val oscMixed = if (unison >= 2) {
                                val f2 = freq * detuneRatio * vibratoRatio
                                val dt2 = f2 / SAMPLE_RATE
                                phase2 += dt2
                                if (phase2 >= 1.0) phase2 -= kotlin.math.floor(phase2)
                                fmModPhase2 += dt2 * baseFmRatio
                                if (fmModPhase2 >= 1.0) fmModPhase2 -= kotlin.math.floor(fmModPhase2)
                                (osc1 + sampleOsc(track.preset.waveform, phase2, dt2, effWtPos, fmModPhase2, effFmIndex)) * 0.55
                            } else {
                                osc1
                            }

                            val scEnv = if (applySidechain) scCurve[i] else 1.0f
                            val rawSample = (oscMixed * adsr * tremolo * note.velocity * note.expression * perNoteGain * scEnv).toFloat()

                            val effSvfF = if (abs(cutoffMod) > 0.005) {
                                val modHz = (baseCutoffHz * 2.0.pow(cutoffMod * 2.2)).coerceIn(80.0, SAMPLE_RATE * 0.42)
                                (2.0 * sin(PI * modHz / (SAMPLE_RATE * 2.0))).coerceIn(0.008, 0.85).toFloat()
                            } else {
                                baseSvfF
                            }

                            // 2x Oversampled Chamberlin SVF (warm, smooth, alias-resistant)
                            var svfHigh = 0f
                            for (os in 0 until 2) {
                                svfLow += effSvfF * svfBand
                                svfHigh = rawSample - svfLow - resQ * svfBand
                                svfBand += effSvfF * svfHigh
                                svfLow = svfLow.coerceIn(-3f, 3f)
                                svfBand = svfBand.coerceIn(-3f, 3f)
                            }

                            val filtered = when (filterType) {
                                FilterType.LOW_PASS -> svfLow
                                FilterType.HIGH_PASS -> svfHigh
                                FilterType.BAND_PASS -> svfBand
                            }
                            if (abs(panModDelta) > 0.01) {
                                val (modL, modR) = equalPowerGains((track.pan + panModDelta.toFloat()).coerceIn(-1f, 1f))
                                trackLeft[i] += filtered * modL
                                trackRight[i] += filtered * modR
                            } else {
                                trackLeft[i] += filtered * trkLeftGain
                                trackRight[i] += filtered * trkRightGain
                            }
                        }
                        vState.phase1 = phase1
                        vState.phase2 = phase2
                        vState.fmModPhase1 = fmModPhase1
                        vState.fmModPhase2 = fmModPhase2
                        vState.svfLow = svfLow
                        vState.svfBand = svfBand
                        vState.lastStep = melodicStep
                        if (track.arp.enabled || noteElapsedStart + stepDurSec >= totalNoteDur - 0.001) {
                            activeVoiceStates.remove(vKey)
                        }
                    }
                    // Apply continuous true stereo 3-band crossover EQ cleanly per channel and capture VU peak
                    var trkPeak = 0f
                    val rMul = if (revSendActive) revSendMult else 1.0f
                    val dMul = if (delSendActive) delSendMult else 1.0f
                    if (eqActive) {
                        for (i in 0 until sampleCount) {
                            val el = eqL.process(trackLeft[i], track.eqLowDb, track.eqMidDb, track.eqHighDb)
                            val er = eqR.process(trackRight[i], track.eqLowDb, track.eqMidDb, track.eqHighDb)
                            val pk = max(abs(el), abs(er))
                            if (pk > trkPeak) trkPeak = pk
                            left[i] += el
                            right[i] += er
                            scratchRevSendL[i] += el * rMul
                            scratchRevSendR[i] += er * rMul
                            scratchDelSendL[i] += el * dMul
                            scratchDelSendR[i] += er * dMul
                        }
                    } else {
                        for (i in 0 until sampleCount) {
                            val el = trackLeft[i]
                            val er = trackRight[i]
                            val pk = max(abs(el), abs(er))
                            if (pk > trkPeak) trkPeak = pk
                            left[i] += el
                            right[i] += er
                            scratchRevSendL[i] += el * rMul
                            scratchRevSendR[i] += er * rMul
                            scratchDelSendL[i] += el * dMul
                            scratchDelSendR[i] += er * dMul
                        }
                    }
                    stepTrackPeaks[track.id] = (trkPeak * 1.6f).coerceIn(0f, 1f)
                } else {
                    stepTrackPeaks[track.id] = 0f
                }
            }
        }
        // Clean up any finished voice states older than current step
        if (activeVoiceStates.size > 48) {
            activeVoiceStates.entries.removeAll { it.value.lastStep != melodicStep }
        }

        // Mix active audio loop clips
        if (project.audioLoopClips.isNotEmpty()) {
            val stepDurSec = (60.0 / project.bpm.coerceIn(60, 200)) / 4.0
            val samplesPerStep = (stepDurSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val stepStartOffset = step * samplesPerStep
            for (clip in project.audioLoopClips) {
                if (clip.muted || clip.volume <= 0.001f) continue
                val reg = registeredLoops[clip.id] ?: continue
                val totalClipFrames = reg.left.size
                if (totalClipFrames <= 0) continue
                val loopLenFrames = (clip.bars * 16 * samplesPerStep).coerceAtLeast(totalClipFrames)
                val cVol = clip.volume * 0.9f
                for (i in 0 until sampleCount) {
                    val frameIdx = (stepStartOffset + i) % loopLenFrames
                    if (frameIdx < totalClipFrames) {
                        val sl = (reg.left[frameIdx] / 32768f) * cVol
                        val sr = (reg.right[frameIdx] / 32768f) * cVol
                        left[i] += sl
                        right[i] += sr
                    }
                }
            }
        }

        // Report real gain reduction actually applied to audible melodic tracks
        val realReduction = if (sidechainActuallyApplied) (1.0f - actualMinGainApplied).coerceIn(0f, 0.95f) else 0f
        _sidechainGainReduction.value = realReduction
        _sidechainGainReductionDb.value = if (realReduction > 0.005f) linearReductionToDb(realReduction) else 0f

        // Apply stereo Chorus modulation, BPM-synced Ping-Pong Delay, Feedback Reverb, Master 3-Band EQ
        val xyActive = liveXyActive
        val xyThrow = if (xyActive) liveFxThrow.coerceIn(0f, 0.72f) else 0f
        val xyLpCutoff = if (xyActive) liveFilterCutoffHz.coerceIn(180f, 10500f).toDouble() else 10500.0
        val xyLpAlpha = if (xyActive) (1.0 - exp(-2.0 * PI * xyLpCutoff / SAMPLE_RATE)).toFloat().coerceIn(0.02f, 1.0f) else 1.0f
        val reverbMix = (project.mix.reverbMix + xyThrow).coerceIn(0f, 0.78f)
        val delayMix = (project.mix.delayMix + xyThrow * 0.75f).coerceIn(0f, 0.78f)
        val delayFb = (project.mix.delayFeedback + xyThrow * 0.25f).coerceIn(0f, 0.82f)
        val compEnabled = project.mix.compEnabled
        val compThreshLin = if (compEnabled) 10.0.pow(project.mix.compThresholdDb.coerceIn(-36f, 0f) / 20.0).toFloat() else 1.0f
        val compRatio = if (compEnabled) project.mix.compRatio.coerceIn(1.2f, 12.0f) else 1.0f
        val compMakeup = if (compEnabled) 10.0.pow(project.mix.compMakeupDb.coerceIn(0f, 14f) / 20.0).toFloat() else 1.0f
        val limiterCeiling = 10.0.pow(project.mix.limiterCeilingDb.coerceIn(-6.0f, -0.05f) / 20.0).toFloat()
        val compAtk = if (compEnabled) exp(-1.0 / (SAMPLE_RATE * 0.008)).toFloat() else 0f
        val compRel = if (compEnabled) exp(-1.0 / (SAMPLE_RATE * 0.14)).toFloat() else 0f
        val delaySamples = ((delayDivisionToMs(project.bpm, project.mix.delayDivision) / 1000.0) * SAMPLE_RATE)
            .toInt()
            .coerceIn(64, stereoDelayL.size - 1)
        val masterEqLow = project.mix.masterEqLowDb.coerceIn(-12f, 12f)
        val masterEqMid = project.mix.masterEqMidDb.coerceIn(-12f, 12f)
        val masterEqHigh = project.mix.masterEqHighDb.coerceIn(-12f, 12f)
        val masterEqActive = abs(masterEqLow) >= 0.1f || abs(masterEqMid) >= 0.1f || abs(masterEqHigh) >= 0.1f
        val chorusDepth = project.mix.chorusDepth.coerceIn(0f, 1f)
        val bitcrushDepth = project.mix.bitcrushDepth.coerceIn(0f, 1f)
        val bitcrushDownsample = project.mix.bitcrushDownsample.coerceIn(1, 16)
        val phaserDepth = project.mix.phaserDepth.coerceIn(0f, 1f)
        val phaserRateHz = project.mix.phaserRateHz.coerceIn(0.1f, 6f).toDouble()
        val tapeWobbleDepth = project.mix.tapeWobbleDepth.coerceIn(0f, 1f)
        val quantLevels = 2.0.pow(12.0 - bitcrushDepth * 9.0).toFloat()

        val out = FloatArray(sampleCount * 2)
        val masterGain = project.masterGain.coerceIn(0f, 1.5f)
        val lufsTrimDb = (project.mastering.targetLufs - (-11.5f)).coerceIn(-4.0f, 4.0f)
        val lufsGain = 10.0.pow(lufsTrimDb / 20.0).toFloat()
        val widthFactor = (project.mix.stereoWidth.coerceIn(0f, 1.2f) / 0.65f).coerceIn(0f, 1.85f)
        val drive = 1.0f + project.mastering.warmSaturation + project.mix.distortionDrive
        var maxAbs = 0f
        var maxCompGrDb = 0f
        var corrNum = 0.0
        var corrDenL = 0.0
        var corrDenR = 0.0
        var rmsSum = 0.0
        for (i in 0 until sampleCount) {
            var dryL = left[i]
            var dryR = right[i]
            val sendDelL = scratchDelSendL[i]
            val sendDelR = scratchDelSendR[i]
            val sendRevL = scratchRevSendL[i]
            val sendRevR = scratchRevSendR[i]

            if (chorusDepth > 0.02f) {
                chorusDelayL[chorusWriteIdx] = dryL
                chorusDelayR[chorusWriteIdx] = dryR
                chorusPhase += (2.0 * PI * 0.85) / SAMPLE_RATE
                if (chorusPhase > 2.0 * PI) chorusPhase -= 2.0 * PI
                val modOffsetL = ((0.011 + 0.005 * sin(chorusPhase)) * SAMPLE_RATE).toInt().coerceIn(1, chorusDelayL.size - 1)
                val modOffsetR = ((0.015 + 0.005 * cos(chorusPhase)) * SAMPLE_RATE).toInt().coerceIn(1, chorusDelayR.size - 1)
                val readL = (chorusWriteIdx - modOffsetL + chorusDelayL.size) % chorusDelayL.size
                val readR = (chorusWriteIdx - modOffsetR + chorusDelayR.size) % chorusDelayR.size
                dryL = dryL * (1f - chorusDepth * 0.25f) + chorusDelayL[readL] * (chorusDepth * 0.35f)
                dryR = dryR * (1f - chorusDepth * 0.25f) + chorusDelayR[readR] * (chorusDepth * 0.35f)
                chorusWriteIdx = (chorusWriteIdx + 1) % chorusDelayL.size
            }

            // BPM-synced Stereo Ping-Pong Delay fed by per-track automated delay send bus
            val delayReadIdx = (stereoDelayWriteIdx - delaySamples + stereoDelayL.size) % stereoDelayL.size
            val dWetL = sanitizeDsp(stereoDelayL[delayReadIdx])
            val dWetR = sanitizeDsp(stereoDelayR[delayReadIdx])
            if (delayMix > 0.01f) {
                stereoDelayL[stereoDelayWriteIdx] = sanitizeDsp(sendDelL * 0.72f + dWetR * delayFb).coerceIn(-2.0f, 2.0f)
                stereoDelayR[stereoDelayWriteIdx] = sanitizeDsp(sendDelR * 0.72f + dWetL * delayFb).coerceIn(-2.0f, 2.0f)
                dryL += dWetL * delayMix * 0.65f
                dryR += dWetR * delayMix * 0.65f
            } else {
                stereoDelayL[stereoDelayWriteIdx] = sanitizeDsp(dWetR * 0.2f)
                stereoDelayR[stereoDelayWriteIdx] = sanitizeDsp(dWetL * 0.2f)
            }
            stereoDelayWriteIdx = (stereoDelayWriteIdx + 1) % stereoDelayL.size

            var mixedL: Float
            var mixedR: Float
            if (reverbMix > 0.01f) {
                // Short stereo diffuser taps + low-pass damped cross-feedback fed by per-track reverb send bus
                val dL = sanitizeDsp(reverbDiffL[reverbDiffWriteL])
                val dR = sanitizeDsp(reverbDiffR[reverbDiffWriteR])
                reverbDiffL[reverbDiffWriteL] = sanitizeDsp(sendRevL + dL * 0.25f).coerceIn(-2.0f, 2.0f)
                reverbDiffR[reverbDiffWriteR] = sanitizeDsp(sendRevR + dR * 0.25f).coerceIn(-2.0f, 2.0f)
                reverbDiffWriteL = (reverbDiffWriteL + 1) % reverbDiffL.size
                reverbDiffWriteR = (reverbDiffWriteR + 1) % reverbDiffR.size

                val rawWetL = sanitizeDsp(reverbDelayL[reverbWriteL])
                val rawWetR = sanitizeDsp(reverbDelayR[reverbWriteR])
                // 1-pole low-pass damping inside feedback loop removes harsh high-frequency ringing
                reverbLpL = sanitizeDsp(reverbLpL + 0.34f * (rawWetL - reverbLpL))
                reverbLpR = sanitizeDsp(reverbLpR + 0.34f * (rawWetR - reverbLpR))
                val fb = (0.28f + reverbMix * 0.34f).coerceIn(0f, 0.66f)
                reverbDelayL[reverbWriteL] = sanitizeDsp((sendRevL * 0.65f + dL * 0.35f) + reverbLpR * fb).coerceIn(-2.0f, 2.0f)
                reverbDelayR[reverbWriteR] = sanitizeDsp((sendRevR * 0.65f + dR * 0.35f) + reverbLpL * fb).coerceIn(-2.0f, 2.0f)
                reverbWriteL = (reverbWriteL + 1) % reverbDelayL.size
                reverbWriteR = (reverbWriteR + 1) % reverbDelayR.size

                mixedL = dryL * (1f - reverbMix * 0.28f) + reverbLpL * (reverbMix * 0.46f)
                mixedR = dryR * (1f - reverbMix * 0.28f) + reverbLpR * (reverbMix * 0.46f)
            } else {
                mixedL = dryL
                mixedR = dryR
            }

            // V2.4 Tape Wobble (subtle wow + flutter modulated delay line with wrapped phase)
            if (tapeWobbleDepth > 0.01f) {
                tapeWobbleBufL[tapeWobbleWriteIdx] = sanitizeDsp(mixedL)
                tapeWobbleBufR[tapeWobbleWriteIdx] = sanitizeDsp(mixedR)
                tapeWobblePhase += 1.0 / SAMPLE_RATE
                if (tapeWobblePhase > 1000.0) tapeWobblePhase -= 1000.0
                val wow = sin(2.0 * PI * 0.65 * tapeWobblePhase) * 0.0045
                val flutter = sin(2.0 * PI * 5.3 * tapeWobblePhase) * 0.0012
                val offset = ((0.009 + (wow + flutter) * tapeWobbleDepth) * SAMPLE_RATE)
                    .toInt()
                    .coerceIn(1, tapeWobbleBufL.size - 1)
                val rIdx = (tapeWobbleWriteIdx - offset + tapeWobbleBufL.size) % tapeWobbleBufL.size
                mixedL = mixedL * (1f - tapeWobbleDepth * 0.7f) + tapeWobbleBufL[rIdx] * (tapeWobbleDepth * 0.7f)
                mixedR = mixedR * (1f - tapeWobbleDepth * 0.7f) + tapeWobbleBufR[rIdx] * (tapeWobbleDepth * 0.7f)
                tapeWobbleWriteIdx = (tapeWobbleWriteIdx + 1) % tapeWobbleBufL.size
            }

            // V2.4 Stereo 4-Stage All-Pass Phaser (wrapped phase + NaN/denormal guard)
            if (phaserDepth > 0.01f) {
                phaserPhase += (2.0 * PI * phaserRateHz) / SAMPLE_RATE
                if (phaserPhase > 2.0 * PI) phaserPhase -= 2.0 * PI
                val aL = (0.35 + 0.50 * (0.5 + 0.5 * sin(phaserPhase))).toFloat()
                val aR = (0.35 + 0.50 * (0.5 + 0.5 * cos(phaserPhase))).toFloat()
                var xL = sanitizeDsp(mixedL + phaserFbL * 0.35f)
                var xR = sanitizeDsp(mixedR + phaserFbR * 0.35f)
                for (st in 0 until 4) {
                    val yL = -aL * xL + phaserApL[st]
                    phaserApL[st] = sanitizeDsp(xL + aL * yL).coerceIn(-3f, 3f)
                    xL = yL
                    val yR = -aR * xR + phaserApR[st]
                    phaserApR[st] = sanitizeDsp(xR + aR * yR).coerceIn(-3f, 3f)
                    xR = yR
                }
                phaserFbL = sanitizeDsp(xL).coerceIn(-2f, 2f)
                phaserFbR = sanitizeDsp(xR).coerceIn(-2f, 2f)
                mixedL = mixedL * (1f - phaserDepth * 0.45f) + xL * (phaserDepth * 0.55f)
                mixedR = mixedR * (1f - phaserDepth * 0.45f) + xR * (phaserDepth * 0.55f)
            }

            // V2.4 Bitcrusher (sample-and-hold decimation + quantization)
            if (bitcrushDepth > 0.01f || bitcrushDownsample > 1) {
                if (bitcrushCounter == 0) {
                    bitcrushHoldL = if (bitcrushDepth > 0.01f) sanitizeDsp(kotlin.math.round(mixedL * quantLevels) / quantLevels) else sanitizeDsp(mixedL)
                    bitcrushHoldR = if (bitcrushDepth > 0.01f) sanitizeDsp(kotlin.math.round(mixedR * quantLevels) / quantLevels) else sanitizeDsp(mixedR)
                }
                bitcrushCounter = (bitcrushCounter + 1) % bitcrushDownsample
                val blend = max(bitcrushDepth, if (bitcrushDownsample > 1) 0.85f else 0f)
                mixedL = mixedL * (1f - blend) + bitcrushHoldL * blend
                mixedR = mixedR * (1f - blend) + bitcrushHoldR * blend
            }

            // Master 3-band crossover EQ
            val eqOutL = sanitizeDsp(if (masterEqActive) masterEqL.process(mixedL, masterEqLow, masterEqMid, masterEqHigh) else mixedL)
            val eqOutR = sanitizeDsp(if (masterEqActive) masterEqR.process(mixedR, masterEqLow, masterEqMid, masterEqHigh) else mixedR)

            // Mid/Side Stereo Width imaging (0 = mono, 0.65 = natural, 1.0 = wide)
            val mid = (eqOutL + eqOutR) * 0.5f
            val side = (eqOutL - eqOutR) * 0.5f * widthFactor
            var wideL = mid + side
            var wideR = mid - side

            // V2.5 Live XY Performance Low-Pass Filter Sweep
            if (xyActive && xyLpAlpha < 0.99f) {
                liveLpStateL = sanitizeDsp(liveLpStateL + xyLpAlpha * (wideL - liveLpStateL))
                liveLpStateR = sanitizeDsp(liveLpStateR + xyLpAlpha * (wideR - liveLpStateR))
                wideL = liveLpStateL
                wideR = liveLpStateR
            }

            // V2.5 Dedicated Master Bus Stereo-Linked Compressor
            var compGain = 1.0f
            if (compEnabled) {
                val det = sanitizeDsp(max(abs(wideL), abs(wideR))).coerceIn(0f, 16f)
                val c = if (det > compEnvState) compAtk else compRel
                compEnvState = sanitizeDsp(det + (compEnvState - det) * c).coerceIn(0f, 16f)
                if (compEnvState > compThreshLin && compEnvState > 1e-5f) {
                    val overDb = (20.0 * log10((compEnvState / compThreshLin).toDouble())).coerceIn(0.0, 48.0)
                    val reducedDb = overDb * (1.0 - 1.0 / compRatio)
                    compGain = sanitizeDsp(10.0.pow(-reducedDb / 20.0).toFloat()).coerceIn(0.05f, 1f)
                    if (reducedDb > maxCompGrDb) maxCompGrDb = reducedDb.toFloat()
                }
                wideL *= compGain * compMakeup
                wideR *= compGain * compMakeup
            }

            val duckMul = focusDuckGain.coerceIn(0.15f, 1.0f)
            val preL = sanitizeDsp(wideL * drive * masterGain * lufsGain * duckMul)
            val preR = sanitizeDsp(wideR * drive * masterGain * lufsGain * duckMul)
            val p = max(abs(preL), abs(preR))
            if (p > maxAbs) maxAbs = p
            val rawLimL = sanitizeDsp(tanh(preL.toDouble()).toFloat() * limiterCeiling)
            val rawLimR = sanitizeDsp(tanh(preR.toDouble()).toFloat() * limiterCeiling)
            val limL = rawLimL.coerceIn(-limiterCeiling, limiterCeiling)
            val limR = rawLimR.coerceIn(-limiterCeiling, limiterCeiling)
            out[i * 2] = limL
            out[i * 2 + 1] = limR
            corrNum += (limL * limR).toDouble()
            corrDenL += (limL * limL).toDouble()
            corrDenR += (limR * limR).toDouble()
            rmsSum += (limL * limL + limR * limR) * 0.5
        }
        _peakLevel.value = sanitizeDsp(maxAbs).coerceIn(0f, 1.5f)
        _isClipping.value = maxAbs > 1.05f
        _compGainReductionDb.value = if (compEnabled) -maxCompGrDb.coerceIn(0f, 24f) else 0f
        if (!economyMode || step % 2 == 0 || !_isPlaying.value) {
            _trackPeakLevels.value = stepTrackPeaks
            val denom = kotlin.math.sqrt(corrDenL * corrDenR)
            _stereoCorrelation.value = if (denom > 1e-8) (corrNum / denom).toFloat().coerceIn(-1f, 1f) else 1f
            val meanSq = (rmsSum / sampleCount.coerceAtLeast(1)).coerceAtLeast(1e-10)
            _lufsEstimate.value = (10.0 * log10(meanSq) - 0.691).toFloat().coerceIn(-60f, 0f)
            computeSpectrumBands(out, sampleCount)
        }
        if (includeMetronomeClick && (metronomeEnabled || project.metronomeEnabled)) {
            val isQuarterBeat = (step % 4 == 0)
            if (isQuarterBeat) {
                val isDownbeat = (step % 16 == 0)
                val clickFreq = if (isDownbeat) 1760.0 else 880.0
                val clickSamples = (SAMPLE_RATE * 0.025).toInt().coerceAtMost(sampleCount)
                val mVol = metronomeVolume.coerceIn(0.1f, 1.2f) * 0.85f
                for (i in 0 until clickSamples) {
                    val env = 1.0 - (i.toDouble() / clickSamples)
                    val clickVal = (sin(2.0 * PI * clickFreq * i / SAMPLE_RATE) * env * mVol).toFloat()
                    val oIdx = i * 2
                    out[oIdx] = (out[oIdx] + clickVal).coerceIn(-1.5f, 1.5f)
                    out[oIdx + 1] = (out[oIdx + 1] + clickVal).coerceIn(-1.5f, 1.5f)
                }
            }
        }
        return@synchronized out
    }

    private val fftHannWindow = DoubleArray(128) { i -> 0.5 * (1.0 - cos(2.0 * PI * i / 127.0)) }
    private val spectrumOutA = FloatArray(24)
    private val spectrumOutB = FloatArray(24)
    private var spectrumToggle = false

    private fun computeSpectrumBands(interleavedStereo: FloatArray, frameCount: Int) {
        val n = 128
        if (frameCount < 16 || interleavedStereo.size < frameCount * 2) return
        val stride = (frameCount / n).coerceAtLeast(1)
        for (i in 0 until n) {
            val f = (i * stride).coerceAtMost(frameCount - 1)
            val mono = sanitizeDsp((interleavedStereo[f * 2] + interleavedStereo[f * 2 + 1]) * 0.5f).toDouble()
            fftRe[i] = mono * fftHannWindow[i]
            fftIm[i] = 0.0
        }
        // In-place iterative Radix-2 Cooley-Tukey FFT
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = fftRe[i]; fftRe[i] = fftRe[j]; fftRe[j] = tr
                val ti = fftIm[i]; fftIm[i] = fftIm[j]; fftIm[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val half = len shr 1
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until half) {
                    val uR = fftRe[i + k]
                    val uI = fftIm[i + k]
                    val vR = fftRe[i + k + half] * wR - fftIm[i + k + half] * wI
                    val vI = fftRe[i + k + half] * wI + fftIm[i + k + half] * wR
                    fftRe[i + k] = uR + vR
                    fftIm[i + k] = uI + vI
                    fftRe[i + k + half] = uR - vR
                    fftIm[i + k + half] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
        val bands = 24
        val out = if (spectrumToggle) spectrumOutA else spectrumOutB
        spectrumToggle = !spectrumToggle
        for (b in 0 until bands) {
            val binStart = 1 + ((b * 62) / bands)
            val binEnd = (binStart + ((62 / bands).coerceAtLeast(1))).coerceAtMost(n / 2 - 1)
            var peakMag = 0.0
            for (bin in binStart..binEnd) {
                val re = fftRe[bin]
                val im = fftIm[bin]
                val sq = re * re + im * im
                val mag = if (sq.isFinite() && sq > 0.0) kotlin.math.sqrt(sq) else 0.0
                if (mag > peakMag) peakMag = mag
            }
            val norm = (20.0 * log10((peakMag / 16.0).coerceAtLeast(1e-4)) + 48.0) / 48.0
            val target = if (norm.isFinite()) norm.toFloat().coerceIn(0f, 1f) else 0f
            val prev = sanitizeDsp(smoothedSpectrum[b]).coerceIn(0f, 1f)
            val smooth = if (target > prev) target else prev * 0.72f + target * 0.28f
            smoothedSpectrum[b] = smooth
            out[b] = smooth
        }
        _spectrumBands.value = out
    }

    private fun sanitizeDsp(value: Float): Float = when {
        !value.isFinite() -> 0f
        abs(value) < 1e-7f -> 0f
        else -> value
    }

    private fun resolveArpNotes(
        track: TrackModel,
        rawNotes: List<NoteEvent>,
        melodicStep: Int,
        rng: Random,
    ): List<NoteEvent> {
        val arp = track.arp
        if (!arp.enabled || rawNotes.isEmpty()) return rawNotes
        val octaves = arp.octaves.coerceIn(1, 3)
        val sortedBase = rawNotes.sortedBy { it.midiNote }
        val pool = ArrayList<NoteEvent>(sortedBase.size * octaves)
        for (oct in 0 until octaves) {
            for (n in sortedBase) {
                pool += n.copy(midiNote = (n.midiNote + oct * 12).coerceIn(24, 96))
            }
        }
        if (pool.isEmpty()) return rawNotes
        val ordered = when (arp.mode) {
            ArpMode.UP -> pool
            ArpMode.DOWN -> pool.reversed()
            ArpMode.UP_DOWN -> if (pool.size <= 1) pool else pool + pool.drop(1).dropLast(1).reversed()
            ArpMode.RANDOM -> listOf(pool[rng.nextInt(pool.size)])
        }
        val stepDiv = arp.rate.divisorSteps.coerceAtLeast(1)
        val idx = (melodicStep / stepDiv) % ordered.size
        return listOf(ordered[idx])
    }

    private fun addDrumVoiceStereo(
        left: FloatArray,
        right: FloatArray,
        voice: DrumVoice,
        gain: Float,
        panL: Float,
        panR: Float,
        rng: Random,
        startOffset: Int,
        len: Int,
        phaseTrim: Int = 0,
    ) {
        val end = (startOffset + len).coerceAtMost(left.size)
        if (startOffset >= end) return
        val count = end - startOffset
        val customSample = customVoiceSamples[voice]
        if (customSample != null && customSample.pcmMono.isNotEmpty()) {
            val srcPcm = customSample.pcmMono
            val rateRatio = customSample.sampleRate.toDouble() / SAMPLE_RATE.toDouble()
            val maxOut = if (rateRatio > 0.0) {
                min(count, (srcPcm.size / rateRatio).toInt())
            } else 0
            for (k in 0 until maxOut) {
                val srcPos = k * rateRatio
                val i0 = srcPos.toInt().coerceIn(0, srcPcm.lastIndex)
                val i1 = (i0 + 1).coerceIn(0, srcPcm.lastIndex)
                val frac = (srcPos - i0).toFloat()
                val raw = srcPcm[i0] + (srcPcm[i1] - srcPcm[i0]) * frac
                val s = (raw / 32768.0f) * gain
                left[startOffset + k] += s * panL
                right[startOffset + k] += s * panR
            }
            return
        }

        if (scratchDrumMono.size < count) scratchDrumMono = FloatArray(count)
        val monoBuf = scratchDrumMono
        monoBuf.fill(0f, 0, count)
        when (voice) {
            DrumVoice.KICK -> {
                var phase = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 48.0 + 148.0 * exp(-t * 28.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 14.0) * gain * 1.45).toFloat()
                }
            }
            DrumVoice.SNARE -> {
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 19.0)
                    val body = sin(2.0 * PI * 185.0 * t) * exp(-t * 24.0)
                    monoBuf[k] = ((noise * 0.65 + body * 0.55) * gain).toFloat()
                }
            }
            DrumVoice.CLAP -> {
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val burst = if (t < 0.012 || (t > 0.018 && t < 0.032)) 1.0 else exp(-(t - 0.032).coerceAtLeast(0.0) * 28.0)
                    monoBuf[k] = ((rng.nextDouble() * 2.0 - 1.0) * burst * gain * 0.65).toFloat()
                }
            }
            DrumVoice.HI_HAT -> {
                var prev = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev; prev = raw
                    monoBuf[k] = (hp * exp(-t * 48.0) * gain * 0.52).toFloat()
                }
            }
            DrumVoice.OPEN_HAT -> {
                var prev = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev; prev = raw
                    monoBuf[k] = (hp * exp(-t * 9.5) * gain * 0.45).toFloat()
                }
            }
            DrumVoice.RIDE, DrumVoice.CRASH -> {
                val decay = if (voice == DrumVoice.CRASH) 4.2 else 11.0
                var prev = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev; prev = raw
                    val shimmer = sin(2.0 * PI * 4200.0 * t) * 0.15
                    monoBuf[k] = ((hp * 0.4 + shimmer) * exp(-t * decay) * gain).toFloat()
                }
            }
            DrumVoice.TOM -> {
                var phase = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 95.0 + 110.0 * exp(-t * 18.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 11.0) * gain * 1.1).toFloat()
                }
            }
            DrumVoice.RIM -> {
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val click = sin(2.0 * PI * 1450.0 * t) + 0.5 * sin(2.0 * PI * 720.0 * t)
                    monoBuf[k] = (click * exp(-t * 75.0) * gain * 0.5).toFloat()
                }
            }
            DrumVoice.SHAKER -> {
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val env = sin((t * 40.0).coerceAtMost(PI)) * exp(-t * 36.0)
                    monoBuf[k] = ((rng.nextDouble() * 2.0 - 1.0) * env * gain * 0.42).toFloat()
                }
            }
            DrumVoice.CONGA -> {
                var phase = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 225.0 + 95.0 * exp(-t * 25.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 12.5) * gain * 0.85).toFloat()
                }
            }
            DrumVoice.BONGO -> {
                var phase = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 390.0 + 140.0 * exp(-t * 28.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 17.5) * gain * 0.78).toFloat()
                }
            }
            DrumVoice.PERC -> {
                var phase = 0.0
                for (k in 0 until count) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 540.0 + 210.0 * exp(-t * 32.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 25.0) * gain * 0.68).toFloat()
                }
            }
        }
        // Apply 1.2ms micro attack ramp to remove harsh speaker clicks on drum transients
        val rampSamples = (SAMPLE_RATE * 0.0012).toInt().coerceAtLeast(1)
        for (k in 0 until count) {
            val attack = if (k < rampSamples) k.toFloat() / rampSamples else 1f
            val s = monoBuf[k] * attack
            left[startOffset + k] += s * panL
            right[startOffset + k] += s * panR
        }
    }

    /**
     * PolyBLEP anti-aliasing correction removes harsh metallic aliasing on saw/square/pulse waves.
     */
    private fun polyBlep(t: Double, dt: Double): Double {
        if (dt <= 0.0) return 0.0
        return when {
            t < dt -> {
                val x = t / dt
                x + x - x * x - 1.0
            }
            t > 1.0 - dt -> {
                val x = (t - 1.0) / dt
                x * x + x + x + 1.0
            }
            else -> 0.0
        }
    }

    private fun sampleWavetable(phase: Double, wtPos: Double, dt: Double): Double {
        val scaled = wtPos.coerceIn(0.0, 1.0) * 3.0
        val idx = scaled.toInt().coerceIn(0, 2)
        val frac = (scaled - idx).coerceIn(0.0, 1.0)
        val f0 = wavetableFrame(idx, phase, dt)
        val f1 = wavetableFrame(idx + 1, phase, dt)
        return f0 + (f1 - f0) * frac
    }

    private fun wavetableFrame(frame: Int, phase: Double, dt: Double): Double {
        val th = 2.0 * PI * phase
        return when (frame) {
            0 -> 0.85 * sin(th) + 0.22 * sin(2.0 * th)
            1 -> 0.72 * sin(th) + 0.34 * sin(3.0 * th) + 0.16 * sin(5.0 * th)
            2 -> 0.48 * sin(th) + 0.38 * sin(2.0 * th) + 0.32 * sin(4.0 * th) + 0.20 * sin(6.0 * th)
            else -> (2.0 * phase - 1.0) - polyBlep(phase, dt)
        }
    }

    private fun sampleOsc(
        waveform: OscillatorWaveform,
        cycles: Double,
        dt: Double = 0.0,
        wavetablePos: Double = 0.5,
        fmModCycles: Double? = null,
        fmIndex: Double = 2.2,
    ): Double {
        val phase = cycles - kotlin.math.floor(cycles)
        return when (waveform) {
            OscillatorWaveform.SINE -> sin(2.0 * PI * phase)
            OscillatorWaveform.SAW -> (2.0 * phase - 1.0) - polyBlep(phase, dt)
            OscillatorWaveform.SQUARE -> {
                val naive = if (phase < 0.5) 0.78 else -0.78
                naive + 0.78 * polyBlep(phase, dt) - 0.78 * polyBlep((phase + 0.5) % 1.0, dt)
            }
            OscillatorWaveform.PULSE -> {
                val pw = 0.28
                val naive = if (phase < pw) 0.85 else -0.45
                naive + 0.65 * polyBlep(phase, dt) - 0.65 * polyBlep((phase + (1.0 - pw)) % 1.0, dt)
            }
            OscillatorWaveform.TRIANGLE -> 1.0 - 4.0 * abs(phase - 0.5)
            OscillatorWaveform.NOISE -> {
                // Deterministic pseudo-random white noise keyed by cycle position (reproducible renders)
                val bits = (cycles * 4096.0).toLong()
                var z = bits xor (bits ushr 33)
                z = z * -4658895280553007687L
                z = z xor (z ushr 33)
                ((z and 0xFFFFFFL).toDouble() / 8388608.0) - 1.0
            }
            OscillatorWaveform.WAVETABLE -> sampleWavetable(phase, wavetablePos, dt)
            OscillatorWaveform.FM -> {
                val mCycles = fmModCycles ?: (cycles * 2.0)
                val modPhase = mCycles - kotlin.math.floor(mCycles)
                val modSig = sin(2.0 * PI * modPhase)
                sin(2.0 * PI * phase + fmIndex * modSig)
            }
        }
    }

    fun release() {
        stop()
    }
}
