package com.example.domain.audio

import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.model.TranscribedMidiNote
import com.example.domain.music.MusicTheory
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioAnalysisReport(
    val notes: List<TranscribedMidiNote>,
    val detectedBpm: Int,
    val detectedKey: MusicalKey,
    val detectedScale: MusicalScale,
    val durationSec: Double,
    val modeLabel: String = "Monophonic (Autocorrelation)",
)

/**
 * Audio-to-MIDI Pitch, Onset, BPM & Key Analyzer with Monophonic and Polyphonic chord modes.
 *
 * Monophonic mode: Normalized autocorrelation + RMS energy onset detection.
 * Polyphonic mode: Multi-pitch spectral chromagram detection for chords and concurrent voices.
 */
object AudioToMidiAnalyzer {

    // Simplified Krumhansl-Schmuckler major/minor profiles
    private val majorProfile = doubleArrayOf(6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88)
    private val minorProfile = doubleArrayOf(6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17)

    fun analyzeFullReport(
        pcm: ShortArray,
        sampleRate: Int,
        fallbackBpm: Int = 120,
        sensitivity: Float = 0.5f, // 0..1 (higher detects quieter notes)
        confidenceThreshold: Float = 0.5f, // 0.3..0.95
        quantizeToDetectedKey: Boolean = true,
        overrideKey: MusicalKey? = null,
        overrideScale: MusicalScale? = null,
        maxSteps: Int = 64,
        polyphonic: Boolean = false,
    ): AudioAnalysisReport {
        val estBpm = estimateBpm(pcm, sampleRate, fallbackBpm)
        val rawNotes = if (polyphonic) {
            analyzePolyphonicPcm(
                pcm = pcm,
                sampleRate = sampleRate,
                bpm = estBpm,
                quantizeKey = overrideKey,
                quantizeScale = overrideScale,
                sensitivity = sensitivity,
                confidenceThreshold = confidenceThreshold,
                maxSteps = maxSteps,
            )
        } else {
            analyzeMonophonicPcm(
                pcm = pcm,
                sampleRate = sampleRate,
                bpm = estBpm,
                quantizeKey = overrideKey,
                quantizeScale = overrideScale,
                sensitivity = sensitivity,
                confidenceThreshold = confidenceThreshold,
                maxSteps = maxSteps,
            )
        }
        val (estKey, estScale) = estimateKeyAndScale(rawNotes)
        val finalNotes = if (quantizeToDetectedKey && overrideKey == null && rawNotes.isNotEmpty()) {
            rawNotes.map { n ->
                n.copy(midiNote = MusicTheory.quantizeToScale(n.midiNote, estKey, estScale))
            }
        } else rawNotes

        return AudioAnalysisReport(
            notes = finalNotes,
            detectedBpm = estBpm,
            detectedKey = overrideKey ?: estKey,
            detectedScale = overrideScale ?: estScale,
            durationSec = if (sampleRate > 0) pcm.size.toDouble() / sampleRate else 0.0,
            modeLabel = if (polyphonic) "Polyphonic (Spectral Chroma Chords)" else "Monophonic (Autocorrelation)",
        )
    }

