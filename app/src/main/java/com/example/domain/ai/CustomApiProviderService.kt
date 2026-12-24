package com.example.domain.ai

import com.example.domain.model.CustomAiProvider
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
 * structured MusicProjectPlan connection testing, format-mismatch protection, TLS-by-default
 * enforcement (HTTP allowed only for explicit LAN/loopback addresses), bounded 256 KB reads,
 * and automatic priority-based failover.
 *
 * Uses pure-Kotlin Moshi serialization (works identically on Android & JVM unit tests).
 * API keys are resolved via a lambda from [com.example.domain.security.KeystoreSecretVault]
 * and are NEVER logged or stored inside provider metadata.
 */
class CustomApiProviderService(
    private val baseClient: OkHttpClient = OkHttpClient(),
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val requestAdapter = moshi.adapter(ChatCompletionRequestDto::class.java)
    private val responseAdapter = moshi.adapter(ChatCompletionResponseDto::class.java)

    suspend fun testConnection(
        provider: CustomAiProvider,
        apiKey: String?,
        validator: PlanSchemaValidator = PlanSchemaValidator(),
    ): ProviderCallResult {
        val systemPrompt = "You are a JSON API health check for Melody Lab Studio. Return ONLY valid raw JSON matching MusicProjectPlan, no markdown."
        val userPrompt = """Return strictly one JSON object: {"schemaVersion":1,"title":"Health Check","genre":"Deep House","bpm":124,"key":"F#","scale":"MINOR","swing":0.14,"mood":"Hypnotic","chordProgression":["F#m7","Dmaj7","Bm7","C#m7"],"activeTracks":["DRUMS","MAIN_BASS","CHORDS","MAIN_MELODY"],"drumPatternKick":[0,4,8,12],"drumPatternSnare":[4,12],"drumPatternHiHat":[2,6,10,14],"drumPatternPerc":[3,11],"arrangementOrder":["INTRO","GROOVE","DROP","OUTRO"],"allowedCommands":["SET_TEMPO","SET_KEY_SCALE","UPDATE_CHORDS"]}"""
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
    ): ProviderCallResult {
        val systemPrompt = """
            You are the AI Music Director planner for Melody Lab Studio.
            Output ONLY raw valid JSON (no markdown fences, no commentary) matching MusicProjectPlan:
            schemaVersion (1), title, genre, bpm (60..200), key (C,C#,D,D#,E,F,F#,G,G#,A,A#,B),
            scale (MINOR/MAJOR/DORIAN/PHRYGIAN), swing (0..0.35), mood,
            chordProgression (array of 2-8 chords), activeTracks (array of TrackType names like DRUMS,MAIN_BASS,CHORDS,MAIN_MELODY,ARPEGGIATOR),
            drumPatternKick (step indices 0..15), drumPatternSnare (0..15), drumPatternHiHat (0..15), drumPatternPerc (0..15),
            arrangementOrder (array like INTRO,BUILD_UP,GROOVE,BREAKDOWN,DROP,OUTRO),
            mixSidechain (0..0.9), mixReverb (0..0.8), masteringTargetLufs (-18..-6),
            allowedCommands (subset of SET_TEMPO,SET_KEY_SCALE,UPDATE_CHORDS,REPLACE_TRACK_NOTES,REPLACE_DRUM_PATTERN,APPLY_SYNTH_PRESET,SET_ARRANGEMENT,APPLY_MIX,APPLY_MASTERING).
            User preferences: $memorySummary
        """.trimIndent()
        return sendWithFailover(
            providers = providers,
            keyLookup = keyLookup,
            systemPrompt = systemPrompt,
            userPrompt = brief,
            maxTokens = 768,
        )
    }

    data class ModelDiscoveryResult(
        val ok: Boolean,
        val models: List<String> = emptyList(),
        val endpointUsed: String = "",
        val latencyMs: Long = 0L,
        val errorMessage: String? = null,
    )

    /**
     * Automatically queries `/v1/models` and `/models` (OpenAI, Ollama, Gemini formats)
     * with strict TLS-by-default/LAN-only guard and 256 KB read cap.
     * Manual model ID entry remains supported when a provider does not expose a catalog.
     */
    suspend fun discoverModels(
        provider: CustomAiProvider,
        apiKey: String?,
    ): ModelDiscoveryResult = withContext(Dispatchers.IO) {
        val base = provider.baseUrl.trim().trimEnd('/')
        val candidates = listOf(
            "$base/v1/models",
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
                    val raw = readBoundedUtf8(resp, MAX_RESPONSE_BYTES)
                    if (raw == null) {
                        errors.add("$url -> response exceeded safety cap")
                        return@use
                    }
                    val parsed = parseDiscoveredModels(raw)
                    if (parsed.isNotEmpty()) {
                        return@withContext ModelDiscoveryResult(
                            ok = true,
                            models = parsed,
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
        return found.toList().take(60)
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
    ): ProviderCallResult {
        val ordered = providers.filter { it.enabled }.sortedWith(compareBy({ it.isFallback }, { it.priority }))
        if (ordered.isEmpty()) {
            return ProviderCallResult(
                ok = false,
                providerName = "None",
                errorMessage = "No enabled custom API provider configured.",
            )
        }

        val errors = mutableListOf<String>()
        for (provider in ordered) {
            val effectiveMaxTokens = if (provider.maxTokens > 0) {
                minOf(maxTokens, provider.maxTokens.coerceIn(64, 4096))
            } else {
                maxTokens
            }
            val res = sendChatCompletion(
                provider = provider,
                apiKey = keyLookup(provider.id),
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxTokens = effectiveMaxTokens,
            )
            if (res.ok) return res
            errors.add("${provider.name}: ${res.errorMessage ?: "failed"}")
        }

        return ProviderCallResult(
            ok = false,
            providerName = ordered.first().name,
            errorMessage = "All providers failed -> ${errors.joinToString(" | ")}",
        )
    }

    suspend fun sendChatCompletion(
        provider: CustomAiProvider,
        apiKey: String?,
        systemPrompt: String,
        userPrompt: String,
        maxTokens: Int = 1024,
    ): ProviderCallResult = withContext(Dispatchers.IO) {
        val url = buildEndpointUrl(provider.baseUrl, provider.endpoint)
        val (allowed, policyError) = isUrlAllowed(url)
        if (!allowed) {
            return@withContext ProviderCallResult(
                ok = false,
                providerName = provider.name,
                errorMessage = policyError ?: "URL rejected by transport security policy.",
            )
        }

        val bodyJson = requestAdapter.toJson(
            ChatCompletionRequestDto(
                model = provider.modelId,
                temperature = provider.temperature.toDouble().coerceIn(0.0, 2.0),
                max_tokens = maxTokens,
                messages = listOf(
                    ChatMessageDto(role = "system", content = systemPrompt),
                    ChatMessageDto(role = "user", content = userPrompt),
                ),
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
        if (!apiKey.isNullOrBlank()) {
            reqBuilder.addHeader("Authorization", "Bearer $apiKey")
        }

        val start = System.currentTimeMillis()
        try {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val raw = readBoundedUtf8(resp, MAX_RESPONSE_BYTES)
                if (raw == null) {
                    return@withContext ProviderCallResult(
                        ok = false,
                        providerName = provider.name,
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = "Response exceeded ${MAX_RESPONSE_BYTES / 1024} KB safety cap.",
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext ProviderCallResult(
                        ok = false,
                        providerName = provider.name,
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = "HTTP ${resp.code}: ${raw.take(180).ifBlank { resp.message }}",
                    )
                }
                val content = extractAssistantContent(raw)
                if (content.isNullOrBlank()) {
                    return@withContext ProviderCallResult(
                        ok = false,
                        providerName = provider.name,
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = "Unexpected response format from provider (missing choices[0].message.content).",
                    )
                }
                ProviderCallResult(
                    ok = true,
                    providerName = provider.name,
                    content = content,
                    httpCode = resp.code,
                    latencyMs = elapsed,
                )
            }
        } catch (e: Exception) {
            ProviderCallResult(
                ok = false,
                providerName = provider.name,
                latencyMs = System.currentTimeMillis() - start,
                errorMessage = e.localizedMessage ?: "Network error contacting ${provider.name}.",
            )
        }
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
        const val MAX_RESPONSE_BYTES = 262_144 // 256 KB strict cap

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

            val isLan = host == "localhost" ||
                host == "127.0.0.1" ||
                host == "::1" ||
                host.endsWith(".local") ||
                host.startsWith("10.") ||
                host.startsWith("192.168.") ||
                isRfc1918ClassB(host)

            return if (isLan) {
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
