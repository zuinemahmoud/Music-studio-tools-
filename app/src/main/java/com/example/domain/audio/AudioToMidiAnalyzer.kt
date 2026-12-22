package com.example.domain.audio

import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.TranscribedMidiNote
import com.example.domain.music.MusicTheory
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Lightweight, honest **Monophonic** Audio-to-MIDI Pitch & Onset Analyzer.
 *
 * Uses normalized autocorrelation + RMS energy gating in pure Kotlin so it runs
 * completely offline on modest ARM64 Android devices without heavy ML models.
 *
 * IMPORTANT: Strictly designed for **monophonic** leads, basslines, or humming.
 * Does NOT claim polyphonic chord separation (which requires a dedicated ML model
 * such as Basic Pitch).
 */
object AudioToMidiAnalyzer {

    fun analyzeMonophonicPcm(
        pcm: ShortArray,
        sampleRate: Int,
        bpm: Int,
        quantizeKey: MusicalKey? = null,
        quantizeScale: MusicalScale? = null,
    ): List<TranscribedMidiNote> {
        if (pcm.isEmpty() || sampleRate <= 0) return emptyList()
        val stepDurationSec = (60.0 / bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (sampleRate * stepDurationSec).toInt().coerceAtLeast(256)
        val totalSteps = (pcm.size / samplesPerStep).coerceIn(1, 16)

        val results = mutableListOf<TranscribedMidiNote>()
        for (step in 0 until totalSteps) {
            val start = step * samplesPerStep
            val end = (start + samplesPerStep).coerceAtMost(pcm.size)
            val window = pcm.sliceArray(start until end)
            val rms = computeRms(window)
            if (rms < 0.035) continue // Silence / noise gate

            val (freqHz, confidence) = estimatePitchAutocorrelation(window, sampleRate)
            if (freqHz < 55.0 || freqHz > 1800.0 || confidence < 0.45f) continue

            val rawMidi = (69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))).roundToInt().coerceIn(28, 92)
            val finalMidi = if (quantizeKey != null && quantizeScale != null) {
                MusicTheory.quantizeToScale(rawMidi, quantizeKey, quantizeScale)
            } else rawMidi

            // Merge consecutive identical pitch detections into sustained notes
            val prev = results.lastOrNull()
            if (prev != null && prev.midiNote == finalMidi && prev.startStep + prev.durationSteps == step) {
                results[results.lastIndex] = prev.copy(
                    durationSteps = prev.durationSteps + 1,
                    confidence = ((prev.confidence + confidence) / 2f).coerceIn(0f, 1f),
                )
            } else {
                results.add(
                    TranscribedMidiNote(
                        midiNote = finalMidi,
                        startStep = step,
                        durationSteps = 1,
                        confidence = confidence.coerceIn(0f, 1f),
                        frequencyHz = freqHz,
                    )
                )
            }
        }
        return results
    }

    private fun computeRms(samples: ShortArray): Double {
        if (samples.isEmpty()) return 0.0
        var sum = 0.0
        for (s in samples) {
            val v = s / 32768.0
            sum += v * v
        }
        return sqrt(sum / samples.size)
    }

    private fun estimatePitchAutocorrelation(samples: ShortArray, sampleRate: Int): Pair<Double, Float> {
        val minLag = (sampleRate / 1200.0).toInt().coerceAtLeast(8)
        val maxLag = (sampleRate / 60.0).toInt().coerceAtMost(samples.size / 2)
        if (maxLag <= minLag) return 0.0 to 0f

        var zeroLag = 0.0
        val n = samples.size - maxLag
        if (n <= 32) return 0.0 to 0f
        for (i in 0 until n) {
            val v = samples[i] / 32768.0
            zeroLag += v * v
        }
        if (zeroLag <= 1e-6) return 0.0 to 0f

        val corrs = DoubleArray(maxLag + 1)
        var maxCorr = 0.0
        for (lag in minLag..maxLag) {
            var corr = 0.0
            for (i in 0 until n) {
                corr += (samples[i] / 32768.0) * (samples[i + lag] / 32768.0)
            }
            val normalized = corr / zeroLag
            corrs[lag] = normalized
            if (normalized > maxCorr) maxCorr = normalized
        }
        if (maxCorr <= 0.1) return 0.0 to 0f

        // Prefer the FIRST local maximum reaching at least 85% of the global peak
        // (avoids octave-down subharmonic lock on periodic waveforms like sine waves).
        val threshold = maxCorr * 0.85
        var bestLag = minLag
        var bestCorr = maxCorr
        for (lag in (minLag + 1) until maxLag) {
            val v = corrs[lag]
            if (v >= threshold && v >= corrs[lag - 1] && v >= corrs[lag + 1]) {
                bestLag = lag
                bestCorr = v
                break
            }
        }
        if (bestLag == minLag) {
            bestLag = (minLag..maxLag).maxByOrNull { corrs[it] } ?: minLag
            bestCorr = corrs[bestLag]
        }

        val freq = sampleRate.toDouble() / bestLag.toDouble()
        return freq to bestCorr.toFloat().coerceIn(0f, 1f)
    }
}
