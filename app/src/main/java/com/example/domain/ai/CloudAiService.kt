package com.example.domain.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

/**
 * Optional Cloud AI adapter backed by Firebase AI Logic (Gemini).
 * Emits raw, schema-constrained JSON matching [com.example.domain.model.MusicProjectPlan],
 * which MUST still pass through [PlanSchemaValidator] before touching any DSP module.
 */
class CloudAiService {
    companion object {
        private const val TAG = "CloudAiService"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded",
        )
    }

    private val planResponseSchema = Schema.obj(
        properties = mapOf(
            "schemaVersion" to Schema.integer(description = "Must be 1"),
            "title" to Schema.string(description = "Evocative track title"),
            "genre" to Schema.string(description = "Music genre e.g. Deep House, Synthwave, Techno, Ambient"),
            "bpm" to Schema.integer(description = "Tempo between 60 and 200 BPM"),
            "key" to Schema.string(description = "Root pitch class e.g. C, F#, A"),
            "scale" to Schema.string(description = "MINOR, MAJOR, DORIAN, PHRYGIAN, HARMONIC_MINOR, or PENTATONIC_MINOR"),
            "swing" to Schema.double(description = "Swing fraction between 0.0 and 0.45"),
            "mood" to Schema.string(description = "Short mood label"),
            "chordProgression" to Schema.array(Schema.string(), description = "4 to 8 chord symbols like F#m7, Dmaj7, Bm7, C#m7"),
            "activeTracks" to Schema.array(Schema.string(), description = "Subset of DRUMS, PERCUSSIONS, SUB_BASS, MAIN_BASS, CHORDS, MAIN_MELODY, ARPEGGIATOR, ATMOSPHERIC_PADS, FX"),
            "drumPatternKick" to Schema.array(Schema.integer(), description = "Step indices 0..15 for Kick"),
            "drumPatternSnare" to Schema.array(Schema.integer(), description = "Step indices 0..15 for Snare"),
            "drumPatternHiHat" to Schema.array(Schema.integer(), description = "Step indices 0..15 for Hi-Hat"),
            "drumPatternPerc" to Schema.array(Schema.integer(), description = "Step indices 0..15 for Percussion"),
            "bassDensity" to Schema.double(description = "0.1 to 1.0"),
            "melodyDensity" to Schema.double(description = "0.1 to 1.0"),
            "arpEnabled" to Schema.boolean(description = "Whether arpeggiator is enabled"),
            "arrangementOrder" to Schema.array(Schema.string(), description = "Ordered sections from INTRO, GROOVE_INTRO, MAIN, BUILD_UP, DROP, BREAKDOWN, SECOND_DROP, OUTRO"),
            "mixSidechain" to Schema.double(description = "0.0 to 0.9"),
            "mixReverb" to Schema.double(description = "0.05 to 0.75"),
            "masteringTargetLufs" to Schema.double(description = "-18.0 to -7.0"),
            "creativeRationale" to Schema.string(description = "Concise explanation of musical decisions"),
        ),
    )

    private fun buildSystemPrompt() = content {
        text(
            "You are the Music Planner inside Melody Lab Studio, an Android DAW. " +
                "Translate the user's musical brief (French or English) strictly into a valid MusicProjectPlan JSON object matching the schema. " +
                "Set schemaVersion to 1. Never include executable code, shell commands, or markdown."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = planResponseSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = buildSystemPrompt(),
        )
    }

    private val fallbackPlannerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = buildSystemPrompt(),
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryPlannerModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackPlannerModel) }
    }

    suspend fun generatePlanJson(brief: String, memorySummary: String): Result<String> {
        return try {
            val prompt = buildString {
                appendLine("Musical brief: $brief")
                if (memorySummary.isNotBlank()) {
                    appendLine("User musical preferences: $memorySummary")
                }
            }
            val json = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }
            if (json.isBlank()) {
                Result.failure(IllegalStateException("Cloud AI returned an empty plan."))
            } else {
                Result.success(json)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Cloud AI plan generation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Cloud AI plan generation failed", e)
            Result.failure(e)
        }
    }
}
