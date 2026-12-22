package com.example.domain.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.domain.model.ArrangementSection
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.MusicProject
import com.example.domain.model.OscillatorWaveform
import com.example.domain.model.PatternSlot
import com.example.domain.model.TrackType
import com.example.domain.music.MusicTheory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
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

        fun equalPowerGains(pan: Float): Pair<Float, Float> {
            val angle = ((pan.coerceIn(-1f, 1f) + 1f) * 0.5f) * (PI / 2.0)
            return cos(angle).toFloat() to sin(angle).toFloat()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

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

    private val _sidechainGainReduction = MutableStateFlow(0f)
    val sidechainGainReduction: StateFlow<Float> = _sidechainGainReduction.asStateFlow()

    // Lightweight stereo delay lines for real Reverb & Chorus processing
    private val reverbDelayL = FloatArray((SAMPLE_RATE * 0.089).toInt())
    private val reverbDelayR = FloatArray((SAMPLE_RATE * 0.127).toInt())
    private var reverbWriteL = 0
    private var reverbWriteR = 0
    private val chorusDelayL = FloatArray((SAMPLE_RATE * 0.032).toInt())
    private val chorusDelayR = FloatArray((SAMPLE_RATE * 0.032).toInt())
    private var chorusWriteIdx = 0
    private var chorusPhase = 0.0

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
        resetFxBuffers()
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
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.onFailure {
                Log.w(TAG, "Stereo AudioTrack unavailable on host; running silent clock", it)
            }.getOrNull()

            runCatching { audioTrack?.play() }

            var step = project.loopStartStep.coerceIn(0, (project.sequencerStepCount - 1).coerceAtLeast(0))
            var chainIndex = 0
            var patternRepeatCounter = 0
            var globalBar = 0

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

                    val wave = FloatArray(64)
                    val stride = ((samplesInStep) / 64).coerceAtLeast(1)
                    for (i in 0 until 64) {
                        val frame = (i * stride).coerceAtMost(samplesInStep - 1)
                        val l = stereoPcm[frame * 2] / 32767f
                        val r = stereoPcm[frame * 2 + 1] / 32767f
                        wave[i] = (l + r) * 0.5f
                    }
                    _waveform.value = wave

                    if (audioTrack != null) {
                        runCatching { audioTrack.write(stereoPcm, 0, stereoPcm.size) }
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
                _isPlaying.value = false
                _currentStep.value = 0
                _peakLevel.value = 0f
                _isClipping.value = false
                _sidechainGainReduction.value = 0f
                _activeArrangementLabel.value = null
                _waveform.value = FloatArray(64) { 0f }
                resetFxBuffers()
            }
        }
    }

    private fun resetFxBuffers() {
        reverbDelayL.fill(0f)
        reverbDelayR.fill(0f)
        reverbWriteL = 0
        reverbWriteR = 0
        chorusDelayL.fill(0f)
        chorusDelayR.fill(0f)
        chorusWriteIdx = 0
        chorusPhase = 0.0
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
        _isPlaying.value = false
        playbackJob?.cancel()
        playbackJob = null
        resetFxBuffers()
    }

    fun auditionNote(midiNote: Int, waveform: OscillatorWaveform, durationMs: Int = 260, volume: Float = 0.55f) {
        scope.launch {
            val count = (SAMPLE_RATE * (durationMs / 1000.0)).toInt().coerceAtLeast(256)
            val freq = MusicTheory.midiToFrequency(midiNote)
            val pcm = ShortArray(count * 2)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = (1.0 - i.toDouble() / count).coerceAtLeast(0.0) * (i.toDouble() / 120.0).coerceAtMost(1.0)
                val s = (tanh(sampleOsc(waveform, freq * t) * env * volume) * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i * 2] = s
                pcm[i * 2 + 1] = s
            }
            playOneShotStereo(pcm, durationMs)
        }
    }

    fun auditionDrum(voice: DrumVoice, gain: Float = 0.85f, pan: Float = 0f) {
        scope.launch {
            val count = (SAMPLE_RATE * 0.24).toInt()
            val left = FloatArray(count)
            val right = FloatArray(count)
            val (lg, rg) = equalPowerGains(pan)
            addDrumVoiceStereo(left, right, voice, gain * 0.65f, lg, rg, Random(voice.midiNote), 0, count)
            val pcm = ShortArray(count * 2)
            for (i in 0 until count) {
                pcm[i * 2] = (tanh(left[i].toDouble()) * 30000.0).toInt().coerceIn(-32767, 32767).toShort()
                pcm[i * 2 + 1] = (tanh(right[i].toDouble()) * 30000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playOneShotStereo(pcm, 240)
        }
    }

    private suspend fun playOneShotStereo(stereoPcm: ShortArray, durationMs: Int) {
        val frames = stereoPcm.size / 2
        val wave = FloatArray(64) { idx ->
            val f = (idx * frames / 64).coerceAtMost(frames - 1)
            (stereoPcm[f * 2] + stereoPcm[f * 2 + 1]) / 65534f
        }
        _waveform.value = wave
        runCatching {
            val track = AudioTrack.Builder()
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
            track.write(stereoPcm, 0, stereoPcm.size)
            track.play()
            kotlinx.coroutines.delay(durationMs.toLong() + 40L)
            track.stop()
            track.release()
        }.onFailure {
            Log.w(TAG, "Stereo one-shot skipped on headless device", it)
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
     * Micro-timing sample shift, Equal-power Stereo Pan, Master Gain, and Clipping telemetry.
     */
    fun renderStepStereoPcm(
        project: MusicProject,
        step: Int,
        sampleCount: Int,
        overrideSlot: PatternSlot? = null,
        sectionOverride: ArrangementSection? = null,
    ): ShortArray {
        val left = FloatArray(sampleCount)
        val right = FloatArray(sampleCount)
        val hasSolo = project.tracks.any { it.solo }
        val rng = Random(step * 997 + project.randomSeed.toInt())
        val targetSlot = overrideSlot ?: project.activePatternSlot
        val activeBank = project.patternBanks.firstOrNull { it.slot == targetSlot }
        val melodicLoopLen = project.sequencerStepCount.coerceIn(16, 64)
        val melodicStep = step % melodicLoopLen
        val sectionEnergy = sectionOverride?.energy ?: 1.0f

        // Detect whether Kick triggers on this step for genuine sidechain ducking
        val kickFiresThisStep = run {
            val drumTrack = project.tracks.firstOrNull { it.type == TrackType.DRUMS && !it.muted }
            if (drumTrack == null) false
            else {
                val rows = activeBank?.rows ?: drumTrack.drumRows
                val kickRow = rows.firstOrNull { it.voice == DrumVoice.KICK && !it.muted }
                kickRow != null && kickRow.detailAt(step % kickRow.steps.size.coerceAtLeast(1)).active
            }
        }
        val scAmount = if (kickFiresThisStep) project.mix.sidechainAmount.coerceIn(0f, 0.9f) else 0f
        _sidechainGainReduction.value = scAmount

        for (track in project.tracks) {
            if (track.muted || (hasSolo && !track.solo) || track.volume <= 0.01f) continue
            if (sectionOverride != null && track.type !in sectionOverride.activeTracks) continue

            val trackVol = track.volume * 0.42f * sectionEnergy
            val (trkLeftGain, trkRightGain) = equalPowerGains(track.pan)

            if (track.type.isPercussive) {
                val rows = if (track.type == TrackType.DRUMS && activeBank != null) activeBank.rows
                else if (activeBank != null) emptyList()
                else track.drumRows
                val rowHasSolo = rows.any { it.solo }
                for (row in rows) {
                    if (row.muted || (rowHasSolo && !row.solo)) continue
                    val len = row.steps.size.coerceAtLeast(1)
                    val detail: DrumStepDetail = row.detailAt(step % len)
                    if (!detail.active) continue
                    if (detail.probability < 100 && rng.nextInt(100) >= detail.probability) continue

                    val accentBoost = if (detail.accent) 1.24f else 1.0f
                    val gain = (detail.velocity * accentBoost * trackVol).coerceIn(0f, 1.35f)
                    val (stepL, stepR) = equalPowerGains((track.pan + detail.pan).coerceIn(-1f, 1f))
                    val ratchets = detail.ratchet.coerceIn(1, 4)

                    // Real micro-timing shift in samples (-25..+25ms).
                    // Positive shifts forward cleanly; negative pulls slightly earlier via envelope phase advance.
                    val rawShiftSamples = (detail.microTimingMs.coerceIn(-25, 25) * SAMPLE_RATE) / 1000
                    val startOffset = rawShiftSamples.coerceIn(0, (sampleCount / 2).coerceAtLeast(1))
                    val availLen = (sampleCount - startOffset).coerceAtLeast(128)
                    val phaseTrim = if (rawShiftSamples < 0) (-rawShiftSamples).coerceAtMost(availLen / 3) else 0

                    if (detail.flam) {
                        val flamOffset = (SAMPLE_RATE * 0.018).toInt().coerceAtMost(availLen / 3)
                        addDrumVoiceStereo(left, right, row.voice, gain * 0.48f, stepL, stepR, rng, startOffset, availLen, phaseTrim)
                        addDrumVoiceStereo(left, right, row.voice, gain, stepL, stepR, rng, (startOffset + flamOffset).coerceAtMost(sampleCount - 1), (availLen - flamOffset).coerceAtLeast(64), phaseTrim)
                    } else if (ratchets > 1) {
                        val subLen = (availLen / ratchets).coerceAtLeast(128)
                        for (r in 0 until ratchets) {
                            val offset = (startOffset + r * subLen).coerceAtMost(sampleCount - 1)
                            addDrumVoiceStereo(left, right, row.voice, gain * (0.72f + 0.28f * r / ratchets), stepL, stepR, rng, offset, subLen, phaseTrim)
                        }
                    } else {
                        addDrumVoiceStereo(left, right, row.voice, gain, stepL, stepR, rng, startOffset, availLen, phaseTrim)
                    }
                }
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
                    val cutoffHz = track.preset.filterCutoffHz.coerceIn(120f, 8000f).toDouble()
                    val lpAlpha = (1.0 - exp(-2.0 * PI * cutoffHz / SAMPLE_RATE)).coerceIn(0.015, 0.99).toFloat()
                    val applySidechain = scAmount > 0.01f && track.type in setOf(
                        TrackType.SUB_BASS,
                        TrackType.MAIN_BASS,
                        TrackType.CHORDS,
                        TrackType.ATMOSPHERIC_PADS,
                        TrackType.MAIN_MELODY,
                        TrackType.ARPEGGIATOR,
                    )
                    for (note in activeNotes) {
                        val freq = MusicTheory.midiToFrequency(note.midiNote)
                        val isTrigger = (melodicStep == note.startStep)
                        var lpState = 0f
                        for (i in 0 until sampleCount) {
                            val t = i.toDouble() / SAMPLE_RATE
                            val attackEnv = if (isTrigger) (i / 90.0).coerceAtMost(1.0) else 1.0
                            val decayEnv = exp(-t * (if (track.type == TrackType.ATMOSPHERIC_PADS) 0.5 else 3.2))
                            val scEnv = if (applySidechain) (1.0 - scAmount * exp(-t * 9.5)).toFloat().coerceIn(0.1f, 1f) else 1f
                            val osc = sampleOsc(track.preset.waveform, freq * t)
                            val rawSample = (osc * attackEnv * decayEnv * note.velocity * note.expression * perNoteGain * scEnv).toFloat()
                            // Real one-pole low-pass filter honoring Synth tab Cutoff Hz
                            lpState += lpAlpha * (rawSample - lpState)
                            left[i] += lpState * trkLeftGain
                            right[i] += lpState * trkRightGain
                        }
                    }
                }
            }
        }

        // Apply stereo Chorus modulation and Feedback Reverb tail
        val reverbMix = project.mix.reverbMix.coerceIn(0f, 0.75f)
        val chorusDepth = project.mix.chorusDepth.coerceIn(0f, 1f)
        val out = ShortArray(sampleCount * 2)
        val masterGain = project.masterGain.coerceIn(0f, 1.5f)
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

            val mixedL: Float
            val mixedR: Float
            if (reverbMix > 0.01f) {
                val wetL = reverbDelayL[reverbWriteL]
                val wetR = reverbDelayR[reverbWriteR]
                val fb = (0.34f + reverbMix * 0.36f).coerceIn(0f, 0.72f)
                reverbDelayL[reverbWriteL] = dryL + wetR * fb
                reverbDelayR[reverbWriteR] = dryR + wetL * fb
                reverbWriteL = (reverbWriteL + 1) % reverbDelayL.size
                reverbWriteR = (reverbWriteR + 1) % reverbDelayR.size

                mixedL = dryL * (1f - reverbMix * 0.32f) + wetL * (reverbMix * 0.52f)
                mixedR = dryR * (1f - reverbMix * 0.32f) + wetR * (reverbMix * 0.52f)
            } else {
                mixedL = dryL
                mixedR = dryR
            }

            val preL = mixedL * drive * masterGain
            val preR = mixedR * drive * masterGain
            val p = max(abs(preL), abs(preR))
            if (p > maxAbs) maxAbs = p
            val limL = tanh(preL.toDouble()).toFloat()
            val limR = tanh(preR.toDouble()).toFloat()
            out[i * 2] = (limL * 30500f).toInt().coerceIn(-32767, 32767).toShort()
            out[i * 2 + 1] = (limR * 30500f).toInt().coerceIn(-32767, 32767).toShort()
        }
        _peakLevel.value = maxAbs.coerceIn(0f, 1.5f)
        _isClipping.value = maxAbs > 1.05f
        return out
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
        val monoBuf = FloatArray(end - startOffset)
        when (voice) {
            DrumVoice.KICK -> {
                var phase = 0.0
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 48.0 + 148.0 * exp(-t * 28.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 14.0) * gain * 1.45).toFloat()
                }
            }
            DrumVoice.SNARE -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 19.0)
                    val body = sin(2.0 * PI * 185.0 * t) * exp(-t * 24.0)
                    monoBuf[k] = ((noise * 0.65 + body * 0.55) * gain).toFloat()
                }
            }
            DrumVoice.CLAP -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val burst = if (t < 0.012 || (t > 0.018 && t < 0.032)) 1.0 else exp(-(t - 0.032).coerceAtLeast(0.0) * 28.0)
                    monoBuf[k] = ((rng.nextDouble() * 2.0 - 1.0) * burst * gain * 0.65).toFloat()
                }
            }
            DrumVoice.HI_HAT -> {
                var prev = 0.0
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev; prev = raw
                    monoBuf[k] = (hp * exp(-t * 48.0) * gain * 0.52).toFloat()
                }
            }
            DrumVoice.OPEN_HAT -> {
                var prev = 0.0
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev; prev = raw
                    monoBuf[k] = (hp * exp(-t * 9.5) * gain * 0.45).toFloat()
                }
            }
            DrumVoice.RIDE, DrumVoice.CRASH -> {
                val decay = if (voice == DrumVoice.CRASH) 4.2 else 11.0
                var prev = 0.0
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev; prev = raw
                    val shimmer = sin(2.0 * PI * 4200.0 * t) * 0.15
                    monoBuf[k] = ((hp * 0.4 + shimmer) * exp(-t * decay) * gain).toFloat()
                }
            }
            DrumVoice.TOM -> {
                var phase = 0.0
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val freq = 95.0 + 110.0 * exp(-t * 18.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    monoBuf[k] = (sin(phase) * exp(-t * 11.0) * gain * 1.1).toFloat()
                }
            }
            DrumVoice.RIM -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val click = sin(2.0 * PI * 1450.0 * t) + 0.5 * sin(2.0 * PI * 720.0 * t)
                    monoBuf[k] = (click * exp(-t * 75.0) * gain * 0.5).toFloat()
                }
            }
            DrumVoice.SHAKER -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    val env = sin((t * 40.0).coerceAtMost(PI)) * exp(-t * 36.0)
                    monoBuf[k] = ((rng.nextDouble() * 2.0 - 1.0) * env * gain * 0.42).toFloat()
                }
            }
            DrumVoice.CONGA -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    monoBuf[k] = (sin(2.0 * PI * (240.0 + 70.0 * exp(-t * 25.0)) * t) * exp(-t * 13.0) * gain * 0.85).toFloat()
                }
            }
            DrumVoice.BONGO -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    monoBuf[k] = (sin(2.0 * PI * (410.0 + 120.0 * exp(-t * 28.0)) * t) * exp(-t * 18.0) * gain * 0.78).toFloat()
                }
            }
            DrumVoice.PERC -> {
                for (k in monoBuf.indices) {
                    val t = (k + phaseTrim).toDouble() / SAMPLE_RATE
                    monoBuf[k] = (sin(2.0 * PI * (560.0 + 180.0 * exp(-t * 32.0)) * t) * exp(-t * 26.0) * gain * 0.68).toFloat()
                }
            }
        }
        for (k in monoBuf.indices) {
            val s = monoBuf[k]
            left[startOffset + k] += s * panL
            right[startOffset + k] += s * panR
        }
    }

    private fun sampleOsc(waveform: OscillatorWaveform, cycles: Double): Double {
        val phase = cycles - kotlin.math.floor(cycles)
        return when (waveform) {
            OscillatorWaveform.SINE -> sin(2.0 * PI * phase)
            OscillatorWaveform.SAW -> 2.0 * phase - 1.0
            OscillatorWaveform.SQUARE -> if (phase < 0.5) 0.75 else -0.75
            OscillatorWaveform.TRIANGLE -> 1.0 - 4.0 * abs(phase - 0.5)
        }
    }

    fun release() {
        stop()
    }
}
