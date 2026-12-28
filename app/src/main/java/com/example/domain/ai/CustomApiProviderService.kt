package com.example.domain.ai

import com.example.domain.diagnostics.StudioErrorLogger
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.DiscoveredModelInfo
import com.example.domain.model.FreeProviderTemplate
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class ChatMessageDto(
    val role: String = "assistant",
    val content: String = "",
)

@JsonClass(generateAdapter = true)
data class ChatCompletionRequestDto(
    val model: String,
    val temperature: Double,
    val max_tokens: Int,
    val messages: List<ChatMessageDto>,
    val stream: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class ChatChoiceDto(
    val message: ChatMessageDto? = null,
    val text: String? = null,
)

@JsonClass(generateAdapter = true)
data class ChatCompletionResponseDto(
    val choices: List<ChatChoiceDto>? = null,
)

data class ProviderCallResult(
    val ok: Boolean,
    val providerName: String,
    val content: String = "",
    val errorMessage: String? = null,
    val httpCode: Int? = null,
    val latencyMs: Long = 0L,
    val schemaValidated: Boolean = false,
)

/**
 * OpenAI-compatible HTTP client supporting custom providers (baseUrl, endpoint, modelId),
 * structured MusicProjectPlan connection testing, automatic model discovery with free-model
 * detection/filtering (OpenRouter pricing/":free", Groq, HuggingFace, Ollama LAN, Gemini),
 * TLS-by-default enforcement, bounded reads, and automatic priority-based failover.
 *
 * Uses pure-Kotlin Moshi serialization (works identically on Android & JVM unit tests).
 * API keys are resolved via a lambda from [com.example.domain.security.KeystoreSecretVault]
 * and are NEVER logged or stored inside provider metadata.
 */
class CustomApiProviderService(
    private val baseClient: OkHttpClient = OkHttpClient(),
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
    private val retryBackoffMs: Long = 350L,
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val requestAdapter = moshi.adapter(ChatCompletionRequestDto::class.java)
    private val responseAdapter = moshi.adapter(ChatCompletionResponseDto::class.java)
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun testConnection(
        provider: CustomAiProvider,
        apiKey: String?,
        validator: PlanSchemaValidator = PlanSchemaValidator(),
    ): ProviderCallResult {
        val systemPrompt = "You are a JSON API health check for Melody Lab Studio. Return ONLY valid raw JSON matching MusicProjectPlan, no markdown."
        val userPrompt = """Return strictly one JSON object: {"schemaVersion":2,"title":"Health Check","genre":"Deep House","bpm":124,"key":"F#","scale":"MINOR","swing":0.14,"mood":"Hypnotic","chordProgression":["F#m7","Dmaj7","Bm7","C#m7"],"activeTracks":["DRUMS","MAIN_BASS","CHORDS","MAIN_MELODY"],"drumPatternKick":[0,4,8,12],"drumPatternSnare":[4,12],"drumPatternHiHat":[2,6,10,14],"drumPatternPerc":[3,11],"arrangementOrder":["INTRO","GROOVE_INTRO","DROP","OUTRO"],"allowedCommands":["SET_TEMPO","SET_KEY_SCALE","UPDATE_CHORDS"]}"""
        val res = sendChatCompletion(
            provider = provider,
            apiKey = apiKey,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxTokens = 380,
        )
        if (!res.ok) return res

        val report = validator.validateJson(res.content, provider.name)
        return if (report.isValid && report.sanitizedPlan != null) {
            res.copy(schemaValidated = true)
        } else {
            res.copy(
                ok = false,
                schemaValidated = false,
                errorMessage = "Reachable (${res.latencyMs}ms) but returned invalid MusicProjectPlan JSON: ${report.errors.firstOrNull() ?: "schema mismatch"}",
            )
        }
    }

    suspend fun generatePlanJsonWithFailover(
        providers: List<CustomAiProvider>,
        keyLookup: (String) -> String?,
        brief: String,
        memorySummary: String,
        studioCatalogContext: String = "",
    ): ProviderCallResult {
        val systemPrompt = """
            You are the AI Music Director & Score Script Composer for Melody Lab Studio.
            You do NOT generate raw audio files — you generate precise musical metrics, harmony, drum grids, preset/sample assignments, arrangement, mastering targets, and Studio quick-action ideas.
            Output ONLY raw valid JSON (no markdown fences, no commentary) matching MusicProjectPlan:
            schemaVersion (2), title, genre, bpm (60..200), key (C,C#,D,D#,E,F,F#,G,G#,A,A#,B),
            scale (MINOR/MAJOR/DORIAN/PHRYGIAN/LYDIAN/MIXOLYDIAN/HARMONIC_MINOR/MELODIC_MINOR/PENTATONIC_MINOR/BLUES),
            swing (0..0.35), mood, targetDurationSec (30..300),
            chordProgression (array of 2-8 chords), activeTracks (array of TrackType names like DRUMS,PERCUSSIONS,SUB_BASS,MAIN_BASS,CHORDS,MAIN_MELODY,ARPEGGIATOR,ATMOSPHERIC_PADS,FX),
            drumPatternKick (step indices 0..15), drumPatternSnare (0..15), drumPatternHiHat (0..15), drumPatternPerc (0..15),
            bassDensity (0.2..1.0), melodyDensity (0.2..1.0), arpEnabled (bool),
            presetAssignments (optional map of TrackType->presetId from available presets),
            instrumentNotes (map of TrackType->sound/sample note),
            arrangementOrder (array like INTRO,GROOVE_INTRO,MAIN,BUILD_UP,DROP,BREAKDOWN,SECOND_DROP,OUTRO),
            mixSidechain (0..0.9), mixReverb (0..0.75), stereoWidth (0.3..0.95),
            masteringTargetLufs (-18..-7), masteringPreset (string),
            creativeRationale (string), suggestedQuickActions (array of short actionable tips/ideas),
            allowedCommands (subset of SET_TEMPO,SET_KEY_SCALE,UPDATE_CHORDS,REPLACE_TRACK_NOTES,REPLACE_DRUM_PATTERN,APPLY_SYNTH_PRESET,SET_ARRANGEMENT,APPLY_MIX,APPLY_MASTERING,GENERATE_SCRIPT,SAVE_SNAPSHOT).
            User preferences: $memorySummary
            $studioCatalogContext
        """.trimIndent()
        return sendWithFailover(
            providers = providers,
            keyLookup = keyLookup,
            systemPrompt = systemPrompt,
            userPrompt = brief,
            maxTokens = 1024,
        )
    }

    data class ModelDiscoveryResult(
        val ok: Boolean,
        val models: List<String> = emptyList(),
        val freeModels: List<String> = emptyList(),
        val modelDetails: List<DiscoveredModelInfo> = emptyList(),
        val endpointUsed: String = "",
        val latencyMs: Long = 0L,
        val errorMessage: String? = null,
    )

    /**
     * Automatically queries `/v1/models`, `/models`, and `/api/tags` (OpenAI, OpenRouter, Groq,
     * Ollama, HuggingFace, Gemini formats) with strict TLS-by-default/LAN-only guard and bounded reads,
     * flagging free/zero-cost models so users without paid plans can filter immediately.
     */
    suspend fun discoverModels(
        provider: CustomAiProvider,
        apiKey: String?,
    ): ModelDiscoveryResult = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trim().trimEnd('/')
        val candidates = listOfNotNull(
            if (base.endsWith("/v1")) "$base/models" else "$base/v1/models",
            "$base/models",
            "$base/api/tags", // Ollama native fallback
        ).distinct()

        val client = baseClient.newBuilder()
            .connectTimeout(provider.timeoutSec.toLong().coerceIn(5, 30), TimeUnit.SECONDS)
            .readTimeout(provider.timeoutSec.toLong().coerceIn(5, 30), TimeUnit.SECONDS)
            .build()

        val errors = mutableListOf<String>()
        for (url in candidates) {
            val (allowed, policyError) = isUrlAllowed(url)
            if (!allowed) {
                return@withContext ModelDiscoveryResult(
                    ok = false,
                    errorMessage = policyError ?: "URL rejected by transport security policy.",
                )
            }
            val reqBuilder = Request.Builder().url(url).get()
            if (!apiKey.isNullOrBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }
            val start = System.currentTimeMillis()
            try {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    if (!resp.isSuccessful) {
                        errors.add("$url -> HTTP ${resp.code}")
                        return@use
                    }
                    val raw = readBoundedUtf8(resp, MAX_CATALOG_BYTES)
                    if (raw == null) {
                        errors.add("$url -> response exceeded safety cap")
                        return@use
                    }
                    val detailed = parseDiscoveredModelsDetailed(raw, provider.baseUrl)
                    if (detailed.isNotEmpty()) {
                        val freeIds = detailed.filter { it.isFree }.map { it.id }
                        val allIds = (freeIds + detailed.filterNot { it.isFree }.map { it.id })
                            .distinct()
                            .take(200)
                        return@withContext ModelDiscoveryResult(
                            ok = true,
                            models = allIds,
                            freeModels = freeIds.distinct(),
                            modelDetails = detailed,
                            endpointUsed = url,
                            latencyMs = elapsed,
                        )
                    } else {
                        errors.add("$url -> no model IDs found")
                    }
                }
            } catch (e: Exception) {
                errors.add("$url -> ${e.localizedMessage ?: "error"}")
            }
        }
        ModelDiscoveryResult(
            ok = false,
            errorMessage = "Could not discover models (${errors.joinToString("; ")}). You can enter a model ID manually.",
        )
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseDiscoveredModelsDetailed(rawJson: String, baseUrl: String = ""): List<DiscoveredModelInfo> {
        val isLocal = isLocalLanUrl(baseUrl)
        val isKnownFreeHost = baseUrl.contains("groq.com", true) ||
            baseUrl.contains("huggingface.co", true) ||
            baseUrl.contains("mistral.ai", true) ||
            baseUrl.contains("generativelanguage.googleapis.com", true)

        val out = linkedMapOf<String, DiscoveredModelInfo>()
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull()
        val dataList = root?.get("data") as? List<*>
        dataList?.forEach { entry ->
            val obj = entry as? Map<*, *> ?: return@forEach
            val id = (obj["id"] as? String)?.trim().orEmpty()
            if (id.isBlank() || id.equals("list", true)) return@forEach
            val name = (obj["name"] as? String)?.trim().orEmpty().ifBlank { id }
            val pricing = obj["pricing"] as? Map<*, *>
            val promptPrice = pricing?.get("prompt")?.toString()?.toDoubleOrNull()
            val completionPrice = pricing?.get("completion")?.toString()?.toDoubleOrNull()
            val explicitlyFreePrice = promptPrice != null && completionPrice != null &&
                promptPrice == 0.0 && completionPrice == 0.0
            val explicitlyPaidPrice = (promptPrice != null && promptPrice > 0.0) ||
                (completionPrice != null && completionPrice > 0.0)
            val explicitFreeFlag = (obj["free"] as? Boolean == true) ||
                (obj["tier"] as? String)?.equals("free", true) == true
            val isFree = !explicitlyPaidPrice && (
                isLocal ||
                    explicitlyFreePrice ||
                    explicitFreeFlag ||
                    isLikelyFreeModel(id, baseUrl) ||
                    (pricing == null && isKnownFreeHost)
                )
            val summary = when {
                isLocal -> "Local 0$"
                explicitlyFreePrice || id.contains(":free", true) -> "Free (0$)"
                isFree -> "Free tier"
                promptPrice != null -> "Paid"
                else -> ""
            }
            out[id] = DiscoveredModelInfo(id = id, name = name, isFree = isFree, priceSummary = summary)
        }

        val modelsList = root?.get("models") as? List<*>
        modelsList?.forEach { entry ->
            val obj = entry as? Map<*, *> ?: return@forEach
            val rawId = (obj["name"] as? String) ?: (obj["model"] as? String) ?: (obj["id"] as? String)
            val id = rawId?.removePrefix("models/")?.trim().orEmpty()
            if (id.isBlank()) return@forEach
            val isFree = isLocal || isLikelyFreeModel(id, baseUrl) || isKnownFreeHost
            val summary = if (isLocal) "Local 0$" else if (isFree) "Free tier" else ""
            out.putIfAbsent(id, DiscoveredModelInfo(id = id, name = id, isFree = isFree, priceSummary = summary))
        }

        // Fallback regex extraction if response structure differs slightly
        if (out.isEmpty()) {
            parseDiscoveredModels(rawJson).forEach { id ->
                val isFree = isLocal || isLikelyFreeModel(id, baseUrl) || isKnownFreeHost
                out[id] = DiscoveredModelInfo(
                    id = id,
                    name = id,
                    isFree = isFree,
                    priceSummary = if (isLocal) "Local 0$" else if (isFree) "Free" else "",
                )
            }
        }

        // Sort free models first so zero-cost models are never hidden past truncation limits
        return out.values.sortedWith(compareByDescending<DiscoveredModelInfo> { it.isFree }.thenBy { it.id })
    }

    internal fun parseDiscoveredModels(rawJson: String): List<String> {
        val found = linkedSetOf<String>()
        // OpenAI format: {"data":[{"id":"gpt-4o-mini"}, ...]}
        Regex("\"id\"\\s*:\\s*\"([^\"]{2,120})\"").findAll(rawJson).forEach { m ->
            val id = m.groupValues[1].trim()
            if (id.isNotBlank() && !id.equals("list", true)) found.add(id)
        }
        // Ollama / Gemini format: {"models":[{"name":"models/gemini-..."}]} or {"name":"llama3.2"}
        if (found.isEmpty()) {
            Regex("\"name\"\\s*:\\s*\"([^\"]{2,120})\"").findAll(rawJson).forEach { m ->
                val clean = m.groupValues[1].removePrefix("models/").trim()
                if (clean.isNotBlank()) found.add(clean)
            }
        }
        return found.toList().take(200)
    }

    suspend fun generateTextWithFailover(
        providers: List<CustomAiProvider>,
        keyLookup: (String) -> String?,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 900,
    ): ProviderCallResult = sendWithFailover(
        providers = providers,
        keyLookup = keyLookup,
        systemPrompt = systemPrompt,
        userPrompt = userPrompt,
        maxTokens = maxTokens,
    )

    suspend fun sendWithFailover(
        providers: List<CustomAiProvider>,
        keyLookup: (String) -> String?,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1024,
    ): ProviderCallResult = sendWithFailoverMessages(
        providers = providers,
        keyLookup = keyLookup,
        messages = listOf(
            ChatMessageDto(role = "system", content = systemPrompt),
            ChatMessageDto(role = "user", content = userPrompt),
        ),
        maxTokens = maxTokens,
        onStreamDelta = null,
    )

    suspend fun sendWithFailoverMessages(
        providers: List<CustomAiProvider>,
        keyLookup: (String) -> String?,
        messages: List<ChatMessageDto>,
        maxTokens: Int = 1024,
        onStreamDelta: ((String) -> Unit)? = null,
    ): ProviderCallResult {
        val ordered = providers.filter { it.enabled }.sortedWith(compareBy({ it.isFallback }, { it.priority }))
        if (ordered.isEmpty()) {
            return ProviderCallResult(
                ok = false,
                providerName = "None",
                errorMessage = "Aucun fournisseur API activé.",
            )
        }

        val errors = mutableListOf<String>()
        for (provider in ordered) {
            val effectiveMaxTokens = if (provider.maxTokens > 0) {
                minOf(maxTokens, provider.maxTokens.coerceIn(64, 4096))
            } else {
                maxTokens
            }
            val res = if (onStreamDelta != null) {
                streamChatCompletionMessages(
                    provider = provider,
                    apiKey = keyLookup(provider.id),
                    messages = messages,
                    maxTokens = effectiveMaxTokens,
                    onDelta = onStreamDelta,
                )
            } else {
                sendChatCompletionMessages(
                    provider = provider,
                    apiKey = keyLookup(provider.id),
                    messages = messages,
                    maxTokens = effectiveMaxTokens,
                )
            }
            if (res.ok) return res
            errors.add("${provider.name}: ${res.errorMessage ?: "échec"}")
        }

        return ProviderCallResult(
            ok = false,
            providerName = ordered.first().name,
            errorMessage = "Tous les fournisseurs ont échoué -> ${errors.joinToString(" | ")}",
        )
    }

    suspend fun sendChatCompletion(
        provider: CustomAiProvider,
        apiKey: String?,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1024,
    ): ProviderCallResult = sendChatCompletionMessages(
        provider = provider,
        apiKey = apiKey,
        messages = listOf(
            ChatMessageDto(role = "system", content = systemPrompt),
            ChatMessageDto(role = "user", content = userPrompt),
        ),
        maxTokens = maxTokens,
    )

    suspend fun sendChatCompletionMessages(
        provider: CustomAiProvider,
        apiKey: String?,
        messages: List<ChatMessageDto>,
        maxTokens: Int = 1024,
        maxRetries: Int = 2,
    ): ProviderCallResult = withContext(Dispatchers.IO) {
        val url = buildEndpointUrl(provider.baseUrl, provider.endpoint)
        val (allowed, policyError) = isUrlAllowed(url)
        if (!allowed) {
            return@withContext ProviderCallResult(
                ok = false,
                providerName = provider.name,
                errorMessage = policyError ?: "URL rejetée par la politique de sécurité.",
            )
        }

        val bodyJson = requestAdapter.toJson(
            ChatCompletionRequestDto(
                model = provider.modelId,
                temperature = provider.temperature.toDouble().coerceIn(0.0, 2.0),
                max_tokens = maxTokens,
                messages = messages,
                stream = null,
            )
        )

        val client = baseClient.newBuilder()
            .connectTimeout(provider.timeoutSec.toLong().coerceIn(5, 60), TimeUnit.SECONDS)
            .readTimeout(provider.timeoutSec.toLong().coerceIn(5, 90), TimeUnit.SECONDS)
            .build()

        var lastResult: ProviderCallResult? = null
        val totalAttempts = (maxRetries.coerceIn(0, 3)) + 1
        for (attempt in 0 until totalAttempts) {
            val reqBuilder = Request.Builder()
                .url(url)
                .post(bodyJson.toRequestBody(jsonMedia))
                .addHeader("Content-Type", "application/json")
            if (!apiKey.isNullOrBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $apiKey")
            }

            val start = System.currentTimeMillis()
            val attemptResult = try {
                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val raw = readBoundedUtf8(resp, MAX_RESPONSE_BYTES)
                    if (raw == null) {
                        ProviderCallResult(
                            ok = false,
                            providerName = provider.name,
                            httpCode = resp.code,
                            latencyMs = elapsed,
                            errorMessage = "Réponse trop volumineuse (> ${MAX_RESPONSE_BYTES / 1024} Ko).",
                        )
                    } else if (!resp.isSuccessful) {
                        ProviderCallResult(
                            ok = false,
                            providerName = provider.name,
                            httpCode = resp.code,
                            latencyMs = elapsed,
                            errorMessage = formatHttpError(resp.code, raw, resp.message),
                        )
                    } else {
                        val content = extractAssistantContent(raw)
                        if (content.isNullOrBlank()) {
                            ProviderCallResult(
                                ok = false,
                                providerName = provider.name,
                                httpCode = resp.code,
                                latencyMs = elapsed,
                                errorMessage = "Réponse vide ou format inattendu du modèle (${provider.modelId}).",
                            )
                        } else {
                            ProviderCallResult(
                                ok = true,
                                providerName = provider.name,
                                content = content,
                                httpCode = resp.code,
                                latencyMs = elapsed,
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                ProviderCallResult(
                    ok = false,
                    providerName = provider.name,
                    latencyMs = System.currentTimeMillis() - start,
                    errorMessage = formatNetworkError(provider.name, e),
                )
            }

            if (attemptResult.ok) return@withContext attemptResult
            lastResult = attemptResult
            val transient = attemptResult.httpCode in setOf(429, 502, 503, 504) || attemptResult.httpCode == null
            if (!transient || attempt == totalAttempts - 1) {
                StudioErrorLogger.warn("API ${provider.name}", attemptResult.errorMessage ?: "Erreur API")
                return@withContext attemptResult
            }
            if (retryBackoffMs > 0L) delay(retryBackoffMs * (attempt + 1))
        }
        lastResult ?: ProviderCallResult(ok = false, providerName = provider.name, errorMessage = "Erreur réseau.")
    }

    /**
     * Streams SSE deltas (`data: {...}`) when the endpoint supports `stream: true`,
     * falling back cleanly to standard JSON if a non-SSE JSON body is returned.
     */
    suspend fun streamChatCompletionMessages(
        provider: CustomAiProvider,
        apiKey: String?,
        messages: List<ChatMessageDto>,
        maxTokens: Int = 1024,
        onDelta: (String) -> Unit,
    ): ProviderCallResult = withContext(Dispatchers.IO) {
        val url = buildEndpointUrl(provider.baseUrl, provider.endpoint)
        val (allowed, policyError) = isUrlAllowed(url)
        if (!allowed) {
            return@withContext ProviderCallResult(
                ok = false,
                providerName = provider.name,
                errorMessage = policyError ?: "URL rejetée par la politique de sécurité.",
            )
        }

        val bodyJson = requestAdapter.toJson(
            ChatCompletionRequestDto(
                model = provider.modelId,
                temperature = provider.temperature.toDouble().coerceIn(0.0, 2.0),
                max_tokens = maxTokens,
                messages = messages,
                stream = true,
            )
        )
        val client = baseClient.newBuilder()
            .connectTimeout(provider.timeoutSec.toLong().coerceIn(5, 60), TimeUnit.SECONDS)
            .readTimeout(provider.timeoutSec.toLong().coerceIn(5, 90), TimeUnit.SECONDS)
            .build()

        val reqBuilder = Request.Builder()
            .url(url)
            .post(bodyJson.toRequestBody(jsonMedia))
            .addHeader("Content-Type", "application/json")
            .addHeader("Accept", "text/event-stream")
        if (!apiKey.isNullOrBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        }

        val start = System.currentTimeMillis()
        try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                if (!resp.isSuccessful) {
                    val rawErr = readBoundedUtf8(resp, 32_768).orEmpty()
                    val msg = formatHttpError(resp.code, rawErr, resp.message)
                    StudioErrorLogger.warn("API Stream ${provider.name}", msg)
                    return@withContext ProviderCallResult(
                        ok = false,
                        providerName = provider.name,
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = msg,
                    )
                }
                val contentType = resp.header("Content-Type") ?: resp.body?.contentType()?.toString().orEmpty()
                val streamBody = resp.body ?: return@withContext ProviderCallResult(
                    ok = false,
                    providerName = provider.name,
                    httpCode = resp.code,
                    latencyMs = elapsed,
                    errorMessage = "Corps de réponse vide.",
                )

                if (!contentType.contains("event-stream", ignoreCase = true)) {
                    val raw = readBoundedUtf8(resp, MAX_RESPONSE_BYTES).orEmpty()
                    val parsed = extractAssistantContent(raw)
                    if (!parsed.isNullOrBlank()) {
                        onDelta(parsed)
                        return@withContext ProviderCallResult(
                            ok = true,
                            providerName = provider.name,
                            content = parsed,
                            httpCode = resp.code,
                            latencyMs = System.currentTimeMillis() - start,
                        )
                    }
                }

                val acc = StringBuilder()
                BufferedReader(InputStreamReader(streamBody.byteStream(), Charsets.UTF_8)).use { reader ->
                    var bytesRead = 0
                    while (true) {
                        val line = reader.readLine() ?: break
                        bytesRead += line.length + 1
                        if (bytesRead > MAX_RESPONSE_BYTES) break
                        val trimmed = line.trim()
                        if (trimmed.isEmpty() || !trimmed.startsWith("data:")) continue
                        val payload = trimmed.removePrefix("data:").trim()
                        if (payload == "[DONE]") break
                        val chunkText = extractSseDeltaContent(payload)
                        if (!chunkText.isNullOrEmpty()) {
                            acc.append(chunkText)
                            onDelta(chunkText)
                        }
                    }
                }
                val finalText = acc.toString().trim()
                if (finalText.isBlank()) {
                    return@withContext sendChatCompletionMessages(provider, apiKey, messages, maxTokens, maxRetries = 1)
                }
                ProviderCallResult(
                    ok = true,
                    providerName = provider.name,
                    content = finalText,
                    httpCode = resp.code,
                    latencyMs = System.currentTimeMillis() - start,
                )
            }
        } catch (e: Exception) {
            val msg = formatNetworkError(provider.name, e)
            StudioErrorLogger.warn("API Stream ${provider.name}", msg, e)
            ProviderCallResult(
                ok = false,
                providerName = provider.name,
                latencyMs = System.currentTimeMillis() - start,
                errorMessage = msg,
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal fun extractSseDeltaContent(rawChunkJson: String): String? {
        return runCatching {
            val root = mapAdapter.fromJson(rawChunkJson) ?: return null
            val choices = root["choices"] as? List<*> ?: return null
            val first = choices.firstOrNull() as? Map<*, *> ?: return null
            val delta = first["delta"] as? Map<*, *>
            val deltaContent = delta?.get("content") as? String
            if (!deltaContent.isNullOrEmpty()) return deltaContent
            val msg = first["message"] as? Map<*, *>
            (msg?.get("content") as? String)?.takeIf { it.isNotEmpty() }
                ?: (first["text"] as? String)?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    internal fun formatHttpError(code: Int, rawBody: String, fallbackMsg: String): String {
        val snippet = rawBody.replace(Regex("\\s+"), " ").trim().take(120)
        return when (code) {
            401, 403 -> "Clé API invalide ou refusée (HTTP $code). Vérifiez votre clé."
            404 -> "Endpoint ou modèle introuvable (HTTP 404). Vérifiez l'URL et le Model ID."
            429 -> "Quota ou limite de requêtes atteint (HTTP 429). Réessayez ou activez le fallback."
            500, 502, 503, 504 -> "Serveur IA temporairement indisponible (HTTP $code)."
            else -> "Erreur HTTP $code : ${snippet.ifBlank { fallbackMsg }}"
        }
    }

    internal fun formatNetworkError(providerName: String, e: Exception): String = when (e) {
        is UnknownHostException -> "Hors-ligne ou adresse introuvable pour $providerName."
        is SocketTimeoutException -> "Délai dépassé pour $providerName (augmentez le timeout ou passez en local)."
        else -> "Erreur réseau ($providerName) : ${e.localizedMessage ?: e::class.java.simpleName}"
    }

    internal fun buildEndpointUrl(baseUrl: String, endpoint: String): String {
        val base = baseUrl.trim().trimEnd('/')
        val ep = endpoint.trim().let { if (it.startsWith("/")) it else "/$it" }
        return if (base.endsWith(ep)) base else "$base$ep"
    }

    internal fun extractAssistantContent(rawJson: String): String? {
        return runCatching {
            val dto = responseAdapter.fromJson(rawJson) ?: return null
            val first = dto.choices?.firstOrNull() ?: return null
            first.message?.content?.takeIf { it.isNotBlank() }
                ?: first.text?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun readBoundedUtf8(resp: okhttp3.Response, maxBytes: Int): String? {
        val body = resp.body ?: return ""
        val declared = body.contentLength()
        if (declared > maxBytes) return null
        val bytes = body.byteStream().use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                total += n
                if (total > maxBytes) return null
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
        return String(bytes, Charsets.UTF_8)
    }

    companion object {
        const val MAX_RESPONSE_BYTES = 262_144 // 256 KB strict cap for chat/plan responses
        const val MAX_CATALOG_BYTES = 1_572_864 // 1.5 MB bounded cap for /models catalogs (e.g. OpenRouter)

        val freeProviderTemplates: List<FreeProviderTemplate> = listOf(
            FreeProviderTemplate(
                id = "tpl_openrouter_free",
                name = "OpenRouter (Free Models)",
                baseUrl = "https://openrouter.ai/api",
                endpoint = "/v1/chat/completions",
                defaultFreeModel = "meta-llama/llama-3.3-70b-instruct:free",
                requiresKey = true,
                freeTierNote = "Gratuit (modèles :free & pricing=0, clé gratuite openrouter.ai)",
            ),
            FreeProviderTemplate(
                id = "tpl_groq_free",
                name = "Groq (Fast Free Tier)",
                baseUrl = "https://api.groq.com/openai",
                endpoint = "/v1/chat/completions",
                defaultFreeModel = "llama-3.3-70b-versatile",
                requiresKey = true,
                freeTierNote = "Tier gratuit très rapide (console.groq.com)",
            ),
            FreeProviderTemplate(
                id = "tpl_mistral_free",
                name = "Mistral AI (Free Tier)",
                baseUrl = "https://api.mistral.ai",
                endpoint = "/v1/chat/completions",
                defaultFreeModel = "mistral-small-latest",
                requiresKey = true,
                freeTierNote = "Plan gratuit Experiment sur console.mistral.ai",
            ),
            FreeProviderTemplate(
                id = "tpl_hf_free",
                name = "Hugging Face Router",
                baseUrl = "https://router.huggingface.co",
                endpoint = "/v1/chat/completions",
                defaultFreeModel = "meta-llama/Llama-3.2-3B-Instruct",
                requiresKey = true,
                freeTierNote = "Crédits gratuits mensuels avec token HuggingFace",
            ),
            FreeProviderTemplate(
                id = "tpl_ollama_lan",
                name = "Ollama Local LAN (0€)",
                baseUrl = "http://192.168.1.100:11434",
                endpoint = "/v1/chat/completions",
                defaultFreeModel = "llama3.2:3b",
                requiresKey = false,
                freeTierNote = "100% gratuit & illimité sur PC/réseau local sans clé",
            ),
            FreeProviderTemplate(
                id = "tpl_lmstudio_lan",
                name = "LM Studio LAN (0€)",
                baseUrl = "http://192.168.1.100:1234",
                endpoint = "/v1/chat/completions",
                defaultFreeModel = "local-model",
                requiresKey = false,
                freeTierNote = "100% gratuit & illimité sur serveur local LAN",
            ),
        )

        fun isLikelyFreeModel(modelId: String, baseUrl: String = ""): Boolean {
            if (isLocalLanUrl(baseUrl)) return true
            val id = modelId.trim().lowercase()
            return id.endsWith(":free") ||
                id.contains(":free") ||
                id.contains("-free") ||
                id.contains("(free)") ||
                id.contains("flash-lite") ||
                id.contains("gemini-2.0-flash") ||
                id.contains("gemini-2.5-flash") ||
                id.startsWith("gemma") ||
                id == "local-model" ||
                baseUrl.contains("groq.com", true)
        }

        fun isLocalLanUrl(url: String): Boolean {
            val lower = url.trim().lowercase()
            if (!lower.startsWith("http://")) return false
            val withoutScheme = lower.removePrefix("http://")
            val authority = withoutScheme.substringBefore("/").substringBefore("?").substringBefore("#")
            val host = if (authority.startsWith("[")) authority.substringAfter("[").substringBefore("]") else authority.substringBefore(":")
            return host == "localhost" ||
                host == "127.0.0.1" ||
                host == "::1" ||
                host.endsWith(".local") ||
                host.startsWith("10.") ||
                host.startsWith("192.168.") ||
                isRfc1918ClassB(host)
        }

        /**
         * Transport security guard:
         * - Always allows https://
         * - Allows plaintext http:// ONLY for explicit local/LAN addresses (Ollama, LM Studio, emulator).
         */
        fun isUrlAllowed(url: String): Pair<Boolean, String?> {
            val lower = url.trim().lowercase()
            if (lower.startsWith("https://")) return true to null
            if (!lower.startsWith("http://")) {
                return false to "Invalid URL scheme. Use https:// (or http:// only for LAN/localhost)."
            }
            val host = runCatching {
                val withoutScheme = lower.removePrefix("http://")
                val authority = withoutScheme.substringBefore("/").substringBefore("?").substringBefore("#")
                if (authority.startsWith("[")) authority.substringAfter("[").substringBefore("]")
                else authority.substringBefore(":")
            }.getOrDefault("")

            return if (isLocalLanUrl(lower)) {
                true to null
            } else {
                false to "Cleartext http:// is blocked for public hosts ($host). Use https:// or a private LAN IP."
            }
        }

        private fun isRfc1918ClassB(host: String): Boolean {
            val parts = host.split(".")
            if (parts.size != 4) return false
            val first = parts[0].toIntOrNull() ?: return false
            val second = parts[1].toIntOrNull() ?: return false
            return first == 172 && second in 16..31
        }
    }
}