    fun analyzePolyphonicPcm(
        pcm: ShortArray,
        sampleRate: Int,
        bpm: Int,
        quantizeKey: MusicalKey? = null,
        quantizeScale: MusicalScale? = null,
        sensitivity: Float = 0.5f,
        confidenceThreshold: Float = 0.40f,
        maxSteps: Int = 64,
        maxVoicesPerStep: Int = 4,
    ): List<TranscribedMidiNote> {
        if (pcm.isEmpty() || sampleRate <= 0) return emptyList()
        val stepDurationSec = (60.0 / bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (sampleRate * stepDurationSec).toInt().coerceAtLeast(256)
        val totalSteps = (pcm.size / samplesPerStep).coerceIn(1, maxSteps.coerceIn(16, 64))
        val rmsGate = (0.075 - sensitivity.coerceIn(0f, 1f) * 0.06).coerceIn(0.01, 0.08)

        val results = mutableListOf<TranscribedMidiNote>()
        val candidateMidis = (36..84).toList()

        for (step in 0 until totalSteps) {
            val start = step * samplesPerStep
            val end = (start + samplesPerStep).coerceAtMost(pcm.size)
            if (end - start < 128) continue
            val window = pcm.sliceArray(start until end)
            val rms = computeRms(window)
            if (rms < rmsGate) continue

            val energies = mutableListOf<Pair<Int, Double>>()
            for (midi in candidateMidis) {
                val freq = 440.0 * 2.0.pow((midi - 69) / 12.0)
                val omega = 2.0 * PI * freq / sampleRate
                var cosSum = 0.0
                var sinSum = 0.0
                val limit = window.size.coerceAtMost(1024)
                for (i in 0 until limit step 2) {
                    val s = window[i] / 32768.0
                    cosSum += s * cos(omega * i)
                    sinSum += s * sin(omega * i)
                }
                val energy = cosSum * cosSum + sinSum * sinSum
                energies.add(midi to energy)
            }

            val maxEnergy = energies.maxOfOrNull { it.second } ?: 0.0
            if (maxEnergy <= 1e-5 || maxEnergy.isNaN()) continue

            val threshold = maxEnergy * confidenceThreshold.coerceIn(0.2f, 0.9f)
            val sortedCandidates = energies
                .filter { it.second >= threshold }
                .sortedByDescending { it.second }

            val activeCandidates = mutableListOf<Pair<Int, Double>>()
            for (cand in sortedCandidates) {
                if (activeCandidates.size >= maxVoicesPerStep) break
                val isSpuriousHarmonic = activeCandidates.any { (baseMidi, baseEnergy) ->
                    val diff = cand.first - baseMidi
                    (diff == 12 || diff == 19 || diff == 24) && cand.second < baseEnergy * 0.72
                }
                if (!isSpuriousHarmonic) {
                    activeCandidates.add(cand)
                }
            }

            for ((midi, energy) in activeCandidates) {
                val finalMidi = if (quantizeKey != null && quantizeScale != null) {
                    MusicTheory.quantizeToScale(midi, quantizeKey, quantizeScale)
                } else midi

                val conf = (energy / maxEnergy).toFloat().coerceIn(0.2f, 1.0f)
                val existing = results.find { it.midiNote == finalMidi && it.startStep + it.durationSteps == step }
                if (existing != null) {
                    val idx = results.indexOf(existing)
                    results[idx] = existing.copy(
                        durationSteps = existing.durationSteps + 1,
                        confidence = ((existing.confidence + conf) / 2f).coerceIn(0f, 1f),
                    )
                } else {
                    results.add(
                        TranscribedMidiNote(
                            midiNote = finalMidi,
                            startStep = step,
                            durationSteps = 1,
                            confidence = conf,
                            frequencyHz = 440.0 * 2.0.pow((finalMidi - 69) / 12.0),
                        )
                    )
                }
            }
        }
        return results
    }

    fun analyzeMonophonicPcm(
        pcm: ShortArray,
        sampleRate: Int,
        bpm: Int,
        quantizeKey: MusicalKey? = null,
        quantizeScale: MusicalScale? = null,
        sensitivity: Float = 0.5f,
        confidenceThreshold: Float = 0.45f,
        maxSteps: Int = 64,
    ): List<TranscribedMidiNote> {
        if (pcm.isEmpty() || sampleRate <= 0) return emptyList()
        val stepDurationSec = (60.0 / bpm.coerceIn(60, 200)) / 4.0
        val samplesPerStep = (sampleRate * stepDurationSec).toInt().coerceAtLeast(256)
        val totalSteps = (pcm.size / samplesPerStep).coerceIn(1, maxSteps.coerceIn(16, 64))
        // Higher sensitivity lowers the RMS noise gate
        val rmsGate = (0.075 - sensitivity.coerceIn(0f, 1f) * 0.06).coerceIn(0.01, 0.08)

        val results = mutableListOf<TranscribedMidiNote>()
        for (step in 0 until totalSteps) {
            val start = step * samplesPerStep
            val end = (start + samplesPerStep).coerceAtMost(pcm.size)
            val window = pcm.sliceArray(start until end)
            val rms = computeRms(window)
            if (rms < rmsGate) continue

            val (freqHz, confidence) = estimatePitchAutocorrelation(window, sampleRate)
            if (freqHz < 55.0 || freqHz > 1800.0 || confidence < confidenceThreshold.coerceIn(0.2f, 0.95f)) continue

            val rawMidi = (69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))).roundToInt().coerceIn(28, 92)
            val finalMidi = if (quantizeKey != null && quantizeScale != null) {
                MusicTheory.quantizeToScale(rawMidi, quantizeKey, quantizeScale)
            } else rawMidi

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

    fun estimateBpm(pcm: ShortArray, sampleRate: Int, fallbackBpm: Int = 120): Int {
        if (pcm.size < sampleRate || sampleRate <= 0) return fallbackBpm.coerceIn(60, 200)
        val hop = (sampleRate / 50).coerceAtLeast(128) // 20ms frames
        val frameCount = pcm.size / hop
        if (frameCount < 40) return fallbackBpm.coerceIn(60, 200)

        val energy = DoubleArray(frameCount) { f ->
            var sum = 0.0
            val base = f * hop
            for (i in 0 until hop) {
                val s = pcm[base + i] / 32768.0
                sum += s * s
            }
            sqrt(sum / hop)
        }
        val flux = DoubleArray(frameCount) { f ->
            if (f == 0) 0.0 else (energy[f] - energy[f - 1]).coerceAtLeast(0.0)
        }
        val fps = sampleRate.toDouble() / hop.toDouble()
        val minLag = (fps * 60.0 / 180.0).toInt().coerceAtLeast(4)
        val maxLag = (fps * 60.0 / 70.0).toInt().coerceAtMost(frameCount / 2)
        if (maxLag <= minLag) return fallbackBpm.coerceIn(60, 200)

        var bestLag = (fps * 60.0 / fallbackBpm.coerceIn(60, 200)).toInt()
        var bestScore = -1.0
        for (lag in minLag..maxLag) {
            var score = 0.0
            val limit = frameCount - lag
            for (i in 0 until limit) {
                score += flux[i] * flux[i + lag]
            }
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        if (bestScore <= 1e-4) return fallbackBpm.coerceIn(60, 200)
        return (60.0 * fps / bestLag.toDouble()).roundToInt().coerceIn(60, 200)
    }

    fun estimateKeyAndScale(notes: List<TranscribedMidiNote>): Pair<MusicalKey, MusicalScale> {
        if (notes.isEmpty()) return MusicalKey.C to MusicalScale.MINOR
        val hist = DoubleArray(12)
        notes.forEach { n ->
            val pc = ((n.midiNote % 12) + 12) % 12
            hist[pc] += n.durationSteps * n.confidence.toDouble()
        }
        var bestRoot = 0
        var bestScale = MusicalScale.MINOR
        var bestCorr = Double.NEGATIVE_INFINITY
        for (root in 0 until 12) {
            val maj = profileScore(hist, majorProfile, root)
            if (maj > bestCorr) {
                bestCorr = maj
                bestRoot = root
                bestScale = MusicalScale.MAJOR
            }
            val min = profileScore(hist, minorProfile, root)
            if (min > bestCorr) {
                bestCorr = min
                bestRoot = root
                bestScale = MusicalScale.MINOR
            }
        }
        val key = MusicalKey.entries.firstOrNull { it.semitoneOffset == bestRoot } ?: MusicalKey.C
        return key to bestScale
    }

    private fun profileScore(hist: DoubleArray, profile: DoubleArray, root: Int): Double {
        var score = 0.0
        for (i in 0 until 12) {
            score += hist[(root + i) % 12] * profile[i]
        }
        return score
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
