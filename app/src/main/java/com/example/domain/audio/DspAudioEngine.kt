package com.example.domain.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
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
 * Lightweight, real-time PCM 16-bit DSP Synthesizer & 16-Step Sequencer.
 * Zero external audio assets needed: generates clean analog-inspired waveforms,
 * drum hits, and live oscilloscope telemetry strictly on device.
 */
class DspAudioEngine {
    companion object {
        const val SAMPLE_RATE = 22050 // Optimal balance for 4 GB RAM & zero audio glitching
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
                Log.w(TAG, "AudioTrack unavailable on this host; running silent clock", it)
            }.getOrNull()

            runCatching { audioTrack?.play() }

            var step = 0
            try {
                while (isActive && _isPlaying.value) {
                    val p = activeProject ?: break
                    _currentStep.value = step
                    val stepDurationSec = (60.0 / p.bpm.coerceIn(60, 200)) / 4.0
                    val swingFactor = if (step % 2 == 1) 1.0 + (p.swing * 0.35) else 1.0 - (p.swing * 0.35)
                    val samplesInStep = (SAMPLE_RATE * stepDurationSec * swingFactor).toInt().coerceAtLeast(512)
                    val pcm = renderStepPcm(p, step, samplesInStep)

                    // Downsample waveform for smooth oscilloscope Canvas
                    val wave = FloatArray(64)
                    val stride = (pcm.size / 64).coerceAtLeast(1)
                    for (i in 0 until 64) {
                        val idx = (i * stride).coerceAtMost(pcm.lastIndex)
                        wave[i] = pcm[idx] / 32767f
                    }
                    _waveform.value = wave

                    if (audioTrack != null) {
                        runCatching { audioTrack.write(pcm, 0, pcm.size) }
                    } else {
                        kotlinx.coroutines.delay((stepDurationSec * 1000).toLong())
                    }
                    step = (step + 1) % 16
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
            val wave = FloatArray(64) { idx -> pcm[(idx * count / 64).coerceAtMost(pcm.lastIndex)] / 32767f }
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
                Log.w(TAG, "Audition skipped on headless audio device", it)
            }
        }
    }

    fun renderStepPcm(project: MusicProject, step: Int, sampleCount: Int): ShortArray {
        val mix = FloatArray(sampleCount)
        val hasSolo = project.tracks.any { it.solo }
        val rng = Random(step * 997 + project.randomSeed.toInt())

        for (track in project.tracks) {
            if (track.muted || (hasSolo && !track.solo) || track.volume <= 0.01f) continue
            val trackVol = track.volume * 0.42f

            if (track.type.isPercussive) {
                for (row in track.drumRows) {
                    if (row.steps.getOrElse(step) { false }) {
                        val vel = row.accentVelocity.getOrElse(step) { 0.8f }
                        addDrumVoice(mix, row.voice, vel * trackVol, rng)
                    }
                }
            } else {
                // Find notes sounding during this step
                val activeNotes = track.notes.filter { n ->
                    val end = n.startStep + n.durationSteps
                    step in n.startStep until end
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
                        val isTrigger = (step == note.startStep)
                        for (i in 0 until sampleCount) {
                            val t = i.toDouble() / SAMPLE_RATE
                            val attackEnv = if (isTrigger) (i / 90.0).coerceAtMost(1.0) else 1.0
                            val decayEnv = exp(-t * (if (track.type == TrackType.ATMOSPHERIC_PADS) 0.5 else 3.2))
                            val osc = sampleOsc(track.preset.waveform, freq * t)
                            mix[i] += (osc * attackEnv * decayEnv * note.velocity * perNoteGain).toFloat()
                        }
                    }
                }
            }
        }

        // Master soft-clip limiter to prevent harsh digital clipping
        val out = ShortArray(sampleCount)
        val drive = 1.0f + project.mastering.warmSaturation
        for (i in 0 until sampleCount) {
            val limited = tanh((mix[i] * drive).toDouble()).toFloat()
            out[i] = (limited * 30500f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun addDrumVoice(mix: FloatArray, voice: DrumVoice, gain: Float, rng: Random) {
        val len = mix.size
        when (voice) {
            DrumVoice.KICK -> {
                var phase = 0.0
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val freq = 48.0 + 145.0 * exp(-t * 28.0)
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = exp(-t * 14.0)
                    mix[i] += (sin(phase) * env * gain * 1.45).toFloat()
                }
            }
            DrumVoice.SNARE -> {
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 19.0)
                    val body = sin(2.0 * PI * 185.0 * t) * exp(-t * 24.0)
                    mix[i] += ((noise * 0.65 + body * 0.55) * gain).toFloat()
                }
            }
            DrumVoice.HI_HAT -> {
                var prev = 0.0
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val raw = rng.nextDouble() * 2.0 - 1.0
                    val hp = raw - prev
                    prev = raw
                    mix[i] += (hp * exp(-t * 42.0) * gain * 0.55).toFloat()
                }
            }
            DrumVoice.PERC -> {
                for (i in 0 until len) {
                    val t = i.toDouble() / SAMPLE_RATE
                    val tone = sin(2.0 * PI * (340.0 + 180.0 * exp(-t * 32.0)) * t)
                    mix[i] += (tone * exp(-t * 26.0) * gain * 0.72).toFloat()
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
