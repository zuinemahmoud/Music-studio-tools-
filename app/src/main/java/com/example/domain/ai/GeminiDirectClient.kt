package com.example.domain.ai

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Direct Google Gemini REST adapter using a user-supplied API key stored encrypted in
 * Android Keystore ([com.example.domain.security.KeystoreSecretVault]).
 *
 * Works with ZERO Firebase dependency and pure-Kotlin Moshi serialization (identical on
 * Android & JVM unit tests). Clearly surfaces HTTP 429 quota/rate limits, invalid key
 * errors, and model catalog discovery via `/v1beta/models`.
 */
class GeminiDirectClient(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build(),
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        com.squareup.moshi.Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun discoverModels(apiKey: String): CustomApiProviderService.ModelDiscoveryResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext CustomApiProviderService.ModelDiscoveryResult(
                ok = false,
                errorMessage = "Enter a Gemini API key first.",
            )
        }
        val url = "https://generativelanguage.googleapis.com/v1beta/models?key=${apiKey.trim()}"
        val req = Request.Builder().url(url).get().build()
        val start = System.currentTimeMillis()
        try {
            baseClient.newCall(req).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val raw = readBoundedUtf8(resp, CustomApiProviderService.MAX_RESPONSE_BYTES)
                    ?: return@withContext CustomApiProviderService.ModelDiscoveryResult(
                        ok = false,
                        latencyMs = elapsed,
                        errorMessage = "Gemini catalog response exceeded 256 KB cap.",
                    )
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        400, 403 -> "Invalid or restricted API key (HTTP ${resp.code})."
                        429 -> "Free/paid quota or rate limit reached (HTTP 429)."
                        else -> "HTTP ${resp.code}: ${raw.take(140)}"
                    }
                    return@withContext CustomApiProviderService.ModelDiscoveryResult(
                        ok = false,
                        latencyMs = elapsed,
                        errorMessage = hint,
                    )
                }
                val models = parseDiscoveredGeminiModels(raw)
                val freeIds = models.filter { CustomApiProviderService.isLikelyFreeModel(it, "https://generativelanguage.googleapis.com") }
                CustomApiProviderService.ModelDiscoveryResult(
                    ok = models.isNotEmpty(),
                    models = models,
                    freeModels = freeIds,
                    endpointUsed = "generativelanguage.googleapis.com/v1beta/models",
                    latencyMs = elapsed,
                    errorMessage = if (models.isEmpty()) "No generateContent Gemini models returned." else null,
                )
            }
        } catch (e: Exception) {
            CustomApiProviderService.ModelDiscoveryResult(
                ok = false,
                latencyMs = System.currentTimeMillis() - start,
                errorMessage = e.localizedMessage ?: "Network error contacting Gemini API.",
            )
        }
    }

    suspend fun generateContent(
        apiKey: String,
        modelId: String = DEFAULT_MODEL,
        systemPrompt: String,
        userPrompt: String,
        expectJson: Boolean = false,
        temperature: Float = 0.7f,
    ): ProviderCallResult = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext ProviderCallResult(
                ok = false,
                providerName = "Gemini Direct",
                errorMessage = "Gemini API key not configured.",
            )
        }
        val safeModel = modelId.trim().removePrefix("models/").ifBlank { DEFAULT_MODEL }
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent?key=${apiKey.trim()}"
        val payloadMap = buildMap<String, Any?> {
            if (systemPrompt.isNotBlank()) {
                put("systemInstruction", mapOf("parts" to listOf(mapOf("text" to systemPrompt))))
            }
            put("contents", listOf(mapOf("parts" to listOf(mapOf("text" to userPrompt)))))
            put(
                "generationConfig",
                buildMap<String, Any?> {
                    put("temperature", temperature.toDouble().coerceIn(0.0, 2.0))
                    if (expectJson) put("responseMimeType", "application/json")
                },
            )
        }
        val payloadJson = mapAdapter.toJson(payloadMap)
        val req = Request.Builder()
            .url(url)
            .post(payloadJson.toRequestBody(jsonMedia))
            .addHeader("Content-Type", "application/json")
            .build()
        val start = System.currentTimeMillis()
        try {
            baseClient.newCall(req).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val raw = readBoundedUtf8(resp, CustomApiProviderService.MAX_RESPONSE_BYTES)
                    ?: return@withContext ProviderCallResult(
                        ok = false,
                        providerName = "Gemini Direct",
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = "Response exceeded 256 KB safety cap.",
                    )
                if (!resp.isSuccessful) {
                    val hint = when (resp.code) {
                        429 -> "Gemini quota/rate limit reached (HTTP 429). Free tiers have dynamic daily limits."
                        400, 403 -> "Invalid or restricted Gemini API key (HTTP ${resp.code})."
                        else -> "HTTP ${resp.code}: ${raw.take(160)}"
                    }
                    return@withContext ProviderCallResult(
                        ok = false,
                        providerName = "Gemini Direct",
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = hint,
                    )
                }
                val text = extractCandidateText(raw)
                if (text.isNullOrBlank()) {
                    return@withContext ProviderCallResult(
                        ok = false,
                        providerName = "Gemini Direct",
                        httpCode = resp.code,
                        latencyMs = elapsed,
                        errorMessage = "Empty response from Gemini Direct API.",
                    )
                }
                ProviderCallResult(
                    ok = true,
                    providerName = "Gemini Direct ($safeModel)",
                    content = text,
                    httpCode = resp.code,
                    latencyMs = elapsed,
                )
            }
        } catch (e: Exception) {
            ProviderCallResult(
                ok = false,
                providerName = "Gemini Direct",
                latencyMs = System.currentTimeMillis() - start,
                errorMessage = e.localizedMessage ?: "Network error contacting Gemini Direct API.",
            )
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseDiscoveredGeminiModels(rawJson: String): List<String> {
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return emptyList()
        val modelsList = root["models"] as? List<*> ?: return emptyList()
        return modelsList.mapNotNull { entry ->
            val obj = entry as? Map<String, Any?> ?: return@mapNotNull null
            val name = (obj["name"] as? String)?.removePrefix("models/").orEmpty()
            val methods = (obj["supportedGenerationMethods"] as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            if (name.startsWith("gemini") && methods.contains("generateContent")) name else null
        }.distinct().take(40)
    }

    @Suppress("UNCHECKED_CAST")
    internal fun extractCandidateText(rawJson: String): String? {
        return runCatching {
            val root = mapAdapter.fromJson(rawJson) ?: return null
            val candidates = root["candidates"] as? List<*> ?: return null
            val first = candidates.firstOrNull() as? Map<String, Any?> ?: return null
            val content = first["content"] as? Map<String, Any?> ?: return null
            val parts = content["parts"] as? List<*> ?: return null
            val part0 = parts.firstOrNull() as? Map<String, Any?> ?: return null
            part0["text"] as? String
        }.getOrNull()
    }

    private fun readBoundedUtf8(resp: okhttp3.Response, maxBytes: Int): String? {
        val body = resp.body ?: return ""
        if (body.contentLength() > maxBytes) return null
        val bytes = body.byteStream().use { input ->
            val out = ByteArrayOutputStream()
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
        const val DEFAULT_MODEL = "gemini-2.5-flash"
    }
}
