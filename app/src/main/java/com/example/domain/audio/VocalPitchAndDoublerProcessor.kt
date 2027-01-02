package com.example.domain.audio

import com.example.domain.model.MusicalKey
import com.example.domain.model.MusicalScale
import com.example.domain.music.MusicTheory
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class ProcessedStereoAudio(
    val left: ShortArray,
    val right: ShortArray,
    val sampleRate: Int,
)

/**
 * Pure-Kotlin YIN pitch estimator, scale-locked OLA pitch correction, and stereo chorus doubler.
 */
object VocalPitchAndDoublerProcessor {

    fun estimateFundamentalHz(
        samples: FloatArray,
        startOffset: Int,
        windowSize: Int,
        sampleRate: Int,
    ): Float? {
        if (samples.isEmpty() || startOffset < 0 || startOffset + windowSize > samples.size) return null
        val halfWin = (windowSize / 2).coerceAtLeast(32)
        val minLag = (sampleRate / 950.0).toInt().coerceAtLeast(8)
        val maxLag = (sampleRate / 70.0).toInt().coerceAtMost(halfWin - 1)
        if (maxLag <= minLag) return null

        var rmsSum = 0.0
        for (i in 0 until halfWin) {
            val s = samples[startOffset + i].toDouble()
            rmsSum += s * s
        }
        if (rmsSum / halfWin < 1e-5) return null

        val diff = DoubleArray(maxLag + 1)
        for (tau in minLag..maxLag) {
            var sum = 0.0
            for (j in 0 until halfWin) {
                val d = samples[startOffset + j] - samples[startOffset + j + tau]
                sum += d * d
            }
            diff[tau] = sum
        }

        val cmndf = DoubleArray(maxLag + 1)
        cmndf[0] = 1.0
        var runningSum = 0.0
        for (tau in 1..maxLag) {
            runningSum += diff[tau]
            cmndf[tau] = if (runningSum > 1e-9) (diff[tau] * tau) / runningSum else 1.0
        }

        val threshold = 0.22
        var bestTau = -1
        for (tau in minLag until maxLag) {
            if (cmndf[tau] < threshold) {
                var localMin = tau
                while (localMin + 1 <= maxLag && cmndf[localMin + 1] < cmndf[localMin]) {
                    localMin++
                }
                bestTau = localMin
                break
            }
        }
        if (bestTau < 0) {
            var minVal = Double.MAX_VALUE
            for (tau in minLag..maxLag) {
                if (cmndf[tau] < minVal) {
                    minVal = cmndf[tau]
                    bestTau = tau
                }
            }
            if (minVal > 0.45) return null
        }

        val refinedTau = if (bestTau in (minLag + 1) until maxLag) {
            val s0 = cmndf[bestTau - 1]
            val s1 = cmndf[bestTau]
            val s2 = cmndf[bestTau + 1]
            val denom = 2.0 * (2.0 * s1 - s2 - s0)
            if (abs(denom) > 1e-9) bestTau + (s2 - s0) / denom else bestTau.toDouble()
        } else {
            bestTau.toDouble()
        }

        return if (refinedTau > 1.0) (sampleRate / refinedTau).toFloat() else null
    }

