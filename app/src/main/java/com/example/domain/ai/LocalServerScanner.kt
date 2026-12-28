package com.example.domain.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class DiscoveredLocalServer(
    val id: String,
    val label: String,
    val baseUrl: String,
    val endpoint: String,
    val models: List<String>,
    val latencyMs: Long,
) {
    val defaultModel: String get() = models.firstOrNull() ?: "local-model"
}

/**
 * Mode B local server auto-detector.
 * Probes standard localhost, Android emulator host loopback (10.0.2.2), and optional LAN IP
 * ports for Ollama (11434), LM Studio (1234), llama.cpp server (8080), and vLLM/TextGen (5000).
 */
class LocalServerScanner(
    private val baseClient: OkHttpClient = OkHttpClient(),
    private val parserService: CustomApiProviderService = CustomApiProviderService(baseClient),
) {
    data class CandidateTarget(
        val label: String,
        val baseUrl: String,
        val probePath: String,
        val chatEndpoint: String,
    )

    fun defaultTargets(customLanHost: String? = null): List<CandidateTarget> {
        val hosts = buildList {
            add("127.0.0.1" to "Localhost")
            add("10.0.2.2" to "Hôte PC (Émulateur)")
            val cleanLan = customLanHost?.trim()
                ?.removePrefix("http://")
                ?.removePrefix("https://")
                ?.substringBefore("/")
                ?.substringBefore(":")
                .orEmpty()
            if (cleanLan.isNotBlank() && CustomApiProviderService.isLocalLanUrl("http://$cleanLan")) {
                add(cleanLan to "LAN ($cleanLan)")
            }
        }
        val ports = listOf(
            Triple(11434, "Ollama", "/api/tags"),
            Triple(1234, "LM Studio", "/v1/models"),
            Triple(8080, "llama.cpp Server", "/v1/models"),
            Triple(5000, "Local OpenAI", "/v1/models"),
        )
        return hosts.flatMap { (host, hostLabel) ->
            ports.map { (port, engineLabel, path) ->
                CandidateTarget(
                    label = "$engineLabel • $hostLabel:$port",
                    baseUrl = "http://$host:$port",
                    probePath = path,
                    chatEndpoint = "/v1/chat/completions",
                )
            }
        }
    }

    suspend fun scanLocalServers(customLanHost: String? = null): List<DiscoveredLocalServer> =
        withContext(Dispatchers.IO) {
            val probeClient = baseClient.newBuilder()
                .connectTimeout(900, TimeUnit.MILLISECONDS)
                .readTimeout(1200, TimeUnit.MILLISECONDS)
                .build()

            val targets = defaultTargets(customLanHost)
            coroutineScope {
                targets.map { target ->
                    async {
                        probeTarget(probeClient, target)
                    }
                }.awaitAll().filterNotNull().sortedBy { it.latencyMs }
            }
        }

    private fun probeTarget(client: OkHttpClient, target: CandidateTarget): DiscoveredLocalServer? {
        val url = "${target.baseUrl}${target.probePath}"
        val (allowed, _) = CustomApiProviderService.isUrlAllowed(url)
        if (!allowed) return null
        val req = Request.Builder().url(url).get().build()
        val start = System.currentTimeMillis()
        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val raw = resp.body?.string()?.take(262_144).orEmpty()
                val models = parserService.parseDiscoveredModelsDetailed(raw, target.baseUrl)
                    .map { it.id }
                    .ifEmpty { listOf("local-model") }
                DiscoveredLocalServer(
                    id = "local_${target.baseUrl.hashCode()}",
                    label = target.label,
                    baseUrl = target.baseUrl,
                    endpoint = target.chatEndpoint,
                    models = models,
                    latencyMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                )
            }
        }.getOrNull()
    }
}
