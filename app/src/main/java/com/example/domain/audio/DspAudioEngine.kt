package com.example.domain.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.MusicProject
import com.example.domain.model.OscillatorWaveform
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
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Upgraded V2 real-time PCM 16-bit DSP Synthesizer & 16/32/64-Step Sequencer.
 * Supports 13 synthesized drum voices + per-step Velocity, Probability, Ratchet (1..4),
 * Flam, Accent, Oscillator Waveforms, and live oscilloscope telemetry.
 */
class DspAudioEngine {
    companion object {
        const val SAMPLE_RATE = 22050
        private const val TAG = "DspAudioEngine"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentStep = MutableStateFlow(0)
    val currentStep: StateFlow<Int> = _currentStep.asStateFlow()

    private val _waveform = MutableStateFlow(FloatArray(64) { 0f })
    val waveform: StateFlow<FloatArray> = _waveform.asStateFlow()

    private var activeProject: MusicProject? = null

    fun updateProject(project: MusicProject) {
        activeProject = project
    }

    fun start(project: MusicProject) {
        activeProject = project
        if (_isPlaying.value) return
        _isPlaying.value = true
        playbackJob = scope.launch {
            val minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048)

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
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.onFailure {
                Log.w(TAG, "AudioTrack unavailable on host; running silent clock", it)
            }.getOrNull()

            runCatching { audioTrack?.play() }

            var step = 0
            try {
                while (isActive && _isPlaying.value) {
                    val p = activeProject ?: break
                    val totalSteps = p.sequencerStepCount.coerceIn(16, 64)
                    if (step >= totalSteps) step = 0
                    _currentStep.value = step

                    val stepDurationSec = (60.0 / p.bpm.coerceIn(60, 200)) / 4.0
                    val swingFactor = if (step % 2 == 1) 1.0 + (p.swing * 0.35) else 1.0 - (p.swing * 0.35)
                    val samplesInStep = (SAMPLE_RATE * stepDurationSec * swingFactor).toInt().coerceAtLeast(512)
                    val pcm = renderStepPcm(p, step, samplesInStep)

                    val wave = FloatArray(64)
                    val stride = (pcm.size / 64).coerceAtLeast(1)
                    for (i in 0 until 64) {
                        wave[i] = pcm[(i * stride).coerceAtMost(pcm.lastIndex)] / 32767f
                    }
                    _waveform.value = wave

                    if (audioTrack != null) {
                        runCatching { audioTrack.write(pcm, 0, pcm.size) }
                    } else {
                        kotlinx.coroutines.delay((stepDurationSec * 1000).toLong())
                    }
                    step = (step + 1) % totalSteps
                }
            } finally {
                runCatching { audioTrack?.stop() }
                runCatching { audioTrack?.release() }
                _isPlaying.value = false
                _currentStep.value = 0
                _waveform.value = FloatArray(64) { 0f }
            }
        }
    }

    fun stop() {
        _isPlaying.value = false
        playbackJob?.cancel()
        playbackJob = null
    }

    fun auditionNote(midiNote: Int, waveform: OscillatorWaveform, durationMs: Int = 260, volume: Float = 0.55f) {
        scope.launch {
            val count = (SAMPLE_RATE * (durationMs / 1000.0)).toInt().coerceAtLeast(256)
            val freq = MusicTheory.midiToFrequency(midiNote)
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = (1.0 - i.toDouble() / count).coerceAtLeast(0.0) * (i.toDouble() / 120.0).coerceAtMost(1.0)
                val s = sampleOsc(waveform, freq * t) * env * volume
                pcm[i] = (tanh(s) * 28000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playOneShot(pcm, durationMs)
        }
    }

    fun auditionDrum(voice: DrumVoice, gain: Float = 0.85f) {
        scope.launch {
            val count = (SAMPLE_RATE * 0.24).toInt()
            val mix = FloatArray(count)
            addDrumVoice(mix, voice, gain * 0.65f, Random(voice.midiNote), startOffset = 0, len = count)
            val pcm = ShortArray(count) { i -> (tanh(mix[i].toDouble()) * 30000.0).toInt().coerceIn(-32767, 32767).toShort() }
            playOneShot(pcm, 240)
        }
    }

    private suspend fun playOneShot(pcm: ShortArray, durationMs: Int) {
        val wave = FloatArray(64) { idx -> pcm[(idx * pcm.size / 64).coerceAtMost(pcm.lastIndex)] / 32767f }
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
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            kotlinx.coroutines.delay(durationMs.toLong() + 40L)
            track.stop()
            track.release()
        }.onFailure {
            Log.w(TAG, "One-shot skipped on headless device", it)
        }
    }

