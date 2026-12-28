package com.example.domain.audio

import android.content.Context
import com.example.domain.model.MusicProject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest

data class ExportArtifact(
    val format: String,
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val sha256: String,
)

/**
 * Generates real Standard MIDI Files (.mid, Format 1) and real PCM WAV (.wav) audio files
 * inside the app's private exports directory (zero storage permissions required).
 */
object AudioAndMidiExporter {

    private fun exportsDir(context: Context): File {
        return File(context.filesDir, "exports").apply { mkdirs() }
    }

    fun exportMidi(context: Context, project: MusicProject): ExportArtifact {
        val bytes = buildMidiBytes(project)
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val outFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}.mid")
        outFile.writeBytes(bytes)
        return ExportArtifact(
            format = "MIDI (.mid)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(bytes),
        )
    }

    fun exportTranscribedNotesMidi(
        context: Context,
        notes: List<com.example.domain.model.TranscribedMidiNote>,
        bpm: Int,
        label: String = "audio_to_midi",
    ): ExportArtifact {
        val bytes = buildTranscribedMidiBytes(notes, bpm)
        val safeName = label.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "audio_to_midi" }
        val outFile = File(exportsDir(context), "${safeName}_mono.mid")
        outFile.writeBytes(bytes)
        return ExportArtifact(
            format = "Audio-to-MIDI (.mid)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(bytes),
        )
    }

    fun buildTranscribedMidiBytes(
        notes: List<com.example.domain.model.TranscribedMidiNote>,
        bpm: Int,
    ): ByteArray {
        val ppq = 480
        val ticksPerStep = ppq / 4
        val usPerQuarter = 60_000_000 / bpm.coerceIn(60, 200)
        val tempoBytes = ByteArrayOutputStream()
        writeVarLen(tempoBytes, 0)
        tempoBytes.write(
            byteArrayOf(
                0xFF.toByte(), 0x51, 0x03,
                ((usPerQuarter shr 16) and 0xFF).toByte(),
                ((usPerQuarter shr 8) and 0xFF).toByte(),
                (usPerQuarter and 0xFF).toByte(),
            )
        )
        writeVarLen(tempoBytes, 0)
        tempoBytes.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))

        data class Ev(val tick: Int, val order: Int, val data: ByteArray)
        val events = mutableListOf<Ev>()
        notes.forEach { n ->
            val vel = (n.confidence.coerceIn(0.25f, 1f) * 118).toInt().coerceIn(20, 127)
            val start = n.startStep.coerceAtLeast(0) * ticksPerStep
            val end = (n.startStep + n.durationSteps.coerceAtLeast(1)) * ticksPerStep
            events.add(Ev(start, 1, byteArrayOf(0x90.toByte(), n.midiNote.coerceIn(0, 127).toByte(), vel.toByte())))
            events.add(Ev(end, 0, byteArrayOf(0x80.toByte(), n.midiNote.coerceIn(0, 127).toByte(), 0)))
        }
        events.sortWith(compareBy({ it.tick }, { it.order }))
        val trk = ByteArrayOutputStream()
        var lastTick = 0
        events.forEach { ev ->
            writeVarLen(trk, (ev.tick - lastTick).coerceAtLeast(0))
            trk.write(ev.data)
            lastTick = ev.tick
        }
        writeVarLen(trk, 0)
        trk.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))

        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeBytes("MThd")
        dos.writeInt(6)
        dos.writeShort(1)
        dos.writeShort(2)
        dos.writeShort(ppq)
        listOf(tempoBytes.toByteArray(), trk.toByteArray()).forEach { t ->
            dos.writeBytes("MTrk")
            dos.writeInt(t.size)
            dos.write(t)
        }
        dos.flush()
        return out.toByteArray()
    }

    fun exportWavLoop(
        context: Context,
        project: MusicProject,
        engine: DspAudioEngine,
        loops: Int = 2,
        bitsPerSample: Int = 16,
    ): ExportArtifact {
        val validBits = if (bitsPerSample == 24) 24 else 16
        val stepDurationSec = (60.0 / project.bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (DspAudioEngine.SAMPLE_RATE * stepDurationSec).toInt().coerceAtLeast(512)
        val totalSteps = project.sequencerStepCount.coerceIn(16, 64)
        val allSamples = ByteArrayOutputStream()
        val chain = if (project.patternChainEnabled && project.patternChain.isNotEmpty()) project.patternChain else listOf(project.activePatternSlot)
        engine.resetFxBuffers()
        repeat(loops.coerceIn(1, 4)) { loopIdx ->
            val slot = chain[loopIdx % chain.size]
            for (step in 0 until totalSteps) {
                val stereoFloats = engine.renderStepStereoFloats(project, step, samplesPerStep, overrideSlot = slot)
                allSamples.write(encodeStereoFloatsToPcm(stereoFloats, validBits))
            }
        }
        val pcmBytes = allSamples.toByteArray()
        val wavBytes = wrapPcmAsWav(pcmBytes, DspAudioEngine.SAMPLE_RATE, 2, validBits)
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val outFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}_${validBits}bit_stereo.wav")
        outFile.writeBytes(wavBytes)
        return ExportArtifact(
            format = "WAV (Stereo ${validBits}-bit PCM)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(wavBytes),
        )
    }

    /**
     * Renders the full Arrangement timeline (every section's bars, energy, activeTracks & pattern chain)
     * into a single stereo 16-bit or genuine 24-bit WAV file. Safely capped at 64 bars to avoid OOM.
     */
    fun exportArrangementWav(
        context: Context,
        project: MusicProject,
        engine: DspAudioEngine,
        bitsPerSample: Int = 24,
        maxBars: Int = 64,
    ): ExportArtifact {
        val validBits = if (bitsPerSample == 24) 24 else 16
        val sections = if (project.arrangement.isNotEmpty()) project.arrangement else emptyList()
        if (sections.isEmpty()) {
            return exportWavLoop(context, project, engine, loops = 2, bitsPerSample = validBits)
        }
        val stepDurationSec = (60.0 / project.bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (DspAudioEngine.SAMPLE_RATE * stepDurationSec).toInt().coerceAtLeast(512)
        val chain = if (project.patternChainEnabled && project.patternChain.isNotEmpty()) project.patternChain else listOf(project.activePatternSlot)
        val allSamples = ByteArrayOutputStream()
        engine.resetFxBuffers()
        var barsRendered = 0
        for (section in sections) {
            val sectionBars = section.bars.coerceIn(1, 32)
            for (b in 0 until sectionBars) {
                if (barsRendered >= maxBars) break
                val slot = chain[barsRendered % chain.size]
                for (stepInBar in 0 until 16) {
                    val globalStep = (barsRendered * 16 + stepInBar) % project.sequencerStepCount.coerceIn(16, 64)
                    val stereoFloats = engine.renderStepStereoFloats(
                        project = project,
                        step = globalStep,
                        sampleCount = samplesPerStep,
                        overrideSlot = slot,
                        sectionOverride = section,
                    )
                    allSamples.write(encodeStereoFloatsToPcm(stereoFloats, validBits))
                }
                barsRendered++
            }
            if (barsRendered >= maxBars) break
        }
        val pcmBytes = allSamples.toByteArray()
        val wavBytes = wrapPcmAsWav(pcmBytes, DspAudioEngine.SAMPLE_RATE, 2, validBits)
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val outFile = File(exportsDir(context), "${safeName}_arrangement_${barsRendered}bars_${validBits}bit.wav")
        outFile.writeBytes(wavBytes)
        return ExportArtifact(
            format = "Arrangement WAV (${barsRendered} bars, ${validBits}-bit)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(wavBytes),
        )
    }

    /**
     * Exports individual stereo WAV stems for every unmuted track (reusing exact project mix & FX).
     */
    fun exportTrackStems(
        context: Context,
        project: MusicProject,
        engine: DspAudioEngine,
        bitsPerSample: Int = 16,
    ): List<ExportArtifact> {
        val validBits = if (bitsPerSample == 24) 24 else 16
        val activeTracks = project.tracks.filter { !it.muted && it.volume > 0.01f }
        if (activeTracks.isEmpty()) return emptyList()
        val stepDurationSec = (60.0 / project.bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (DspAudioEngine.SAMPLE_RATE * stepDurationSec).toInt().coerceAtLeast(512)
        val totalSteps = project.sequencerStepCount.coerceIn(16, 64)
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }

        return activeTracks.map { target ->
            val soloedProject = project.copy(
                tracks = project.tracks.map { t -> t.copy(solo = (t.type == target.type), muted = (t.type != target.type)) },
            )
            val allSamples = ByteArrayOutputStream()
            engine.resetFxBuffers()
            for (step in 0 until totalSteps) {
                val stereoFloats = engine.renderStepStereoFloats(soloedProject, step, samplesPerStep)
                allSamples.write(encodeStereoFloatsToPcm(stereoFloats, validBits))
            }
            val wavBytes = wrapPcmAsWav(allSamples.toByteArray(), DspAudioEngine.SAMPLE_RATE, 2, validBits)
            val outFile = File(exportsDir(context), "${safeName}_stem_${target.type.name.lowercase()}_${validBits}bit.wav")
            outFile.writeBytes(wavBytes)
            ExportArtifact(
                format = "Stem ${target.type.displayName} (${validBits}-bit WAV)",
                fileName = outFile.name,
                absolutePath = outFile.absolutePath,
                sizeBytes = outFile.length(),
                sha256 = sha256Hex(wavBytes),
            )
        }
    }

    internal fun encodeStereoFloatsToPcm(floats: FloatArray, bitsPerSample: Int): ByteArray {
        return if (bitsPerSample == 24) {
            val out = ByteArray(floats.size * 3)
            var idx = 0
            for (f in floats) {
                val scaled = (f.coerceIn(-1f, 1f) * 8_388_607.0).toInt().coerceIn(-8_388_608, 8_388_607)
                out[idx++] = (scaled and 0xFF).toByte()
                out[idx++] = ((scaled shr 8) and 0xFF).toByte()
                out[idx++] = ((scaled shr 16) and 0xFF).toByte()
            }
            out
        } else {
            val bb = ByteBuffer.allocate(floats.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (f in floats) {
                bb.putShort((f.coerceIn(-1f, 1f) * 32767f).toInt().coerceIn(-32767, 32767).toShort())
            }
            bb.array()
        }
    }

    fun buildMidiBytes(project: MusicProject): ByteArray {
        val ppq = 480
        val ticksPerStep = ppq / 4
        val tracks = mutableListOf<ByteArray>()

        // Tempo meta track
        val tempoBytes = ByteArrayOutputStream()
        val usPerQuarter = (60_000_000 / project.bpm.coerceIn(60, 200))
        writeVarLen(tempoBytes, 0)
        tempoBytes.write(byteArrayOf(0xFF.toByte(), 0x51, 0x03, ((usPerQuarter shr 16) and 0xFF).toByte(), ((usPerQuarter shr 8) and 0xFF).toByte(), (usPerQuarter and 0xFF).toByte()))
        writeVarLen(tempoBytes, 0)
        tempoBytes.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
        tracks.add(tempoBytes.toByteArray())

        // Musical tracks
        val activeBank = project.patternBanks.firstOrNull { it.slot == project.activePatternSlot }
        project.tracks.forEachIndexed { idx, track ->
            val channel = if (track.type.isPercussive) 9 else (idx % 9).let { if (it >= 9) 0 else it }
            data class MidiEvent(val tick: Int, val order: Int, val data: ByteArray)
            val events = mutableListOf<MidiEvent>()
            if (track.type.isPercussive) {
                val rows = if (track.type == com.example.domain.model.TrackType.DRUMS && activeBank != null) activeBank.rows
                else if (activeBank != null) emptyList()
                else track.drumRows
                rows.forEach { row ->
                    row.normalizedDetails(project.sequencerStepCount).forEachIndexed { step, d ->
                        if (d.active) {
                            val vel = (d.velocity * 127).toInt().coerceIn(1, 127)
                            val start = step * ticksPerStep
                            events.add(MidiEvent(start, 1, byteArrayOf((0x90 or channel).toByte(), row.voice.midiNote.toByte(), vel.toByte())))
                            events.add(MidiEvent(start + ticksPerStep / 2, 0, byteArrayOf((0x80 or channel).toByte(), row.voice.midiNote.toByte(), 0)))
                        }
                    }
                }
            } else {
                track.notes.forEach { n ->
                    val vel = (n.velocity * 127).toInt().coerceIn(1, 127)
                    val start = n.startStep * ticksPerStep
                    val end = (n.startStep + n.durationSteps) * ticksPerStep
                    events.add(MidiEvent(start, 1, byteArrayOf((0x90 or channel).toByte(), n.midiNote.coerceIn(0, 127).toByte(), vel.toByte())))
                    events.add(MidiEvent(end, 0, byteArrayOf((0x80 or channel).toByte(), n.midiNote.coerceIn(0, 127).toByte(), 0)))
                }
            }
            events.sortWith(compareBy({ it.tick }, { it.order }))
            val trk = ByteArrayOutputStream()
            var lastTick = 0
            events.forEach { ev ->
                writeVarLen(trk, (ev.tick - lastTick).coerceAtLeast(0))
                trk.write(ev.data)
                lastTick = ev.tick
            }
            writeVarLen(trk, 0)
            trk.write(byteArrayOf(0xFF.toByte(), 0x2F, 0x00))
            tracks.add(trk.toByteArray())
        }

        val out = ByteArrayOutputStream()
        val dos = DataOutputStream(out)
        dos.writeBytes("MThd")
        dos.writeInt(6)
        dos.writeShort(1) // Format 1
        dos.writeShort(tracks.size)
        dos.writeShort(ppq)
        tracks.forEach { trk ->
            dos.writeBytes("MTrk")
            dos.writeInt(trk.size)
            dos.write(trk)
        }
        dos.flush()
        return out.toByteArray()
    }

    private fun writeVarLen(out: ByteArrayOutputStream, value: Int) {
        var v = value
        var buffer = v and 0x7F
        while ((v shr 7).also { v = it } > 0) {
            buffer = (buffer shl 8) or ((v and 0x7F) or 0x80)
        }
        while (true) {
            out.write(buffer and 0xFF)
            if ((buffer and 0x80) != 0) buffer = buffer shr 8 else break
        }
    }

    private fun wrapPcmAsWav(pcmData: ByteArray, sampleRate: Int, channels: Int, bitsPerSample: Int): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val totalDataLen = pcmData.size + 36
        val bb = ByteBuffer.allocate(44 + pcmData.size).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray())
        bb.putInt(totalDataLen)
        bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray())
        bb.putInt(16) // PCM chunk size
        bb.putShort(1) // PCM format
        bb.putShort(channels.toShort())
        bb.putInt(sampleRate)
        bb.putInt(byteRate)
        bb.putShort((channels * bitsPerSample / 8).toShort())
        bb.putShort(bitsPerSample.toShort())
        bb.put("data".toByteArray())
        bb.putInt(pcmData.size)
        bb.put(pcmData)
        return bb.array()
    }

    private fun collectLoopStereoFloats(
        project: MusicProject,
        engine: DspAudioEngine,
        loops: Int,
    ): FloatArray {
        val stepDurationSec = (60.0 / project.bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (DspAudioEngine.SAMPLE_RATE * stepDurationSec).toInt().coerceAtLeast(512)
        val totalSteps = project.sequencerStepCount.coerceIn(16, 64)
        val chunks = mutableListOf<FloatArray>()
        var totalFloats = 0
        val chain = if (project.patternChainEnabled && project.patternChain.isNotEmpty()) project.patternChain else listOf(project.activePatternSlot)
        engine.resetFxBuffers()
        repeat(loops.coerceIn(1, 4)) { loopIdx ->
            val slot = chain[loopIdx % chain.size]
            for (step in 0 until totalSteps) {
                val stereoFloats = engine.renderStepStereoFloats(project, step, samplesPerStep, overrideSlot = slot)
                chunks.add(stereoFloats)
                totalFloats += stereoFloats.size
            }
        }
        val merged = FloatArray(totalFloats)
        var offset = 0
        for (chunk in chunks) {
            chunk.copyInto(merged, destinationOffset = offset)
            offset += chunk.size
        }
        return merged
    }

    fun exportFlac(
        context: Context,
        project: MusicProject,
        engine: DspAudioEngine = DspAudioEngine(),
        loops: Int = 2,
        bitDepth: Int = 16,
    ): ExportArtifact {
        val validBits = if (bitDepth == 24) 24 else 16
        val interleaved = collectLoopStereoFloats(project, engine, loops)
        val flacBytes = encodeStereoFloatsToFlac(
            interleavedLeftRight = interleaved,
            sampleRate = DspAudioEngine.SAMPLE_RATE,
            bitsPerSample = validBits,
        )
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val outFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}_${validBits}bit.flac")
        outFile.writeBytes(flacBytes)
        return ExportArtifact(
            format = "Lossless FLAC (.flac, ${validBits}-bit)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(flacBytes),
        )
    }

    fun exportCompressedAudio(
        context: Context,
        project: MusicProject,
        engine: DspAudioEngine = DspAudioEngine(),
        loops: Int = 2,
    ): ExportArtifact {
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val m4aFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}.m4a")
        val interleaved = collectLoopStereoFloats(project, engine, loops)
        val pcmBytes = encodeStereoFloatsToPcm(interleaved, 16)
        val sampleRate = DspAudioEngine.SAMPLE_RATE
        val bytesPerSecond = sampleRate.toLong() * 2L * 2L

        var encoded = false
        var codec: android.media.MediaCodec? = null
        var muxer: android.media.MediaMuxer? = null
        var muxerStarted = false
        try {
            val format = android.media.MediaFormat.createAudioFormat(
                android.media.MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                2,
            ).apply {
                setInteger(android.media.MediaFormat.KEY_AAC_PROFILE, android.media.MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(android.media.MediaFormat.KEY_BIT_RATE, 192000)
                setInteger(android.media.MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            codec = android.media.MediaCodec.createEncoderByType(android.media.MediaFormat.MIMETYPE_AUDIO_AAC)
            codec.configure(format, null, null, android.media.MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            muxer = android.media.MediaMuxer(m4aFile.absolutePath, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = android.media.MediaCodec.BufferInfo()

            val inputBuffer = ByteBuffer.wrap(pcmBytes)
            var totalBytesFed = 0L
            var inputDone = false
            var outputDone = false
            var stallIterations = 0

            while (!outputDone && stallIterations < 2500) {
                var madeProgress = false
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(5000)
                    if (inputIndex >= 0) {
                        madeProgress = true
                        val codecInput = codec.getInputBuffer(inputIndex)
                        if (codecInput != null) {
                            codecInput.clear()
                            val toRead = codecInput.remaining().coerceAtMost(inputBuffer.remaining())
                            val ptsUs = (totalBytesFed * 1_000_000L) / bytesPerSecond
                            if (toRead > 0) {
                                val chunk = ByteArray(toRead)
                                inputBuffer.get(chunk)
                                codecInput.put(chunk)
                                totalBytesFed += toRead
                            }
                            val flags = if (inputBuffer.hasRemaining()) 0 else android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            codec.queueInputBuffer(inputIndex, 0, toRead, ptsUs, flags)
                            if (flags != 0) inputDone = true
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(bufferInfo, 5000)
                when {
                    outputIndex == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        madeProgress = true
                        if (!muxerStarted) {
                            trackIndex = muxer.addTrack(codec.outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outputIndex >= 0 -> {
                        madeProgress = true
                        val outputBuffer = codec.getOutputBuffer(outputIndex)
                        if (outputBuffer != null && muxerStarted && (bufferInfo.flags and android.media.MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0) {
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            muxer.writeSampleData(trackIndex, outputBuffer, bufferInfo)
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if ((bufferInfo.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
                stallIterations = if (madeProgress) 0 else stallIterations + 1
            }
            encoded = outputDone && muxerStarted && m4aFile.exists() && m4aFile.length() > 0L
        } catch (_: Throwable) {
            // JVM environment or AAC codec unavailable on device
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { muxer?.release() }
        }

        if (!encoded || !m4aFile.exists() || m4aFile.length() == 0L) {
            runCatching { if (m4aFile.exists()) m4aFile.delete() }
            val fallbackWav = wrapPcmAsWav(pcmBytes, sampleRate, 2, 16)
            val wavFallbackFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}_fallback.wav")
            wavFallbackFile.writeBytes(fallbackWav)
            return ExportArtifact(
                format = "WAV Fallback (.wav, AAC unavailable)",
                fileName = wavFallbackFile.name,
                absolutePath = wavFallbackFile.absolutePath,
                sizeBytes = wavFallbackFile.length(),
                sha256 = sha256Hex(fallbackWav),
            )
        }

        return ExportArtifact(
            format = "Compressed Audio (.m4a)",
            fileName = m4aFile.name,
            absolutePath = m4aFile.absolutePath,
            sizeBytes = m4aFile.length(),
            sha256 = sha256Hex(m4aFile.readBytes()),
        )
    }

    fun encodeStereoFloatsToFlac(
        interleavedLeftRight: FloatArray,
        sampleRate: Int = 44100,
        bitsPerSample: Int = 16,
    ): ByteArray {
        val validBits = if (bitsPerSample == 24) 24 else 16
        val totalSamplePairs = interleavedLeftRight.size / 2
        val leftSamples = IntArray(totalSamplePairs)
        val rightSamples = IntArray(totalSamplePairs)
        val maxVal = if (validBits == 24) 8388607.0 else 32767.0
        val maxInt = maxVal.toInt()

        for (i in 0 until totalSamplePairs) {
            val l = (interleavedLeftRight[i * 2] * maxVal).toInt().coerceIn(-maxInt, maxInt)
            val r = (interleavedLeftRight[i * 2 + 1] * maxVal).toInt().coerceIn(-maxInt, maxInt)
            leftSamples[i] = l
            rightSamples[i] = r
        }

        val out = ByteArrayOutputStream()
        out.write("fLaC".toByteArray(Charsets.US_ASCII))

        out.write(0x80)
        out.write(0x00)
        out.write(0x00)
        out.write(0x22)

        val blockSize = 4096
        val minBlock = blockSize.coerceAtMost(totalSamplePairs.coerceAtLeast(16))
        val maxBlock = blockSize.coerceAtMost(totalSamplePairs.coerceAtLeast(16))

        val streamInfo = ByteArray(34)
        val sib = ByteBuffer.wrap(streamInfo).order(ByteOrder.BIG_ENDIAN)
        sib.putShort(minBlock.toShort())
        sib.putShort(maxBlock.toShort())
        sib.put(byteArrayOf(0, 0, 0, 0, 0, 0))

        val chMinus1 = 1
        val bpsMinus1 = if (validBits == 24) 23 else 15
        val totalPairsLong = totalSamplePairs.toLong()
        val b0 = ((sampleRate shr 12) and 0xFF).toByte()
        val b1 = ((sampleRate shr 4) and 0xFF).toByte()
        val b2 = (((sampleRate and 0x0F) shl 4) or ((chMinus1 and 0x07) shl 1) or ((bpsMinus1 shr 4) and 0x01)).toByte()
        val b3 = (((bpsMinus1 and 0x0F) shl 4) or ((totalPairsLong ushr 32) and 0x0FL).toInt()).toByte()
        val b4 = ((totalPairsLong ushr 24) and 0xFFL).toInt().toByte()
        val b5 = ((totalPairsLong ushr 16) and 0xFFL).toInt().toByte()
        val b6 = ((totalPairsLong ushr 8) and 0xFFL).toInt().toByte()
        val b7 = (totalPairsLong and 0xFFL).toInt().toByte()
        sib.put(byteArrayOf(b0, b1, b2, b3, b4, b5, b6, b7))
        out.write(streamInfo)

        var frameIndex = 0
        var offset = 0
        while (offset < totalSamplePairs) {
            val currentBlockSize = (totalSamplePairs - offset).coerceAtMost(blockSize)
            val frameBytes = writeFlacFrame(
                frameIndex = frameIndex,
                left = leftSamples,
                right = rightSamples,
                offset = offset,
                blockSize = currentBlockSize,
                sampleRate = sampleRate,
                bitsPerSample = validBits,
            )
            out.write(frameBytes)
            offset += currentBlockSize
            frameIndex++
        }
        return out.toByteArray()
    }

    private fun flacSampleRateCode(sampleRate: Int): Int = when (sampleRate) {
        8000 -> 0x04
        16000 -> 0x05
        22050 -> 0x06
        24000 -> 0x07
        32000 -> 0x08
        44100 -> 0x09
        48000 -> 0x0A
        96000 -> 0x0B
        else -> 0x00 // Get from STREAMINFO
    }

    private fun writeFlacUtf8(out: ByteArrayOutputStream, value: Int) {
        val v = value.coerceAtLeast(0)
        when {
            v < 0x80 -> out.write(v)
            v < 0x800 -> {
                out.write(0xC0 or (v shr 6))
                out.write(0x80 or (v and 0x3F))
            }
            v < 0x10000 -> {
                out.write(0xE0 or (v shr 12))
                out.write(0x80 or ((v shr 6) and 0x3F))
                out.write(0x80 or (v and 0x3F))
            }
            else -> {
                out.write(0xF0 or (v shr 18))
                out.write(0x80 or ((v shr 12) and 0x3F))
                out.write(0x80 or ((v shr 6) and 0x3F))
                out.write(0x80 or (v and 0x3F))
            }
        }
    }

    private fun writeFlacFrame(
        frameIndex: Int,
        left: IntArray,
        right: IntArray,
        offset: Int,
        blockSize: Int,
        sampleRate: Int,
        bitsPerSample: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val h0 = 0xFF.toByte()
        val isExplicitBlock = blockSize != 4096
        val bCode = if (isExplicitBlock) 0x07 else 0x0C
        val srCode = flacSampleRateCode(sampleRate)
        val h1 = (((bCode and 0x0F) shl 4) or (srCode and 0x0F)).toByte()
        val chCode = 0x01 // Left/Right independent stereo
        // RFC 9639 Table 1 sample size codes: 0x04 = 16-bit, 0x06 = 24-bit
        val ssCode = if (bitsPerSample == 24) 0x06 else 0x04
        val h2 = (((chCode and 0x0F) shl 4) or ((ssCode and 0x07) shl 1)).toByte()

        val headerBytes = ByteArrayOutputStream()
        headerBytes.write(byteArrayOf(h0, h1, h2))
        writeFlacUtf8(headerBytes, frameIndex)
        if (isExplicitBlock) {
            headerBytes.write(((blockSize - 1) shr 8) and 0xFF)
            headerBytes.write((blockSize - 1) and 0xFF)
        }
        val hData = headerBytes.toByteArray()
        val hCrc = crc8(hData)
        out.write(hData)
        out.write(hCrc.toInt())

        // Subframe header: 0 (pad) | 000001 (verbatim) | 0 (no wasted bits) = 0x02
        out.write(0x02)
        for (i in 0 until blockSize) {
            val s = left[offset + i]
            if (bitsPerSample == 24) {
                out.write((s shr 16) and 0xFF)
                out.write((s shr 8) and 0xFF)
                out.write(s and 0xFF)
            } else {
                out.write((s shr 8) and 0xFF)
                out.write(s and 0xFF)
            }
        }

        out.write(0x02)
        for (i in 0 until blockSize) {
            val s = right[offset + i]
            if (bitsPerSample == 24) {
                out.write((s shr 16) and 0xFF)
                out.write((s shr 8) and 0xFF)
                out.write(s and 0xFF)
            } else {
                out.write((s shr 8) and 0xFF)
                out.write(s and 0xFF)
            }
        }

        val frameData = out.toByteArray()
        val fCrc = crc16(frameData)
        val dos = DataOutputStream(out)
        dos.writeShort(fCrc.toInt())
        dos.flush()
        return out.toByteArray()
    }

    private fun crc8(data: ByteArray): Byte {
        var crc = 0
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            for (i in 0 until 8) {
                crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) else (crc shl 1)
            }
        }
        return (crc and 0xFF).toByte()
    }

    private fun crc16(data: ByteArray): Short {
        var crc = 0
        for (b in data) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            for (i in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x8005) else (crc shl 1)
            }
        }
        return (crc and 0xFFFF).toShort()
    }

    /**
     * Packages all unmuted stereo WAV stems, the Standard MIDI (.mid) file, and project metadata
     * into a single shareable ZIP bundle inside the private exports directory.
     */
    fun exportStemsZip(
        context: Context,
        project: MusicProject,
        engine: DspAudioEngine,
        bitsPerSample: Int = 16,
    ): ExportArtifact {
        val validBits = if (bitsPerSample == 24) 24 else 16
        val stems = exportTrackStems(context, project, engine, validBits)
        val midi = exportMidi(context, project)
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val outFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}_bundle_${validBits}bit.zip")
        java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(outFile.outputStream())).use { zip ->
            stems.forEach { stem ->
                val f = File(stem.absolutePath)
                if (f.exists()) {
                    zip.putNextEntry(java.util.zip.ZipEntry("stems/${stem.fileName}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            val midiFile = File(midi.absolutePath)
            if (midiFile.exists()) {
                zip.putNextEntry(java.util.zip.ZipEntry(midi.fileName))
                midiFile.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
            val manifest = buildString {
                appendLine("Melody Lab Studio — Project Bundle")
                appendLine("Title: ${project.title}")
                appendLine("Genre: ${project.genre}")
                appendLine("BPM: ${project.bpm}")
                appendLine("Key: ${project.rootKey.displayName} ${project.scale.displayName}")
                appendLine("BitDepth: ${validBits}-bit PCM")
                appendLine("Stems: ${stems.size}")
                stems.forEach { appendLine(" - ${it.fileName} (SHA-256: ${it.sha256.take(16)}...)") }
            }.toByteArray(Charsets.UTF_8)
            zip.putNextEntry(java.util.zip.ZipEntry("README_bundle.txt"))
            zip.write(manifest)
            zip.closeEntry()
        }
        val bytes = outFile.readBytes()
        return ExportArtifact(
            format = "ZIP Bundle (${stems.size} stems + MIDI)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(bytes),
        )
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
