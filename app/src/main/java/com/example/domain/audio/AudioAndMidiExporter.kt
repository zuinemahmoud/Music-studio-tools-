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

    fun exportWavLoop(context: Context, project: MusicProject, engine: DspAudioEngine, loops: Int = 2): ExportArtifact {
        val stepDurationSec = (60.0 / project.bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (DspAudioEngine.SAMPLE_RATE * stepDurationSec).toInt().coerceAtLeast(512)
        val totalSteps = project.sequencerStepCount.coerceIn(16, 64)
        val allSamples = ByteArrayOutputStream()
        val chain = if (project.patternChainEnabled && project.patternChain.isNotEmpty()) project.patternChain else listOf(project.activePatternSlot)
        repeat(loops.coerceIn(1, 4)) { loopIdx ->
            val slot = chain[loopIdx % chain.size]
            for (step in 0 until totalSteps) {
                val stereoPcm = engine.renderStepStereoPcm(project, step, samplesPerStep, overrideSlot = slot)
                val bb = ByteBuffer.allocate(stereoPcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                stereoPcm.forEach { bb.putShort(it) }
                allSamples.write(bb.array())
            }
        }
        val pcmBytes = allSamples.toByteArray()
        val wavBytes = wrapPcmAsWav(pcmBytes, DspAudioEngine.SAMPLE_RATE, 2, 16)
        val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "track" }
        val outFile = File(exportsDir(context), "${safeName}_v${project.versionNumber}_stereo.wav")
        outFile.writeBytes(wavBytes)
        return ExportArtifact(
            format = "WAV (Stereo 16-bit PCM)",
            fileName = outFile.name,
            absolutePath = outFile.absolutePath,
            sizeBytes = outFile.length(),
            sha256 = sha256Hex(wavBytes),
        )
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

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
