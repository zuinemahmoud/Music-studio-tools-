package com.example.domain.audio

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.model.ArrangeBlockKind
import com.example.domain.model.AudioLoopClip
import com.example.domain.model.MusicProject
import com.example.domain.model.NoteEvent
import com.example.domain.model.SongSampleClock
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.roundToInt

data class ImportedArrangeAudioAsset(
    val clip: AudioLoopClip,
    val pcmLeft: ShortArray,
    val pcmRight: ShortArray,
    val sampleRate: Int,
    val bars: Int,
    val detectedBpm: Int,
)

data class ImportedArrangeMidiAsset(
    val label: String,
    val notes: List<NoteEvent>,
    val lengthSteps: Int,
    val detectedBpm: Int?,
)

/**
 * Tempo-aligned importer for external WAV, MP3 (via MediaExtractor/MediaCodec), and MIDI (.mid)
 * files dropped onto the Arrangeur timeline.
 */
object ArrangeAudioAndMidiImporter {

    fun parseWavPcmBytes(bytes: ByteArray): Result<DecodedPcmAudio> = runCatching {
        require(bytes.size >= 44) { "Fichier WAV trop court." }
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        require(riff == "RIFF" && wave == "WAVE") { "En-tête RIFF/WAVE invalide." }

        var offset = 12
        var audioFormat = 1
        var channels = 1
        var sampleRate = 44100
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            val payloadStart = offset + 8
            if (chunkSize < 0 || payloadStart + chunkSize > bytes.size) break
            when (chunkId) {
                "fmt " -> if (chunkSize >= 16) {
                    val bb = ByteBuffer.wrap(bytes, payloadStart, chunkSize).order(ByteOrder.LITTLE_ENDIAN)
                    audioFormat = bb.short.toInt() and 0xFFFF
                    channels = bb.short.toInt().coerceIn(1, 8)
                    sampleRate = bb.int.coerceIn(8000, 192000)
                    bb.int // byteRate
                    bb.short // blockAlign
                    bitsPerSample = bb.short.toInt() and 0xFFFF
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataSize = chunkSize
                    break
                }
            }
            offset = payloadStart + chunkSize + (chunkSize and 1)
        }

        require(dataOffset >= 0 && dataSize > 0) { "Aucune donnée audio PCM trouvée dans le WAV." }
        require(audioFormat == 1 || audioFormat == 3) { "Format WAV non supporté ($audioFormat)." }

        val bytesPerSample = (bitsPerSample / 8).coerceAtLeast(1)
        val frameBytes = bytesPerSample * channels
        val totalFrames = (dataSize / frameBytes).coerceAtMost(sampleRate * 60)
        val mono = ShortArray(totalFrames)
        val bb = ByteBuffer.wrap(bytes, dataOffset, totalFrames * frameBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (f in 0 until totalFrames) {
            var acc = 0.0
            for (c in 0 until channels) {
                val sampleNorm = when {
                    audioFormat == 3 && bitsPerSample == 32 -> bb.float.toDouble().coerceIn(-1.0, 1.0)
                    bitsPerSample == 8 -> (((bb.get().toInt() and 0xFF) - 128) / 128.0)
                    bitsPerSample == 24 -> {
                        val b0 = bb.get().toInt() and 0xFF
                        val b1 = bb.get().toInt() and 0xFF
                        val b2 = bb.get().toInt()
                        val v = b0 or (b1 shl 8) or (b2 shl 16)
                        v / 8388608.0
                    }
                    bitsPerSample == 32 -> (bb.int / 2147483648.0)
                    else -> (bb.short / 32768.0)
                }
                acc += sampleNorm
            }
            mono[f] = ((acc / channels) * 32767.0).roundToInt().coerceIn(-32768, 32767).toShort()
        }

        DecodedPcmAudio(
            pcmMono = mono,
            sampleRate = sampleRate,
            channels = channels,
            durationSec = mono.size.toDouble() / sampleRate.toDouble(),
            truncated = (dataSize / frameBytes) > totalFrames,
        )
    }

