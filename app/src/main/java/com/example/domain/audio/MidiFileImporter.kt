package com.example.domain.audio

import com.example.domain.model.NoteEvent
import kotlin.math.roundToInt

data class ImportedMidiResult(
    val notes: List<NoteEvent>,
    val detectedBpm: Int?,
    val trackCount: Int,
    val suggestedStepCount: Int,
)

/**
 * Pure-Kotlin Standard MIDI File (SMF Format 0 & 1) importer.
 * Zero third-party dependencies — parses MThd/MTrk chunks, VLQ delta times, tempo meta-events,
 * and Note-On/Note-Off pairs, quantizing directly onto the Melody Lab Studio step grid.
 */
object MidiFileImporter {

    private const val MAX_MIDI_BYTES = 2 * 1024 * 1024
    private const val MAX_IMPORTED_NOTES = 512

    fun parseMidiBytes(bytes: ByteArray, targetStepCount: Int = 16): Result<ImportedMidiResult> = runCatching {
        require(bytes.size >= 14) { "Invalid MIDI file (too short)." }
        require(bytes.size <= MAX_MIDI_BYTES) { "MIDI file too large (max 2 MB)." }
        val magic = String(bytes, 0, 4, Charsets.US_ASCII)
        require(magic == "MThd") { "Unrecognized MIDI header ($magic)." }

        val headerLen = readIntBE(bytes, 4)
        require(headerLen >= 6 && bytes.size >= 8 + headerLen) { "Corrupt MIDI header chunk." }
        val format = readShortBE(bytes, 8)
        val numTracks = readShortBE(bytes, 10).coerceIn(1, 128)
        val division = readShortBE(bytes, 12)
        require((division and 0x8000) == 0 && division > 0) { "SMPTE MIDI timing is not supported." }
        val ticksPerQuarter = division

        var offset = 8 + headerLen
        var detectedBpm: Int? = null
        data class RawNote(val midi: Int, val startTick: Long, val endTick: Long, val velocity: Float)
        val rawNotes = mutableListOf<RawNote>()

        var parsedTracks = 0
        while (offset + 8 <= bytes.size && parsedTracks < numTracks) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkLen = readIntBE(bytes, offset + 4)
            offset += 8
            if (chunkLen < 0 || offset + chunkLen > bytes.size) break
            if (chunkId == "MTrk") {
                parsedTracks++
                var pos = offset
                val end = offset + chunkLen
                var tick = 0L
                var runningStatus = 0
                val activeStarts = HashMap<Int, Pair<Long, Float>>()

                while (pos < end) {
                    val (delta, nextPos) = readVlq(bytes, pos, end)
                    pos = nextPos
                    tick += delta
                    if (pos >= end) break

                    var status = bytes[pos].toInt() and 0xFF
                    if (status < 0x80) {
                        status = runningStatus
                    } else {
                        pos++
                        if (status < 0xF0) runningStatus = status
                    }

                    when {
                        status == 0xFF -> {
                            if (pos >= end) break
                            val metaType = bytes[pos++].toInt() and 0xFF
                            val (metaLenLong, dataPos) = readVlq(bytes, pos, end)
                            val metaLen = metaLenLong.coerceIn(0L, (end - dataPos).toLong()).toInt()
                            pos = dataPos
                            if (metaType == 0x2F) {
                                break
                            }
                            if (metaType == 0x51 && metaLen == 3 && pos + 3 <= end) {
                                val usPerQuarter = ((bytes[pos].toInt() and 0xFF) shl 16) or
                                    ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
                                    (bytes[pos + 2].toInt() and 0xFF)
                                if (usPerQuarter > 0) {
                                    detectedBpm = (60_000_000.0 / usPerQuarter).roundToInt().coerceIn(60, 200)
                                }
                            }
                            pos = (pos + metaLen).coerceAtMost(end)
                        }
                        status == 0xF0 || status == 0xF7 -> {
                            val (sysLenLong, dataPos) = readVlq(bytes, pos, end)
                            val sysLen = sysLenLong.coerceIn(0L, (end - dataPos).toLong()).toInt()
                            pos = (dataPos + sysLen).coerceAtMost(end)
                        }
                        (status and 0xF0) == 0x90 -> {
                            if (pos + 2 > end) break
                            val note = bytes[pos++].toInt() and 0x7F
                            val vel = bytes[pos++].toInt() and 0x7F
                            val key = ((status and 0x0F) shl 8) or note
                            if (vel > 0) {
                                activeStarts[key] = tick to (vel / 127f).coerceIn(0.15f, 1.0f)
                            } else {
                                activeStarts.remove(key)?.let { (st, v) ->
                                    rawNotes += RawNote(note, st, tick.coerceAtLeast(st + 1), v)
                                }
                            }
                        }
                        (status and 0xF0) == 0x80 -> {
                            if (pos + 2 > end) break
                            val note = bytes[pos++].toInt() and 0x7F
                            pos++ // release velocity
                            val key = ((status and 0x0F) shl 8) or note
                            activeStarts.remove(key)?.let { (st, v) ->
                                rawNotes += RawNote(note, st, tick.coerceAtLeast(st + 1), v)
                            }
                        }
                        (status and 0xF0) == 0xA0 || (status and 0xF0) == 0xB0 || (status and 0xF0) == 0xE0 -> {
                            pos = (pos + 2).coerceAtMost(end)
                        }
                        (status and 0xF0) == 0xC0 || (status and 0xF0) == 0xD0 -> {
                            pos = (pos + 1).coerceAtMost(end)
                        }
                        else -> break
                    }
                }
                // Close any lingering notes cleanly
                activeStarts.forEach { (key, startPair) ->
                    val note = key and 0x7F
                    rawNotes += RawNote(note, startPair.first, (startPair.first + ticksPerQuarter).coerceAtLeast(tick), startPair.second)
                }
            }
            offset += chunkLen
        }

