package com.example.domain.music

import com.example.domain.model.DrumPatternBank
import com.example.domain.model.DrumPatternRow
import com.example.domain.model.DrumStepDetail
import com.example.domain.model.DrumVoice
import com.example.domain.model.PatternSlot
import kotlin.random.Random

/**
 * Advanced V2 Production Sequencer Engine supporting:
 * - 16 / 32 / 64 steps
 * - 13 drum voices
 * - Per-step velocity, probability, ratchet (1..4), flam, accent, micro-timing, pan
 * - Pattern A/B/C/D banks & groove presets
 * - Euclidean rhythm generator, reverse, shift, duplicate bar, humanize, fills & mutations
 */
object SequencerEngine {

    val groovePresetNames: List<String> = listOf(
        "Deep House",
        "House Classic",
        "Melodic Techno",
        "UK Garage 2-Step",
        "Afro House",
        "Tech House",
        "Minimal Micro",
        "Tribal Perc",
        "Hip-Hop Boom Bap",
        "Ambient Pulse",
        "Breakbeat",
        "Trap Bounce",
        "Drum & Bass Liquid",
        "Synthwave 80s",
        "Reggaeton Dembow",
        "Acid 4x4",
        "Lo-Fi Dusty Swing",
        "Bossa Electronic",
        "Amapiano Log Groove",
        "Phonk Cowbell 808",
        "French Touch Disco",
        "Afrobeats Bounce",
    )

    fun euclideanPattern(steps: Int, pulses: Int, rotation: Int = 0): List<Boolean> {
        val n = steps.coerceIn(1, 64)
        val k = pulses.coerceIn(0, n)
        if (k == 0) return List(n) { false }
        if (k == n) return List(n) { true }
        val base = List(n) { idx -> ((idx * k) % n) < k }
        val rot = ((rotation % n) + n) % n
        return List(n) { idx -> base[(idx - rot + n) % n] }
    }

    fun buildEmptyRow(voice: DrumVoice, stepCount: Int): DrumPatternRow {
        val n = sanitizeStepCount(stepCount)
        return DrumPatternRow(
            voice = voice,
            steps = List(n) { false },
            accentVelocity = List(n) { 0.8f },
            stepDetails = List(n) { DrumStepDetail() },
        )
    }

    fun buildRowFromIndices(
        voice: DrumVoice,
        activeIndices: Collection<Int>,
        stepCount: Int,
        baseVelocity: Float = 0.82f,
    ): DrumPatternRow {
        val n = sanitizeStepCount(stepCount)
        val set = activeIndices.filter { it in 0 until n }.toSet()
        val details = List(n) { idx ->
            val on = idx in set
            val accent = on && idx % 4 == 0
            DrumStepDetail(
                active = on,
                velocity = if (accent) (baseVelocity + 0.1f).coerceAtMost(1f) else baseVelocity,
                probability = 100,
                ratchet = 1,
                flam = false,
                accent = accent,
            )
        }
        return DrumPatternRow(
            voice = voice,
            steps = details.map { it.active },
            accentVelocity = details.map { it.velocity },
            stepDetails = details,
        )
    }

    fun sanitizeStepCount(stepCount: Int): Int = when {
        stepCount >= 48 -> 64
        stepCount >= 24 -> 32
        else -> 16
    }