    fun computeAlignedBars(
        durationSec: Double,
        projectBpm: Int,
        timeSignatureNumerator: Int,
    ): Int {
        val barSec = (60.0 * timeSignatureNumerator.coerceIn(2, 12)) /
            projectBpm.coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM).toDouble()
        if (barSec <= 0.0) return 4
        val rawBars = (durationSec / barSec).roundToInt().coerceIn(1, 32)
        return rawBars
    }

    fun buildAudioAssetFromPcm(
        label: String,
        decoded: DecodedPcmAudio,
        projectBpm: Int,
        timeSignatureNumerator: Int,
        outFilePath: String,
    ): ImportedArrangeAudioAsset {
        val report = runCatching {
            AudioToMidiAnalyzer.analyzeFullReport(
                pcm = decoded.pcmMono,
                sampleRate = decoded.sampleRate,
                fallbackBpm = projectBpm,
                maxSteps = 32,
            )
        }.getOrNull()
        val detectedBpm = (report?.detectedBpm ?: projectBpm).coerceIn(MusicProject.MIN_BPM, MusicProject.MAX_BPM)
        val bars = computeAlignedBars(decoded.durationSec, projectBpm, timeSignatureNumerator)
        val clipId = "imp_${UUID.randomUUID().toString().take(8)}"
        val cleanName = label.substringBeforeLast('.').take(32).ifBlank { "Audio Import" }
        val clip = AudioLoopClip(
            id = clipId,
            label = cleanName,
            filePath = outFilePath,
            bars = bars,
            recordedBpm = detectedBpm,
            sampleRate = decoded.sampleRate,
            volume = 0.95f,
            muted = false,
            name = cleanName,
        )
        return ImportedArrangeAudioAsset(
            clip = clip,
            pcmLeft = decoded.pcmMono,
            pcmRight = decoded.pcmMono,
            sampleRate = decoded.sampleRate,
            bars = bars,
            detectedBpm = detectedBpm,
        )
    }

    fun parseMidiForArrangeBlock(
        label: String,
        bytes: ByteArray,
        stepsPerBar: Int,
    ): Result<ImportedArrangeMidiAsset> {
        return MidiFileImporter.parseMidiBytes(bytes, targetStepCount = 64).map { parsed ->
            val maxStep = (parsed.notes.maxOfOrNull { it.startStep + it.durationSteps } ?: 16).coerceAtLeast(16)
            val bars = ((maxStep + stepsPerBar - 1) / stepsPerBar).coerceIn(1, 16)
            val alignedLen = bars * stepsPerBar
            ImportedArrangeMidiAsset(
                label = label.substringBeforeLast('.').take(28).ifBlank { "MIDI Import" },
                notes = parsed.notes,
                lengthSteps = alignedLen,
                detectedBpm = parsed.detectedBpm,
            )
        }
    }

    suspend fun decodeExternalAudioUri(
        context: Context,
        uri: Uri,
        displayName: String,
        projectBpm: Int,
        timeSignatureNumerator: Int,
    ): Result<ImportedArrangeAudioAsset> {
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        }.getOrNull()

        val decodedResult = if (rawBytes != null && rawBytes.size >= 44 &&
            String(rawBytes, 0, 4, Charsets.US_ASCII) == "RIFF"
        ) {
            parseWavPcmBytes(rawBytes)
        } else {
            AudioFileDecoder.decodeUriToMonoPcm(context, uri, maxDurationSec = 60.0)
        }

        return decodedResult.map { decoded ->
            val cacheDir = File(context.filesDir, "arrange_imports").apply { mkdirs() }
            val safeFile = File(cacheDir, "clip_${UUID.randomUUID().toString().take(8)}.pcm")
            val asset = buildAudioAssetFromPcm(
                label = displayName,
                decoded = decoded,
                projectBpm = projectBpm,
                timeSignatureNumerator = timeSignatureNumerator,
                outFilePath = uri.toString().ifBlank { safeFile.absolutePath },
            )
            DspAudioEngine.registerAudioLoop(
                id = asset.clip.id,
                left = asset.pcmLeft,
                right = asset.pcmRight,
                sampleRate = asset.sampleRate,
            )
            asset
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        return queried ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Import"
    }

    fun detectAudioBpmMismatchMessage(
        project: MusicProject,
        isFrench: Boolean,
    ): String? {
        val fixedAudioBlocks = project.arrangeBlocks.filter { blk ->
            blk.kind == ArrangeBlockKind.AUDIO && !blk.muted
        }
        val clips = project.audioLoopClips
        val mismatchedBpms = buildSet {
            fixedAudioBlocks.forEach { blk ->
                val clipBpm = blk.originalBpm
                    ?: clips.firstOrNull { it.id == blk.sourceClipId }?.recordedBpm
                if (clipBpm != null && clipBpm != project.bpm) add(clipBpm)
            }
            if (fixedAudioBlocks.isEmpty()) {
                clips.filter { !it.muted && it.recordedBpm != project.bpm }.forEach { add(it.recordedBpm) }
            }
        }
        if (mismatchedBpms.isEmpty()) return null
        val origDesc = mismatchedBpms.sorted().joinToString("/")
        return if (isFrench) {
            "BPM ${project.bpm} : patterns et MIDI suivent le tempo, mais ${fixedAudioBlocks.size.coerceAtLeast(clips.size)} prise(s) audio restent à ${origDesc} BPM (non étirables automatiquement)."
        } else {
            "BPM ${project.bpm}: patterns & MIDI follow tempo, while ${fixedAudioBlocks.size.coerceAtLeast(clips.size)} audio take(s) remain at original ${origDesc} BPM (fixed audio)."
        }
    }
}
