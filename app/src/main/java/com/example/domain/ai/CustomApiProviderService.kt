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
)

/**
 * OpenAI-compatible HTTP client supporting custom providers (baseUrl, endpoint, modelId),
 * connection testing, format-mismatch protection, and automatic priority-based failover.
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
    ): ProviderCallResult {
        return sendChatCompletion(
            provider = provider,
            apiKey = apiKey,
            systemPrompt = "You are a health check endpoint.",
            userPrompt = "Reply strictly with OK.",
            maxTokens = 16,
        )
    }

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
            val res = sendChatCompletion(
                provider = provider,
                apiKey = keyLookup(provider.id),
                systemPrompt = systemPrompt,
                userPrompt = userPrompt,
                maxTokens = maxTokens,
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
        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            return@withContext ProviderCallResult(
                ok = false,
                providerName = provider.name,
                errorMessage = "Invalid URL scheme. Use https:// (or http:// for trusted LAN testing).",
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
                val raw = resp.body?.string().orEmpty()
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
}