        require(rawNotes.isNotEmpty()) { "No playable MIDI notes found in file (format $format)." }
        val ticksPer16th = (ticksPerQuarter / 4.0).coerceAtLeast(1.0)
        val minTick = rawNotes.minOf { it.startTick }
        val maxStepRaw = rawNotes.maxOf { ((it.endTick - minTick) / ticksPer16th).roundToInt() }
        val suggestedSteps = when {
            maxStepRaw > 32 -> 64
            maxStepRaw > 16 -> 32
            else -> targetStepCount.coerceIn(16, 64)
        }
        val limitSteps = suggestedSteps.coerceIn(16, 64)

        val quantized = rawNotes.map { rn ->
            val startStep = (((rn.startTick - minTick) / ticksPer16th).roundToInt()).coerceIn(0, limitSteps - 1)
            val durSteps = (((rn.endTick - rn.startTick) / ticksPer16th).roundToInt()).coerceIn(1, (limitSteps - startStep).coerceAtLeast(1))
            NoteEvent(
                midiNote = rn.midi.coerceIn(24, 96),
                startStep = startStep,
                durationSteps = durSteps,
                velocity = rn.velocity,
            )
        }.groupBy { it.midiNote to it.startStep }
            .values
            .map { grp -> grp.maxWith(compareBy({ it.velocity }, { it.durationSteps })) }
            .sortedWith(compareBy({ it.startStep }, { it.midiNote }))
            .take(MAX_IMPORTED_NOTES)

        ImportedMidiResult(
            notes = quantized,
            detectedBpm = detectedBpm,
            trackCount = parsedTracks,
            suggestedStepCount = limitSteps,
        )
    }

    private fun readIntBE(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 24) or
            ((data[offset + 1].toInt() and 0xFF) shl 16) or
            ((data[offset + 2].toInt() and 0xFF) shl 8) or
            (data[offset + 3].toInt() and 0xFF)
    }

    private fun readShortBE(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
    }

    private fun readVlq(data: ByteArray, start: Int, end: Int): Pair<Long, Int> {
        var value = 0L
        var pos = start
        var count = 0
        while (pos < end && count < 4) {
            val b = data[pos++].toInt() and 0xFF
            value = (value shl 7) or (b and 0x7F).toLong()
            if ((b and 0x80) == 0) break
            count++
        }
        return value to pos
    }
}
