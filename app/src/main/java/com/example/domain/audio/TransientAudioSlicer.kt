package com.example.domain.audio

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Represents a sliced transient region inside an audio sample, ready to audition or assign to a Drum Pad.
 */
data class AudioSlice(
    val index: Int,
    val startSample: Int,
    val endSample: Int,
    val sampleRate: Int,
    val peakAmplitude: Float,
    val pcmMono: ShortArray,
    val previewPeaks: FloatArray,
) {
    val durationMs: Int
        get() = if (sampleRate > 0) ((pcmMono.size * 1000L) / sampleRate).toInt() else 0
}

/**
 * Pure-Kotlin Transient Audio Slicer with RMS energy onset flux detection,
 * adaptive local threshold, zero-crossing snapping to avoid clicks, and equal-grid slicing mode.
 */
object TransientAudioSlicer {

    fun sliceByTransients(
        pcm: ShortArray,
        sampleRate: Int,
        sensitivity: Float = 0.55f,
        minSliceMs: Int = 85,
        maxSlices: Int = 8,
    ): List<AudioSlice> {
        if (pcm.isEmpty() || sampleRate <= 0) return emptyList()
        val safeMax = maxSlices.coerceIn(2, 16)
        val hop = (sampleRate * 0.008).toInt().coerceAtLeast(64)
        val window = (sampleRate * 0.016).toInt().coerceAtLeast(hop)
        if (pcm.size <= hop * 2) {
            return sliceEqualGrid(pcm, sampleRate, 1)
        }

        val frameCount = ((pcm.size - window).coerceAtLeast(1) / hop) + 1
        val energies = FloatArray(frameCount)
        var maxEnergy = 1e-5f
        for (f in 0 until frameCount) {
            val start = (f * hop).coerceIn(0, pcm.lastIndex)
            val end = (start + window).coerceAtMost(pcm.size)
            var sum = 0f
            for (i in start until end) {
                val a = abs(pcm[i].toFloat()) / 32768f
                sum += a * a
            }
            val rms = kotlin.math.sqrt(sum / (end - start).coerceAtLeast(1))
            energies[f] = rms
            if (rms > maxEnergy) maxEnergy = rms
        }

        val sens = sensitivity.coerceIn(0f, 1f)
        // Lower threshold multiplier & lower floor at high sensitivity
        val spikeMult = 2.4f - sens * 1.25f
        val absFloor = maxEnergy * (0.28f - sens * 0.21f).coerceIn(0.04f, 0.30f)
        val minSliceSamples = (sampleRate * (minSliceMs.coerceIn(35, 500) / 1000.0)).toInt().coerceAtLeast(hop)

        val candidates = mutableListOf<Pair<Int, Float>>()
        var prevAvg = energies.firstOrNull() ?: 0f
        for (f in 1 until frameCount - 1) {
            val cur = energies[f]
            val flux = (cur - energies[f - 1]).coerceAtLeast(0f)
            val isLocalPeak = cur >= energies[f - 1] && cur >= energies[f + 1]
            if (isLocalPeak && cur > absFloor && (cur > prevAvg * spikeMult || flux > absFloor * 0.75f)) {
                val rawSample = f * hop
                val snapped = snapToZeroCrossing(pcm, rawSample, (sampleRate * 0.005).toInt().coerceAtLeast(32))
                val lastStart = candidates.lastOrNull()?.first ?: 0
                if (snapped - lastStart >= minSliceSamples && pcm.size - snapped >= minSliceSamples / 2) {
                    candidates += snapped to (cur + flux)
                }
            }
            prevAvg = prevAvg * 0.72f + cur * 0.28f
        }

        val splitPoints = mutableListOf(0)
        if (candidates.size > safeMax - 1) {
            // Keep top (safeMax - 1) strongest transients sorted chronologically
            val strongest = candidates.sortedByDescending { it.second }
                .take(safeMax - 1)
                .map { it.first }
                .sorted()
            splitPoints += strongest
        } else if (candidates.isNotEmpty()) {
            splitPoints += candidates.map { it.first }
        } else {
            // Fallback to smart equal-grid chop if sample is sustained/flat
            return sliceEqualGrid(pcm, sampleRate, min(4, safeMax))
        }

        return buildSlicesFromPoints(pcm, sampleRate, splitPoints)
    }

