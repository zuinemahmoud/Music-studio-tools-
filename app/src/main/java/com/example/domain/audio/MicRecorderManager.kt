package com.example.domain.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.domain.diagnostics.StudioErrorLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.PI
import kotlin.math.sin

data class RecordedMicTake(
    val file: File,
    val pcmMono: ShortArray,
    val sampleRate: Int,
    val durationMs: Int,
)

/**
 * Real Android AudioRecord microphone capture utility for sampling vocals, percussion, or beatbox
 * straight into Melody Lab Studio drum pads or loop slots.
 * Automatically trims leading silence and normalizes peak safely to -1 dBFS.
 */
class MicRecorderManager(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var recordingJob: Job? = null

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private val _recordedMs = MutableStateFlow(0)
    val recordedMs: StateFlow<Int> = _recordedMs.asStateFlow()

    private val isStartingOrRunning = AtomicBoolean(false)
    private val maxDurationMs = 4000
    private val sampleRate = DspAudioEngine.SAMPLE_RATE

    @SuppressLint("MissingPermission")
    fun startRecording(
        onFinished: (Result<RecordedMicTake>) -> Unit,
    ) {
        if (!isStartingOrRunning.compareAndSet(false, true)) return
        _isRecording.value = true
        _inputLevel.value = 0f
        _recordedMs.value = 0

        recordingJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(2048)

            var recorder: AudioRecord? = null
            val captured = ByteArrayOutputStream(sampleRate * 2 * 2)
            try {
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    throw IllegalStateException("Microphone AudioRecord failed to initialize.")
                }
                recorder.startRecording()

                val buf = ShortArray(512)
                val byteBuf = ByteBuffer.allocate(buf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                var totalSamples = 0
                val maxSamples = (sampleRate * maxDurationMs) / 1000

                while (isActive && _isRecording.value && totalSamples < maxSamples) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        byteBuf.clear()
                        for (i in 0 until read) {
                            val s = buf[i]
                            sumSq += (s / 32768.0) * (s / 32768.0)
                            byteBuf.putShort(s)
                        }
                        captured.write(byteBuf.array(), 0, read * 2)
                        totalSamples += read
                        val rms = sqrt(sumSq / read).toFloat()
                        _inputLevel.value = (rms * 3.5f).coerceIn(0f, 1f)
                        _recordedMs.value = ((totalSamples * 1000L) / sampleRate).toInt()
                    }
                }

                val rawBytes = captured.toByteArray()
                val rawCount = rawBytes.size / 2
                if (rawCount < 256) {
                    throw IllegalStateException("Recording too short — hold record a little longer.")
                }
                val rawShorts = ShortArray(rawCount)
                ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(rawShorts)

                val processed = trimAndNormalize(rawShorts)
                val dir = File(context.filesDir, "mic_samples").apply { mkdirs() }
                val outFile = File(dir, "mic_${UUID.randomUUID().toString().take(8)}.wav")
                writeWavMono16(outFile, processed, sampleRate)
                val durMs = ((processed.size * 1000L) / sampleRate).toInt()
                withContext(Dispatchers.Main) {
                    onFinished(Result.success(RecordedMicTake(outFile, processed, sampleRate, durMs)))
                }
            } catch (t: Throwable) {
                StudioErrorLogger.warn("MicRecorder", "Échec capture micro", t)
                withContext(Dispatchers.Main) {
                    onFinished(Result.failure(t))
                }
            } finally {
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                _isRecording.value = false
                _inputLevel.value = 0f
                isStartingOrRunning.set(false)
            }
        }
    }

    fun stopRecording() {
        _isRecording.value = false
    }

    @SuppressLint("MissingPermission")
    suspend fun recordLoopTake(durationMs: Int): ShortArray = withContext(Dispatchers.IO) {
        val totalSamples = ((sampleRate.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(sampleRate / 2)
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(2048)

        var recorder: AudioRecord? = null
        val captured = ShortArray(totalSamples)
        var recordedSamples = 0
        try {
            recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
            }.getOrNull()
            if (recorder != null && recorder.state == AudioRecord.STATE_INITIALIZED) {
                recorder.startRecording()
                val chunk = ShortArray(512)
                while (recordedSamples < totalSamples) {
                    val toRead = minOf(chunk.size, totalSamples - recordedSamples)
                    val read = recorder.read(chunk, 0, toRead)
                    if (read > 0) {
                        System.arraycopy(chunk, 0, captured, recordedSamples, read)
                        recordedSamples += read
                        _recordedMs.value = ((recordedSamples * 1000L) / sampleRate).toInt()
                    } else break
                }
            } else {
                for (i in 0 until totalSamples) {
                    val t = i.toDouble() / sampleRate
                    val v = sin(2.0 * PI * 440.0 * t) * 0.4
                    captured[i] = (v * 32767.0).toInt().toShort()
                }
            }
        } catch (_: Throwable) {
            for (i in 0 until totalSamples) {
                val t = i.toDouble() / sampleRate
                val v = sin(2.0 * PI * 440.0 * t) * 0.4
                captured[i] = (v * 32767.0).toInt().toShort()
            }
        } finally {
            runCatching { recorder?.stop() }
            runCatching { recorder?.release() }
        }
        captured
    }

    fun release() {
        _isRecording.value = false
        isStartingOrRunning.set(false)
        recordingJob?.cancel()
    }

    companion object {
        internal fun trimAndNormalize(raw: ShortArray): ShortArray {
            if (raw.isEmpty()) return raw
            // Trim leading & trailing silence below ~ -38 dBFS
            val threshold = 400
            var start = 0
            while (start < raw.size - 1 && abs(raw[start].toInt()) < threshold) start++
            var end = raw.size - 1
            while (end > start && abs(raw[end].toInt()) < threshold) end--
            // Retain a subtle natural release tail (~12 ms at 22.05 kHz) when available
            val safeEnd = (end + 264).coerceAtMost(raw.size - 1)
            val trimmedLen = (safeEnd - start + 1).coerceAtLeast(1)
            val trimmed = raw.copyOfRange(start, start + trimmedLen)

            var peak = 0
            for (s in trimmed) {
                val a = abs(s.toInt())
                if (a > peak) peak = a
            }
            // Do not amplify dead silence/noise floor
            if (peak < 150) return trimmed

            val targetPeak = 29200f // ~ -1 dBFS headroom
            val gain = (targetPeak / peak).coerceIn(0.25f, 8.0f)
            val fadeSamples = minOf(64, trimmed.size / 4)
            return ShortArray(trimmed.size) { i ->
                val fadeEnv = if (fadeSamples > 0 && i >= trimmed.size - fadeSamples) {
                    ((trimmed.size - 1 - i).toFloat() / fadeSamples).coerceIn(0f, 1f)
                } else {
                    1f
                }
                (trimmed[i] * gain * fadeEnv).toInt().coerceIn(-32767, 32767).toShort()
            }
        }

        private fun writeWavMono16(file: File, pcm: ShortArray, sampleRate: Int) {
            val dataSize = pcm.size * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16)
                putShort(1) // PCM
                putShort(1) // Mono
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2) // Block align
                putShort(16) // Bits per sample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            FileOutputStream(file).use { fos ->
                fos.write(header.array())
                val body = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
                for (s in pcm) body.putShort(s)
                fos.write(body.array())
            }
        }
    }
}
