package com.example.domain.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext

data class DecodedPcmAudio(
    val pcmMono: ShortArray,
    val sampleRate: Int,
    val channels: Int,
    val durationSec: Double,
    val truncated: Boolean,
)

/**
 * Real offline audio file decoder using Android's zero-permission SAF URI
 * + [MediaExtractor] + [MediaCodec].
 * Decodes WAV/MP3/AAC/M4A/OGG/FLAC into normalized 16-bit mono PCM for analysis.
 * Strictly capped to avoid OOM on modest Android devices (max ~30 seconds).
 */
object AudioFileDecoder {

    private const val MAX_DURATION_SEC = 30.0
    private const val TIMEOUT_US = 10_000L

    fun computeWaveformPeaks(pcm: ShortArray, buckets: Int = 48): List<Float> {
        if (pcm.isEmpty() || buckets <= 0) return emptyList()
        val step = (pcm.size.toFloat() / buckets).coerceAtLeast(1f)
        val peaks = MutableList(buckets) { idx ->
            val start = (idx * step).toInt().coerceIn(0, pcm.size - 1)
            val end = ((idx + 1) * step).toInt().coerceIn(start + 1, pcm.size)
            var maxAbs = 0
            for (i in start until end) {
                val v = kotlin.math.abs(pcm[i].toInt())
                if (v > maxAbs) maxAbs = v
            }
            (maxAbs / 32768f).coerceIn(0.02f, 1f)
        }
        return peaks
    }

    suspend fun decodeUriToMonoPcm(
        context: Context,
        uri: Uri,
        maxDurationSec: Double = MAX_DURATION_SEC,
    ): Result<DecodedPcmAudio> = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                return@withContext Result.failure(IllegalArgumentException("No supported audio track found in the selected file."))
            }

            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
            val channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1
            val maxSamples = (sampleRate * maxDurationSec.coerceIn(2.0, 60.0)).toInt()

            extractor.selectTrack(audioTrackIndex)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val monoStream = ByteArrayOutputStream()
            var sawInputEos = false
            var sawOutputEos = false
            var decodedFrames = 0
            var truncated = false

            while (!sawOutputEos && decodedFrames < maxSamples && coroutineContext.isActive) {
                if (!sawInputEos) {
                    val inIdx = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inIdx >= 0) {
                        val inBuf: ByteBuffer = codec.getInputBuffer(inIdx) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawInputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outIdx >= 0) {
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        sawOutputEos = true
                    }
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val chunk = ByteArray(info.size)
                        outBuf.get(chunk)
                        val sb = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val totalShorts = sb.remaining()
                        val framesInChunk = totalShorts / channelCount.coerceAtLeast(1)
                        val outBb = ByteBuffer.allocate(framesInChunk * 2).order(ByteOrder.LITTLE_ENDIAN)
                        for (f in 0 until framesInChunk) {
                            if (decodedFrames >= maxSamples) {
                                truncated = true
                                break
                            }
                            var sum = 0
                            for (c in 0 until channelCount.coerceAtLeast(1)) {
                                if (sb.hasRemaining()) sum += sb.get().toInt()
                            }
                            val avg = (sum / channelCount.coerceAtLeast(1)).coerceIn(-32768, 32767).toShort()
                            outBb.putShort(avg)
                            decodedFrames++
                        }
                        monoStream.write(outBb.array(), 0, (outBb.position()))
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                }
            }

            val rawBytes = monoStream.toByteArray()
            val outShortBuf = ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
            val mono = ShortArray(outShortBuf.remaining())
            outShortBuf.get(mono)

            if (mono.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Audio decoder produced 0 PCM samples."))
            }

            Result.success(
                DecodedPcmAudio(
                    pcmMono = mono,
                    sampleRate = sampleRate,
                    channels = channelCount,
                    durationSec = mono.size.toDouble() / sampleRate.toDouble(),
                    truncated = truncated,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