    fun buildPresetBank(presetName: String, slot: PatternSlot, stepCount: Int): DrumPatternBank {
        val n = sanitizeStepCount(stepCount)
        fun tile(base16: List<Int>): List<Int> = buildList {
            var offset = 0
            while (offset < n) {
                base16.forEach { add(it + offset) }
                offset += 16
            }
        }

        val rows = when (presetName) {
            "UK Garage 2-Step" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 10)), n, 0.94f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.86f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12, 15)), n, 0.72f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(2, 5, 6, 9, 10, 14)), n, 0.68f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(2, 10)), n, 0.66f),
                buildRowFromIndices(DrumVoice.SHAKER, tile(listOf(1, 3, 7, 11, 13, 15)), n, 0.54f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(7, 14)), n, 0.65f),
            )
            "Afro House" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.95f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.74f),
                buildRowFromIndices(DrumVoice.SHAKER, (0 until n).filter { it % 2 == 1 }, n, 0.58f),
                buildRowFromIndices(DrumVoice.CONGA, euclideanIndices(n, (n * 5) / 16, 1), n, 0.76f),
                buildRowFromIndices(DrumVoice.BONGO, euclideanIndices(n, (n * 3) / 16, 2), n, 0.70f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(2, 6, 10, 14)), n, 0.62f),
                buildRowFromIndices(DrumVoice.TOM, tile(listOf(11, 15)), n, 0.68f),
            )
            "Tech House" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.98f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.84f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(2, 6, 10, 14, 15)), n, 0.70f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(2, 6, 10, 14)), n, 0.68f),
                buildRowFromIndices(DrumVoice.RIDE, tile(listOf(0, 2, 4, 6, 8, 10, 12, 14)), n, 0.45f),
                buildRowFromIndices(DrumVoice.PERC, tile(listOf(3, 7, 11)), n, 0.64f),
            )
            "Breakbeat" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 6, 10)), n, 0.95f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12, 15)), n, 0.90f),
                buildRowFromIndices(DrumVoice.HI_HAT, (0 until n).filter { it % 2 == 0 }, n, 0.66f),
                buildRowFromIndices(DrumVoice.CRASH, listOf(0), n, 0.55f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(7, 9)), n, 0.58f),
            )
            "Trap Bounce" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 7, 10, 14)), n, 0.98f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(8)), n, 0.90f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(8, 15)), n, 0.76f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile((0..15).toList()), n, 0.62f).let { row ->
                    // Add crisp trap hi-hat ratchet rolls!
                    val det = row.normalizedDetails(n).mapIndexed { i, d ->
                        if (i % 16 == 11 || i % 16 == 15) d.copy(ratchet = 3, velocity = 0.72f) else d
                    }
                    row.copy(stepDetails = det, accentVelocity = det.map { it.velocity })
                },
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(4, 12)), n, 0.64f),
            )
            "House Classic" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.96f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.82f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(2, 6, 10, 14)), n, 0.72f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile((0..15).toList()), n, 0.50f),
                buildRowFromIndices(DrumVoice.RIDE, tile(listOf(0, 2, 4, 6, 8, 10, 12, 14)), n, 0.42f),
                buildRowFromIndices(DrumVoice.CRASH, listOf(0), n, 0.48f),
            )
            "Melodic Techno" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.98f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.76f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(2, 6, 10, 14)), n, 0.70f),
                buildRowFromIndices(DrumVoice.SHAKER, tile(listOf(1, 3, 5, 7, 9, 11, 13, 15)), n, 0.46f),
                buildRowFromIndices(DrumVoice.PERC, tile(listOf(3, 6, 11, 14)), n, 0.60f),
                buildRowFromIndices(DrumVoice.RIDE, tile(listOf(2, 6, 10, 14)), n, 0.38f),
            )
            "Minimal Micro" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.88f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(4, 12, 15)), n, 0.64f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(2, 6, 10, 14)), n, 0.56f),
                buildRowFromIndices(DrumVoice.SHAKER, euclideanIndices(n, (n * 7) / 16, 1), n, 0.38f),
                buildRowFromIndices(DrumVoice.PERC, tile(listOf(7, 13)), n, 0.52f),
            )
            "Tribal Perc" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.94f),
                buildRowFromIndices(DrumVoice.CONGA, euclideanIndices(n, (n * 7) / 16, 0), n, 0.80f),
                buildRowFromIndices(DrumVoice.BONGO, euclideanIndices(n, (n * 5) / 16, 2), n, 0.72f),
                buildRowFromIndices(DrumVoice.TOM, tile(listOf(6, 11, 14)), n, 0.76f),
                buildRowFromIndices(DrumVoice.SHAKER, tile((0..15).toList()), n, 0.44f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.62f),
            )
            "Hip-Hop Boom Bap" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 3, 7, 10)), n, 0.95f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.92f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(0, 2, 4, 6, 8, 10, 12, 14)), n, 0.62f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(14)), n, 0.58f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(9)), n, 0.50f),
            )
            "Ambient Pulse" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, listOf(0, 16).filter { it < n }, n, 0.62f),
                buildRowFromIndices(DrumVoice.SHAKER, euclideanIndices(n, (n * 3) / 16, 2), n, 0.34f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(6, 14)), n, 0.38f),
                buildRowFromIndices(DrumVoice.RIDE, listOf(0), n, 0.30f),
            )
            "Drum & Bass Liquid" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 10)), n, 0.96f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.92f),
                buildRowFromIndices(DrumVoice.HI_HAT, (0 until n).filter { it % 2 == 0 || it % 8 == 7 }, n, 0.66f),
                buildRowFromIndices(DrumVoice.RIDE, tile(listOf(0, 2, 4, 6, 8, 10, 12, 14)), n, 0.54f),
                buildRowFromIndices(DrumVoice.SHAKER, tile(listOf(1, 5, 9, 13)), n, 0.44f),
                buildRowFromIndices(DrumVoice.CRASH, listOf(0), n, 0.52f),
            )
            "Synthwave 80s" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.96f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.94f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.72f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(0, 2, 4, 6, 8, 10, 12, 14)), n, 0.60f),
                buildRowFromIndices(DrumVoice.TOM, tile(listOf(14, 15)), n, 0.78f),
                buildRowFromIndices(DrumVoice.CRASH, listOf(0), n, 0.56f),
            )
            "Reggaeton Dembow" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.98f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(3, 6, 11, 14)), n, 0.88f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(3, 11)), n, 0.72f),
                buildRowFromIndices(DrumVoice.SHAKER, (0 until n).filter { it % 2 == 1 }, n, 0.48f),
                buildRowFromIndices(DrumVoice.BONGO, euclideanIndices(n, (n * 5) / 16, 1), n, 0.66f),
            )
            "Acid 4x4" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.98f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(2, 6, 10, 14)), n, 0.76f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.82f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(3, 9, 15)), n, 0.64f),
                buildRowFromIndices(DrumVoice.TOM, tile(listOf(7, 11)), n, 0.68f),
            )
            "Lo-Fi Dusty Swing" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 7, 10)), n, 0.86f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.76f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(0, 2, 4, 6, 8, 10, 12, 14)), n, 0.46f),
                buildRowFromIndices(DrumVoice.SHAKER, tile(listOf(3, 7, 11, 15)), n, 0.34f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(15)), n, 0.42f),
            )
            "Bossa Electronic" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 3, 4, 8, 11, 12)), n, 0.84f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(0, 3, 6, 10, 12)), n, 0.74f),
                buildRowFromIndices(DrumVoice.SHAKER, tile((0..15).toList()), n, 0.42f),
                buildRowFromIndices(DrumVoice.CONGA, euclideanIndices(n, (n * 5) / 16, 0), n, 0.72f),
                buildRowFromIndices(DrumVoice.BONGO, euclideanIndices(n, (n * 3) / 16, 3), n, 0.64f),
            )
            "Amapiano Log Groove" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.90f),
                buildRowFromIndices(DrumVoice.SHAKER, tile((0..15).toList()), n, 0.56f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(3, 6, 11, 14)), n, 0.74f),
                buildRowFromIndices(DrumVoice.CONGA, tile(listOf(2, 7, 10, 15)), n, 0.72f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(6, 14)), n, 0.58f),
            )
            "Phonk Cowbell 808" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 3, 10, 14)), n, 0.98f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.92f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile((0..15).toList()), n, 0.68f).let { row ->
                    val det = row.normalizedDetails(n).mapIndexed { i, d ->
                        if (i % 16 == 13 || i % 16 == 15) d.copy(ratchet = 3, velocity = 0.76f) else d
                    }
                    row.copy(stepDetails = det, accentVelocity = det.map { it.velocity })
                },
                buildRowFromIndices(DrumVoice.PERC, tile(listOf(0, 2, 6, 8, 11, 14)), n, 0.78f),
            )
            "French Touch Disco" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.98f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.86f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.74f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(2, 6, 10, 14)), n, 0.76f),
                buildRowFromIndices(DrumVoice.SHAKER, tile(listOf(1, 3, 5, 7, 9, 11, 13, 15)), n, 0.48f),
                buildRowFromIndices(DrumVoice.CRASH, listOf(0), n, 0.52f),
            )
            "Afrobeats Bounce" -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 6, 10)), n, 0.95f),
                buildRowFromIndices(DrumVoice.RIM, tile(listOf(3, 6, 11, 14)), n, 0.80f),
                buildRowFromIndices(DrumVoice.SHAKER, tile((0..15).toList()), n, 0.52f),
                buildRowFromIndices(DrumVoice.BONGO, euclideanIndices(n, (n * 5) / 16, 1), n, 0.72f),
                buildRowFromIndices(DrumVoice.TOM, tile(listOf(13, 15)), n, 0.68f),
            )
            else -> listOf(
                buildRowFromIndices(DrumVoice.KICK, tile(listOf(0, 4, 8, 12)), n, 0.95f),
                buildRowFromIndices(DrumVoice.SNARE, tile(listOf(4, 12)), n, 0.80f),
                buildRowFromIndices(DrumVoice.CLAP, tile(listOf(4, 12)), n, 0.68f),
                buildRowFromIndices(DrumVoice.HI_HAT, tile(listOf(2, 6, 10, 14)), n, 0.65f),
                buildRowFromIndices(DrumVoice.OPEN_HAT, tile(listOf(6, 14)), n, 0.58f),
                buildRowFromIndices(DrumVoice.SHAKER, tile(listOf(1, 3, 5, 7, 9, 11, 13, 15)), n, 0.44f),
                buildRowFromIndices(DrumVoice.PERC, tile(listOf(3, 11, 15)), n, 0.60f),
            )
        }

        // Ensure all 13 drum voices exist for complete kit access
        val byVoice = rows.associateBy { it.voice }
        val complete = DrumVoice.entries.map { v -> byVoice[v] ?: buildEmptyRow(v, n) }
        return DrumPatternBank(slot = slot, stepCount = n, rows = complete)
    }

    private fun euclideanIndices(steps: Int, pulses: Int, rotation: Int): List<Int> {
        return euclideanPattern(steps, pulses, rotation)
            .mapIndexedNotNull { idx, on -> if (on) idx else null }
    }

    fun resizeRow(row: DrumPatternRow, targetSteps: Int): DrumPatternRow {
        val n = sanitizeStepCount(targetSteps)
        val current = row.normalizedDetails()
        val resized = List(n) { idx -> current[idx % current.size] }
        return row.copy(
            steps = resized.map { it.active },
            accentVelocity = resized.map { it.velocity },
            stepDetails = resized,
        )
    }

    fun reverseRow(row: DrumPatternRow): DrumPatternRow {
        val rev = row.normalizedDetails().reversed()
        return row.copy(steps = rev.map { it.active }, accentVelocity = rev.map { it.velocity }, stepDetails = rev)
    }

    fun shiftRow(row: DrumPatternRow, delta: Int): DrumPatternRow {
        val cur = row.normalizedDetails()
        val n = cur.size
        val shifted = List(n) { idx -> cur[((idx - delta) % n + n) % n] }
        return row.copy(steps = shifted.map { it.active }, accentVelocity = shifted.map { it.velocity }, stepDetails = shifted)
    }

    fun duplicateFirstBar(row: DrumPatternRow): DrumPatternRow {
        val cur = row.normalizedDetails()
        val n = cur.size
        if (n <= 16) return row
        val bar = cur.take(16)
        val tiled = List(n) { idx -> bar[idx % 16] }
        return row.copy(steps = tiled.map { it.active }, accentVelocity = tiled.map { it.velocity }, stepDetails = tiled)
    }

    fun applyEuclidean(row: DrumPatternRow, pulses: Int, rotation: Int = 0): DrumPatternRow {
        val n = row.steps.size.coerceAtLeast(16)
        val pattern = euclideanPattern(n, pulses, rotation)
        val details = pattern.mapIndexed { i, on ->
            DrumStepDetail(active = on, velocity = if (on && i % 4 == 0) 0.92f else 0.78f, accent = on && i % 4 == 0)
        }
        return row.copy(steps = pattern, accentVelocity = details.map { it.velocity }, stepDetails = details)
    }

    fun humanizeRow(row: DrumPatternRow, amount: Float, seed: Long): DrumPatternRow {
        val rng = Random(seed)
        val amt = amount.coerceIn(0f, 1f)
        val details = row.normalizedDetails().map { d ->
            if (!d.active) d
            else d.copy(
                velocity = (d.velocity + (rng.nextFloat() * 2f - 1f) * 0.16f * amt).coerceIn(0.25f, 1f),
                microTimingMs = ((rng.nextFloat() * 2f - 1f) * 18f * amt).toInt().coerceIn(-25, 25),
            )
        }
        return row.copy(steps = details.map { it.active }, accentVelocity = details.map { it.velocity }, stepDetails = details)
    }

    fun applyFillToLastBeat(bank: DrumPatternBank): DrumPatternBank {
        val n = sanitizeStepCount(bank.stepCount)
        val startFill = (n - 4).coerceAtLeast(0)
        val nextRows = bank.rows.map { row ->
            if (row.locked) row
            else if (row.voice == DrumVoice.SNARE || row.voice == DrumVoice.TOM) {
                val det = row.normalizedDetails(n).toMutableList()
                for (i in startFill until n) {
                    val ramp = 0.55f + 0.45f * ((i - startFill + 1) / 4f)
                    det[i] = DrumStepDetail(
                        active = true,
                        velocity = ramp.coerceIn(0.4f, 1f),
                        ratchet = if (i == n - 1 && row.voice == DrumVoice.SNARE) 2 else 1,
                        accent = i == n - 1,
                    )
                }
                row.copy(steps = det.map { it.active }, accentVelocity = det.map { it.velocity }, stepDetails = det)
            } else row
        }
        return bank.copy(rows = nextRows)
    }

    fun mutateBank(bank: DrumPatternBank, amount: Float = 0.25f, seed: Long = System.currentTimeMillis()): DrumPatternBank {
        val rng = Random(seed)
        val n = sanitizeStepCount(bank.stepCount)
        val amt = amount.coerceIn(0.05f, 0.75f)
        val nextRows = bank.rows.map { row ->
            if (row.locked || row.voice == DrumVoice.KICK) row
            else {
                val det = row.normalizedDetails(n).mapIndexed { idx, d ->
                    when {
                        d.active && rng.nextFloat() < amt * 0.25f && idx % 4 != 0 ->
                            d.copy(probability = (d.probability - 20).coerceIn(55, 100))
                        !d.active && rng.nextFloat() < amt * 0.18f && row.voice in setOf(DrumVoice.HI_HAT, DrumVoice.SHAKER, DrumVoice.PERC, DrumVoice.RIM) ->
                            DrumStepDetail(active = true, velocity = 0.48f + rng.nextFloat() * 0.28f, probability = 80)
                        else -> d
                    }
                }
                row.copy(steps = det.map { it.active }, accentVelocity = det.map { it.velocity }, stepDetails = det)
            }
        }
        return bank.copy(rows = nextRows)
    }
}
