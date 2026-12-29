package com.example.domain.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.model.ArrangementSection
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.FilterType
import com.example.domain.model.MusicProject
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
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

    // Guarded by dspLock — single active session ownership prevents races with stop()/restart
    private data class VoiceKey(val trackOrdinal: Int, val midiNote: Int, val startStep: Int)
    private data class VoiceState(
        var phase1: Double = 0.0,
        var phase2: Double = 0.25,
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

    // Reusable scratch buffers (guarded by dspLock) to eliminate GC pauses in audio loop
    private var scratchLeft = FloatArray(4096)
    private var scratchRight = FloatArray(4096)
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
    private var activeProject: MusicProject? = null

    fun updateProject(project: MusicProject) {
        activeProject = project
        if (!_isPlaying.value) {
            _activeChainSlot.value = project.activePatternSlot
        }
    }

    fun start(project: MusicProject) {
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
                    synchronized(dspLock) { resetFxBuffersLocked() }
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
    ): ShortArray {
        val floats = renderStepStereoFloats(project, step, sampleCount, overrideSlot, sectionOverride)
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
    ): FloatArray = synchronized(dspLock) {
        if (scratchLeft.size < sampleCount) {
            scratchLeft = FloatArray(sampleCount)
            scratchRight = FloatArray(sampleCount)
            scratchTrackLeft = FloatArray(sampleCount)
            scratchTrackRight = FloatArray(sampleCount)
            scratchSidechain = FloatArray(sampleCount)
        }
        val left = scratchLeft
        val right = scratchRight
        left.fill(0f, 0, sampleCount)
        right.fill(0f, 0, sampleCount)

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
                for (i in 0 until sampleCount) {
                    val dl = trackLeft[i]
                    val dr = trackRight[i]
                    val pk = max(abs(dl), abs(dr))
                    if (pk > drumPeak) drumPeak = pk
                    left[i] += dl
                    right[i] += dr
                }
                stepTrackPeaks[track.id] = (drumPeak * 1.35f).coerceIn(0f, 1f)
            } else {
                val activeNotes = track.notes.filter { n ->
                    val end = n.startStep + n.durationSteps
                    melodicStep in n.startStep until end
                }.take(4)
                if (activeNotes.isNotEmpty()) {
                    val perNoteGain = trackVol / activeNotes.size.toFloat().coerceAtLeast(1f) * when (track.type) {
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
                    val cutoffHz = (track.preset.filterCutoffHz * autoMult * sectionSweepMult)
                        .coerceIn(80f, (SAMPLE_RATE * 0.42f)).toDouble()
                    // 2x oversampled SVF coefficient (warm & unconditionally stable across full cutoff range)
                    val svfF = (2.0 * sin(PI * cutoffHz / (SAMPLE_RATE * 2.0))).coerceIn(0.008, 0.85).toFloat()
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
                    val eqActive = abs(track.eqLowDb) >= 0.1f || abs(track.eqMidDb) >= 0.1f || abs(track.eqHighDb) >= 0.1f
                    for (note in activeNotes) {
                        val freq = MusicTheory.midiToFrequency(note.midiNote)
                        val noteStepOffset = (melodicStep - note.startStep).coerceAtLeast(0)
                        val noteElapsedStart = noteStepOffset * stepDurSec
                        val totalNoteDur = note.durationSteps.coerceAtLeast(1) * stepDurSec
                        val vKey = VoiceKey(track.type.ordinal, note.midiNote, note.startStep)
                        val isContinuation = noteStepOffset > 0
                        val vState = activeVoiceStates.getOrPut(vKey) { VoiceState() }
                        var svfLow = if (isContinuation) vState.svfLow else 0f
                        var svfBand = if (isContinuation) vState.svfBand else 0f
                        var phase1 = if (isContinuation) vState.phase1 else 0.0
                        var phase2 = if (isContinuation) vState.phase2 else 0.25
                        for (i in 0 until sampleCount) {
                            val localT = i.toDouble() / SAMPLE_RATE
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
                            val lfo = if (lfoRate > 0.05 && lfoDepth > 0.005) sin(2.0 * PI * lfoRate * noteT) else 0.0
                            val vibratoRatio = 1.0 + lfo * lfoDepth * 0.015
                            val tremolo = 1.0 - (0.5 - 0.5 * lfo) * lfoDepth * 0.22

                            val f1 = freq * vibratoRatio
                            val dt1 = f1 / SAMPLE_RATE
                            phase1 += dt1
                            if (phase1 >= 1.0) phase1 -= kotlin.math.floor(phase1)
                            val osc1 = sampleOsc(track.preset.waveform, phase1, dt1)
                            val oscMixed = if (unison >= 2) {
                                val f2 = freq * detuneRatio * vibratoRatio
                                val dt2 = f2 / SAMPLE_RATE
                                phase2 += dt2
                                if (phase2 >= 1.0) phase2 -= kotlin.math.floor(phase2)
                                (osc1 + sampleOsc(track.preset.waveform, phase2, dt2)) * 0.55
                            } else {
                                osc1
                            }

                            val scEnv = if (applySidechain) scCurve[i] else 1.0f
                            val rawSample = (oscMixed * adsr * tremolo * note.velocity * note.expression * perNoteGain * scEnv).toFloat()

                            // 2x Oversampled Chamberlin SVF (warm, smooth, alias-resistant)
                            var svfHigh = 0f
                            for (os in 0 until 2) {
                                svfLow += svfF * svfBand
                                svfHigh = rawSample - svfLow - resQ * svfBand
                                svfBand += svfF * svfHigh
                                svfLow = svfLow.coerceIn(-3f, 3f)
                                svfBand = svfBand.coerceIn(-3f, 3f)
                            }

                            val filtered = when (filterType) {
                                FilterType.LOW_PASS -> svfLow
                                FilterType.HIGH_PASS -> svfHigh
                                FilterType.BAND_PASS -> svfBand
                            }
                            trackLeft[i] += filtered * trkLeftGain
                            trackRight[i] += filtered * trkRightGain
                        }
                        vState.phase1 = phase1
                        vState.phase2 = phase2
                        vState.svfLow = svfLow
                        vState.svfBand = svfBand
                        vState.lastStep = melodicStep
                        if (noteElapsedStart + stepDurSec >= totalNoteDur - 0.001) {
                            activeVoiceStates.remove(vKey)
                        }
                    }
                    // Apply continuous true stereo 3-band crossover EQ cleanly per channel and capture VU peak
                    var trkPeak = 0f
                    if (eqActive) {
                        for (i in 0 until sampleCount) {
                            val el = eqL.process(trackLeft[i], track.eqLowDb, track.eqMidDb, track.eqHighDb)
                            val er = eqR.process(trackRight[i], track.eqLowDb, track.eqMidDb, track.eqHighDb)
                            val pk = max(abs(el), abs(er))
                            if (pk > trkPeak) trkPeak = pk
                            left[i] += el
                            right[i] += er
                        }
                    } else {
                        for (i in 0 until sampleCount) {
                            val el = trackLeft[i]
                            val er = trackRight[i]
                            val pk = max(abs(el), abs(er))
                            if (pk > trkPeak) trkPeak = pk
                            left[i] += el
                            right[i] += er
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

        // Report real gain reduction actually applied to audible melodic tracks
        val realReduction = if (sidechainActuallyApplied) (1.0f - actualMinGainApplied).coerceIn(0f, 0.95f) else 0f
        _sidechainGainReduction.value = realReduction
        _sidechainGainReductionDb.value = if (realReduction > 0.005f) linearReductionToDb(realReduction) else 0f

        // Apply stereo Chorus modulation, BPM-synced Ping-Pong Delay, Feedback Reverb, Master 3-Band EQ
        val reverbMix = project.mix.reverbMix.coerceIn(0f, 0.75f)
        val delayMix = project.mix.delayMix.coerceIn(0f, 0.75f)
        val delayFb = project.mix.delayFeedback.coerceIn(0f, 0.80f)
        val delaySamples = ((delayDivisionToMs(project.bpm, project.mix.delayDivision) / 1000.0) * SAMPLE_RATE)
            .toInt()
            .coerceIn(64, stereoDelayL.size - 1)
        val masterEqLow = project.mix.masterEqLowDb.coerceIn(-12f, 12f)
        val masterEqMid = project.mix.masterEqMidDb.coerceIn(-12f, 12f)
        val masterEqHigh = project.mix.masterEqHighDb.coerceIn(-12f, 12f)
        val masterEqActive = abs(masterEqLow) >= 0.1f || abs(masterEqMid) >= 0.1f || abs(masterEqHigh) >= 0.1f
        val chorusDepth = project.mix.chorusDepth.coerceIn(0f, 1f)
        val out = FloatArray(sampleCount * 2)
        val masterGain = project.masterGain.coerceIn(0f, 1.5f)
        val lufsTrimDb = (project.mastering.targetLufs - (-11.5f)).coerceIn(-4.0f, 4.0f)
        val lufsGain = 10.0.pow(lufsTrimDb / 20.0).toFloat()
        val widthFactor = (project.mix.stereoWidth.coerceIn(0f, 1.2f) / 0.65f).coerceIn(0f, 1.85f)
        val drive = 1.0f + project.mastering.warmSaturation + project.mix.distortionDrive
        var maxAbs = 0f
        for (i in 0 until sampleCount) {
            var dryL = left[i]
            var dryR = right[i]

            if (chorusDepth > 0.02f) {
                chorusDelayL[chorusWriteIdx] = dryL
                chorusDelayR[chorusWriteIdx] = dryR
                chorusPhase += (2.0 * PI * 0.85) / SAMPLE_RATE
                val modOffsetL = ((0.011 + 0.005 * sin(chorusPhase)) * SAMPLE_RATE).toInt().coerceIn(1, chorusDelayL.size - 1)
                val modOffsetR = ((0.015 + 0.005 * cos(chorusPhase)) * SAMPLE_RATE).toInt().coerceIn(1, chorusDelayR.size - 1)
                val readL = (chorusWriteIdx - modOffsetL + chorusDelayL.size) % chorusDelayL.size
                val readR = (chorusWriteIdx - modOffsetR + chorusDelayR.size) % chorusDelayR.size
                dryL = dryL * (1f - chorusDepth * 0.25f) + chorusDelayL[readL] * (chorusDepth * 0.35f)
                dryR = dryR * (1f - chorusDepth * 0.25f) + chorusDelayR[readR] * (chorusDepth * 0.35f)
                chorusWriteIdx = (chorusWriteIdx + 1) % chorusDelayL.size
            }

            // BPM-synced Stereo Ping-Pong Delay
            val delayReadIdx = (stereoDelayWriteIdx - delaySamples + stereoDelayL.size) % stereoDelayL.size
            val dWetL = stereoDelayL[delayReadIdx]
            val dWetR = stereoDelayR[delayReadIdx]
            if (delayMix > 0.01f) {
                stereoDelayL[stereoDelayWriteIdx] = (dryL * 0.72f + dWetR * delayFb).coerceIn(-2.0f, 2.0f)
                stereoDelayR[stereoDelayWriteIdx] = (dryR * 0.72f + dWetL * delayFb).coerceIn(-2.0f, 2.0f)
                dryL += dWetL * delayMix * 0.65f
                dryR += dWetR * delayMix * 0.65f
            } else {
                stereoDelayL[stereoDelayWriteIdx] = dWetR * 0.2f
                stereoDelayR[stereoDelayWriteIdx] = dWetL * 0.2f
            }
            stereoDelayWriteIdx = (stereoDelayWriteIdx + 1) % stereoDelayL.size

            val mixedL: Float
            val mixedR: Float
            if (reverbMix > 0.01f) {
                // Short stereo diffuser taps + low-pass damped cross-feedback (warm room tail, zero metallic ring)
                val dL = reverbDiffL[reverbDiffWriteL]
                val dR = reverbDiffR[reverbDiffWriteR]
                reverbDiffL[reverbDiffWriteL] = dryL + dL * 0.25f
                reverbDiffR[reverbDiffWriteR] = dryR + dR * 0.25f
                reverbDiffWriteL = (reverbDiffWriteL + 1) % reverbDiffL.size
                reverbDiffWriteR = (reverbDiffWriteR + 1) % reverbDiffR.size

                val rawWetL = reverbDelayL[reverbWriteL]
                val rawWetR = reverbDelayR[reverbWriteR]
                // 1-pole low-pass damping inside feedback loop removes harsh high-frequency ringing
                reverbLpL += 0.34f * (rawWetL - reverbLpL)
                reverbLpR += 0.34f * (rawWetR - reverbLpR)
                val fb = (0.28f + reverbMix * 0.34f).coerceIn(0f, 0.66f)
                reverbDelayL[reverbWriteL] = ((dryL * 0.65f + dL * 0.35f) + reverbLpR * fb).coerceIn(-2.0f, 2.0f)
                reverbDelayR[reverbWriteR] = ((dryR * 0.65f + dR * 0.35f) + reverbLpL * fb).coerceIn(-2.0f, 2.0f)
                reverbWriteL = (reverbWriteL + 1) % reverbDelayL.size
                reverbWriteR = (reverbWriteR + 1) % reverbDelayR.size

                mixedL = dryL * (1f - reverbMix * 0.28f) + reverbLpL * (reverbMix * 0.46f)
                mixedR = dryR * (1f - reverbMix * 0.28f) + reverbLpR * (reverbMix * 0.46f)
            } else {
                mixedL = dryL
                mixedR = dryR
            }

            // Master 3-band crossover EQ
            val eqOutL = if (masterEqActive) masterEqL.process(mixedL, masterEqLow, masterEqMid, masterEqHigh) else mixedL
            val eqOutR = if (masterEqActive) masterEqR.process(mixedR, masterEqLow, masterEqMid, masterEqHigh) else mixedR

            // Mid/Side Stereo Width imaging (0 = mono, 0.65 = natural, 1.0 = wide)
            val mid = (eqOutL + eqOutR) * 0.5f
            val side = (eqOutL - eqOutR) * 0.5f * widthFactor
            val wideL = mid + side
            val wideR = mid - side

            val duckMul = focusDuckGain.coerceIn(0.15f, 1.0f)
            val preL = wideL * drive * masterGain * lufsGain * duckMul
            val preR = wideR * drive * masterGain * lufsGain * duckMul
            val p = max(abs(preL), abs(preR))
            if (p > maxAbs) maxAbs = p
            val limL = tanh(preL.toDouble()).toFloat() * 0.89f
            val limR = tanh(preR.toDouble()).toFloat() * 0.89f
            out[i * 2] = limL
            out[i * 2 + 1] = limR
        }
        _peakLevel.value = maxAbs.coerceIn(0f, 1.5f)
        _isClipping.value = maxAbs > 1.05f
        _trackPeakLevels.value = stepTrackPeaks
        return@synchronized out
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

    private fun sampleOsc(waveform: OscillatorWaveform, cycles: Double, dt: Double = 0.0): Double {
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
        }
    }

    fun release() {
        stop()
    }
}