    fun processPitchCorrectionAndDoubler(
        pcmMono: ShortArray,
        sampleRate: Int,
        rootKey: MusicalKey,
        scale: MusicalScale,
        pitchCorrectionAmount: Float,
        doublerAmount: Float,
    ): ProcessedStereoAudio {
        if (pcmMono.isEmpty()) {
            return ProcessedStereoAudio(ShortArray(0), ShortArray(0), sampleRate)
        }
        val n = pcmMono.size
        val floatIn = FloatArray(n) { pcmMono[it] / 32768f }
        val corrected = if (pitchCorrectionAmount > 0.02f) {
            applyScalePitchCorrection(floatIn, sampleRate, rootKey, scale, pitchCorrectionAmount.coerceIn(0f, 1f))
        } else {
            floatIn
        }

        val outL = FloatArray(n)
        val outR = FloatArray(n)
        val dAmt = doublerAmount.coerceIn(0f, 1f)
        if (dAmt <= 0.02f) {
            for (i in 0 until n) {
                outL[i] = corrected[i]
                outR[i] = corrected[i]
            }
        } else {
            val baseDelayL = (sampleRate * 0.011).toInt().coerceAtLeast(16)
            val baseDelayR = (sampleRate * 0.018).toInt().coerceAtLeast(24)
            val modDepth = (sampleRate * 0.0035).toFloat()
            for (i in 0 until n) {
                val dry = corrected[i]
                val t = i.toDouble() / sampleRate
                val modL = baseDelayL + sin(2.0 * PI * 1.15 * t).toFloat() * modDepth
                val modR = baseDelayR + cos(2.0 * PI * 1.45 * t).toFloat() * modDepth
                val wetL = readInterpolated(corrected, i - modL)
                val wetR = readInterpolated(corrected, i - modR)
                outL[i] = dry * (1f - dAmt * 0.25f) + wetL * (dAmt * 0.55f) - wetR * (dAmt * 0.14f)
                outR[i] = dry * (1f - dAmt * 0.25f) + wetR * (dAmt * 0.55f) - wetL * (dAmt * 0.14f)
            }
        }

        val pcmL = ShortArray(n) { (outL[it].coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort() }
        val pcmR = ShortArray(n) { (outR[it].coerceIn(-1f, 1f) * 32767f).roundToInt().coerceIn(-32767, 32767).toShort() }
        return ProcessedStereoAudio(pcmL, pcmR, sampleRate)
    }

    private fun applyScalePitchCorrection(
        input: FloatArray,
        sampleRate: Int,
        rootKey: MusicalKey,
        scale: MusicalScale,
        amount: Float,
    ): FloatArray {
        val n = input.size
        val winSize = 1024
        val hop = 256
        if (n < winSize) return input.copyOf()

        val out = FloatArray(n)
        val norm = FloatArray(n)
        val hann = FloatArray(winSize) { i -> (0.5 * (1.0 - cos(2.0 * PI * i / (winSize - 1)))).toFloat() }

        var pos = 0
        while (pos + winSize <= n) {
            val estHz = estimateFundamentalHz(input, pos, 768, sampleRate)
            val ratio = if (estHz != null && estHz in 65f..1100f) {
                val midiFloat = 69.0 + 12.0 * (ln(estHz / 440.0) / ln(2.0))
                val nearestMidi = midiFloat.roundToInt().coerceIn(24, 96)
                val targetMidi = MusicTheory.quantizeToScale(nearestMidi, rootKey, scale)
                val targetHz = MusicTheory.midiToFrequency(targetMidi)
                val rawRatio = (targetHz / estHz).coerceIn(0.75, 1.33)
                1.0 + (rawRatio - 1.0) * amount
            } else {
                1.0
            }

            val center = (winSize - 1) * 0.5
            for (k in 0 until winSize) {
                val srcOffset = center + (k - center) * ratio
                val srcIdx = (pos + srcOffset).toFloat().coerceIn(0f, (n - 1).toFloat())
                val s = readInterpolated(input, srcIdx)
                val w = hann[k]
                out[pos + k] += s * w
                norm[pos + k] += w
            }
            pos += hop
        }

        for (i in 0 until n) {
            out[i] = if (norm[i] > 1e-4f) out[i] / norm[i] else input[i]
        }
        return out
    }

    private fun readInterpolated(buf: FloatArray, pos: Float): Float {
        if (pos <= 0f) return buf[0]
        val last = buf.lastIndex
        if (pos >= last) return buf[last]
        val i0 = pos.toInt().coerceIn(0, last)
        val i1 = (i0 + 1).coerceIn(0, last)
        val frac = pos - i0
        return buf[i0] + (buf[i1] - buf[i0]) * frac
    }
}