    fun sliceEqualGrid(
        pcm: ShortArray,
        sampleRate: Int,
        sliceCount: Int = 4,
    ): List<AudioSlice> {
        if (pcm.isEmpty() || sampleRate <= 0) return emptyList()
        val count = sliceCount.coerceIn(1, 16)
        val step = (pcm.size / count).coerceAtLeast(1)
        val points = (0 until count).map { idx ->
            if (idx == 0) 0 else snapToZeroCrossing(pcm, idx * step, (sampleRate * 0.004).toInt().coerceAtLeast(16))
        }.distinct().sorted()
        return buildSlicesFromPoints(pcm, sampleRate, points)
    }

    private fun buildSlicesFromPoints(
        pcm: ShortArray,
        sampleRate: Int,
        startPoints: List<Int>,
    ): List<AudioSlice> {
        val sortedStarts = startPoints.filter { it in 0 until pcm.size }.distinct().sorted().ifEmpty { listOf(0) }
        return sortedStarts.mapIndexedNotNull { idx, start ->
            val end = if (idx < sortedStarts.lastIndex) sortedStarts[idx + 1] else pcm.size
            if (end - start < 64) return@mapIndexedNotNull null
            val slicePcm = pcm.copyOfRange(start, end)
            // Apply tiny 2ms micro fade-in/out to prevent clicks between slices
            applyMicroFades(slicePcm, (sampleRate * 0.002).toInt().coerceIn(8, slicePcm.size / 4))
            var peak = 0f
            for (s in slicePcm) {
                val a = abs(s.toFloat()) / 32768f
                if (a > peak) peak = a
            }
            AudioSlice(
                index = idx,
                startSample = start,
                endSample = end,
                sampleRate = sampleRate,
                peakAmplitude = peak.coerceIn(0f, 1f),
                pcmMono = slicePcm,
                previewPeaks = buildWavePreview(slicePcm, 24),
            )
        }
    }

    private fun snapToZeroCrossing(pcm: ShortArray, center: Int, radius: Int): Int {
        val lo = (center - radius).coerceIn(1, pcm.lastIndex)
        val hi = (center + radius).coerceIn(lo, pcm.lastIndex)
        var bestIdx = center.coerceIn(0, pcm.lastIndex)
        var bestAbs = abs(pcm[bestIdx].toInt())
        for (i in lo..hi) {
            val prev = pcm[i - 1].toInt()
            val cur = pcm[i].toInt()
            if ((prev <= 0 && cur >= 0) || (prev >= 0 && cur <= 0)) {
                return i
            }
            val mag = abs(cur)
            if (mag < bestAbs) {
                bestAbs = mag
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun applyMicroFades(pcm: ShortArray, fadeSamples: Int) {
        if (fadeSamples <= 1 || pcm.size < fadeSamples * 2) return
        for (i in 0 until fadeSamples) {
            val gIn = i.toFloat() / fadeSamples
            pcm[i] = (pcm[i] * gIn).toInt().toShort()
            val tailIdx = pcm.lastIndex - i
            pcm[tailIdx] = (pcm[tailIdx] * gIn).toInt().toShort()
        }
    }

    fun buildWavePreview(pcm: ShortArray, bins: Int = 64): FloatArray {
        if (pcm.isEmpty() || bins <= 0) return FloatArray(max(1, bins))
        val out = FloatArray(bins)
        val stride = (pcm.size.toFloat() / bins).coerceAtLeast(1f)
        for (b in 0 until bins) {
            val start = (b * stride).toInt().coerceIn(0, pcm.lastIndex)
            val end = ((b + 1) * stride).toInt().coerceIn(start + 1, pcm.size)
            var peak = 0f
            for (i in start until end) {
                val a = abs(pcm[i].toFloat()) / 32768f
                if (a > peak) peak = a
            }
            out[b] = peak.coerceIn(0f, 1f)
        }
        return out
    }
}