    fun renderStepPcm(project: MusicProject, step: Int, sampleCount: Int): ShortArray {
        val mix = FloatArray(sampleCount)
        val hasSolo = project.tracks.any { it.solo }
        val rng = Random(step * 997 + project.randomSeed.toInt())

        // Resolve active drum pattern bank (A/B/C/D)
        val activeBank = project.patternBanks.firstOrNull { it.slot == project.activePatternSlot }
        val melodicStep = step % 16

        for (track in project.tracks) {
            if (track.muted || (hasSolo && !track.solo) || track.volume <= 0.01f) continue
            val trackVol = track.volume * 0.42f

            if (track.type.isPercussive) {
                val rows = if (track.type == TrackType.DRUMS && activeBank != null) activeBank.rows else if (activeBank != null) emptyList() else track.drumRows
                val rowHasSolo = rows.any { it.solo }
                for (row in rows) {
                    if (row.muted || (rowHasSolo && !row.solo)) continue
                    val len = row.steps.size.coerceAtLeast(1)
                    val detail: DrumStepDetail = row.detailAt(step % len)
                    if (!detail.active) continue
                    // Probability gate (0..100%)
                    if (detail.probability < 100 && rng.nextInt(100) >= detail.probability) continue

                    val accentBoost = if (detail.accent) 1.22f else 1.0f
                    val gain = (detail.velocity * accentBoost * trackVol).coerceIn(0f, 1.2f)
                    val ratchets = detail.ratchet.coerceIn(1, 4)

                    if (detail.flam) {
                        val flamOffset = (SAMPLE_RATE * 0.018).toInt().coerceAtMost(sampleCount / 3)
                        addDrumVoice(mix, row.voice, gain * 0.48f, rng, 0, sampleCount - 0)
                        addDrumVoice(mix, row.voice, gain, rng, flamOffset, sampleCount - flamOffset)
                    } else if (ratchets > 1) {
                        val subLen = (sampleCount / ratchets).coerceAtLeast(128)
                        for (r in 0 until ratchets) {
                            val offset = r * subLen
                            addDrumVoice(mix, row.voice, gain * (0.75f + 0.25f * r / ratchets), rng, offset, subLen)
                        }
                    } else {
                        addDrumVoice(mix, row.voice, gain, rng, 0, sampleCount)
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
                    for (note in activeNotes) {
                        val freq = MusicTheory.midiToFrequency(note.midiNote)
                        val isTrigger = (melodicStep == note.startStep)
                        for (i in 0 until sampleCount) {
                            val t = i.toDouble() / SAMPLE_RATE
                            val attackEnv = if (isTrigger) (i / 90.0).coerceAtMost(1.0) else 1.0
                            val decayEnv = exp(-t * (if (track.type == TrackType.ATMOSPHERIC_PADS) 0.5 else 3.2))
                            val osc = sampleOsc(track.preset.waveform, freq * t)
                            mix[i] += (osc * attackEnv * decayEnv * note.velocity * note.expression * perNoteGain).toFloat()
                        }
                    }
                }
            }
        }

        val out = ShortArray(sampleCount)
        val drive = 1.0f + project.mastering.warmSaturation + project.mix.distortionDrive
        for (i in 0 until sampleCount) {
            val limited = tanh((mix[i] * drive).toDouble()).toFloat()
            out[i] = (limited * 30500f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun addDrumVoice(
        mix: FloatArray,
        voice: DrumVoice,
        gain: Float,
        rng: Random,
        startOffset: Int,
        len: Int,
    ) {
        val end = (startOffset + len).coerceAtMost(mix.size)
        if (startOffset >= end) return
        when (voice) {
            DrumVoice.KICK -> {
                var phase = 0.0
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val freq = 48.0 + 148.0 * exp(-t * 28.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    mix[i] += (sin(phase) * exp(-t * 14.0) * gain * 1.45).toFloat()
                }
            }
            DrumVoice.SNARE -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 19.0)
                    val body = sin(2.0 * PI * 185.0 * t) * exp(-t * 24.0)
                    mix[i] += ((noise * 0.65 + body * 0.55) * gain).toFloat()
                }
            }
            DrumVoice.CLAP -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val burst = if (t < 0.012 || (t > 0.018 && t < 0.032)) 1.0 else exp(-(t - 0.032).coerceAtLeast(0.0) * 28.0)
                    val noise = rng.nextDouble() * 2.0 - 1.0
                    mix[i] += (noise * burst * gain * 0.65).toFloat()
                }
            }
            DrumVoice.HI_HAT -> {
                var prev = 0.0
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev
                    prev = raw
                    mix[i] += (hp * exp(-t * 48.0) * gain * 0.52).toFloat()
                }
            }
            DrumVoice.OPEN_HAT -> {
                var prev = 0.0
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev
                    prev = raw
                    mix[i] += (hp * exp(-t * 9.5) * gain * 0.45).toFloat()
                }
            }
            DrumVoice.RIDE, DrumVoice.CRASH -> {
                val decay = if (voice == DrumVoice.CRASH) 4.2 else 11.0
                var prev = 0.0
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev
                    prev = raw
                    val shimmer = sin(2.0 * PI * 4200.0 * t) * 0.15
                    mix[i] += ((hp * 0.4 + shimmer) * exp(-t * decay) * gain).toFloat()
                }
            }
            DrumVoice.TOM -> {
                var phase = 0.0
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val freq = 95.0 + 110.0 * exp(-t * 18.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    mix[i] += (sin(phase) * exp(-t * 11.0) * gain * 1.1).toFloat()
                }
            }
            DrumVoice.RIM -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val click = sin(2.0 * PI * 1450.0 * t) + 0.5 * sin(2.0 * PI * 720.0 * t)
                    mix[i] += (click * exp(-t * 75.0) * gain * 0.5).toFloat()
                }
            }
            DrumVoice.SHAKER -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    val env = sin((t * 40.0).coerceAtMost(PI)) * exp(-t * 36.0)
                    mix[i] += ((rng.nextDouble() * 2.0 - 1.0) * env * gain * 0.42).toFloat()
                }
            }
            DrumVoice.CONGA -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    mix[i] += (sin(2.0 * PI * (240.0 + 70.0 * exp(-t * 25.0)) * t) * exp(-t * 13.0) * gain * 0.85).toFloat()
                }
            }
            DrumVoice.BONGO -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    mix[i] += (sin(2.0 * PI * (410.0 + 120.0 * exp(-t * 28.0)) * t) * exp(-t * 18.0) * gain * 0.78).toFloat()
                }
            }
            DrumVoice.PERC -> {
                for (i in startOffset until end) {
                    val t = (i - startOffset).toDouble() / SAMPLE_RATE
                    mix[i] += (sin(2.0 * PI * (560.0 + 180.0 * exp(-t * 32.0)) * t) * exp(-t * 26.0) * gain * 0.68).toFloat()
                }
            }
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
