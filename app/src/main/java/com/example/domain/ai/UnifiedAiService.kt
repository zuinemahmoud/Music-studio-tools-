package com.example.domain.ai

import com.example.data.preferences.PreferredAiProvider
import com.example.domain.model.AiRoutingMode
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.MusicProject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

enum class AiTextQuickAction(val label: String, val instruction: String) {
    SUMMARIZE("Résumer", "Résume clairement en 3 points concis :"),
    CORRECT("Corriger", "Corrige et améliore l'orthographe et la clarté de ce texte musical :"),
    TRANSLATE_FR("Traduire FR", "Traduis naturellement en français en gardant le sens musical :"),
    TRANSLATE_EN("Traduire EN", "Translate naturally into English keeping musical terminology:"),
    REPHRASE("Reformuler", "Reformule de façon plus inspirante et professionnelle :"),
    EXPLAIN("Expliquer", "Explique simplement ce paramètre ou concept dans Melody Lab Studio :"),
    CONTINUE("Continuer", "Propose une suite logique et créative pour ce morceau ou texte :"),
}

enum class AiSystemPromptTemplate(val label: String, val prompt: String) {
    STUDIO_COACH(
        "Coach Studio",
        "Tu es l'assistant intelligent de Melody Lab Studio (MFTH Studio). Tu aides le musicien en français clair et concret sur l'harmonie, le rythme, les synthés DSP, le mixage et le workflow.",
    ),
    COMPOSER(
        "Compositeur",
        "Tu es un compositeur expert. Tu proposes des progressions d'accords, lignes de basse, idées de mélodie, transitions et métriques précises (BPM, tonalité, structure).",
    ),
    MIX_ENGINEER(
        "Ingénieur Mix",
        "Tu es ingénieur du son mix & mastering. Tu donnes des réglages concrets (EQ, sidechain, reverb, largeur stéréo, LUFS) pour garder un mix propre sans saturation.",
    ),
    LYRICIST(
        "Parolier",
        "Tu es auteur-parolier multilingue. Tu écris des couplets et refrains rythmés adaptés au BPM et au style du projet.",
    ),
}

data class AiChatMessage(
    val id: String = "msg_${UUID.randomUUID().toString().take(8)}",
    val isUser: Boolean,
    val content: String,
    val sourceLabel: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

data class UnifiedAiOutcome(
    val ok: Boolean,
    val text: String,
    val sourceLabel: String,
    val latencyMs: Long = 0L,
    val usedFallback: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Unified AI conversational & quick-action layer shared across:
 * - Studio AI Assistant & Quick Actions (Summarize, Correct, Translate, Rephrase, Explain, Continue)
 * - Interactive Wiki Q&A
 * - Mode A (Custom API / Gemini Direct) & Mode B (Local Server / On-Device LLM + Offline Rules)
 *   with bidirectional fallback, streaming delta callbacks, customizable system prompt, and capped history.
 */
class UnifiedAiService(
    private val customApiService: CustomApiProviderService = CustomApiProviderService(),
    private val geminiDirectClient: GeminiDirectClient = GeminiDirectClient(),
    private val localLlmEngine: LocalLlmInferenceEngine = LocalLlmInferenceEngine(),
) {
    private val _history = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val history: StateFlow<List<AiChatMessage>> = _history.asStateFlow()

    private val _streamingDraft = MutableStateFlow("")
    val streamingDraft: StateFlow<String> = _streamingDraft.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun clearHistory() {
        _history.value = emptyList()
        _streamingDraft.value = ""
    }

    fun appendMessage(isUser: Boolean, content: String, sourceLabel: String = "", limit: Int = 12) {
        val safeLimit = limit.coerceIn(4, 30)
        _history.update { list ->
            (list + AiChatMessage(isUser = isUser, content = content.trim(), sourceLabel = sourceLabel))
                .takeLast(safeLimit)
        }
    }

    suspend fun askAssistant(
        userMessage: String,
        project: MusicProject,
        customSystemPrompt: String,
        routingMode: AiRoutingMode,
        preferredProvider: PreferredAiProvider,
        autoFallbackBidirectional: Boolean,
        customProviders: List<CustomAiProvider>,
        keyLookup: (String) -> String?,
        geminiApiKey: String?,
        geminiModelId: String,
        activeLocalModelName: String?,
        nativeLocalRuntimeActive: Boolean,
        historyLimit: Int = 12,
        wikiContext: String = "",
        recordInHistory: Boolean = true,
    ): UnifiedAiOutcome {
        val cleanInput = userMessage.trim()
        if (cleanInput.isEmpty()) {
            return UnifiedAiOutcome(false, "", "Studio IA", errorMessage = "Message vide.")
        }

        val effectiveSystem = buildString {
            appendLine(customSystemPrompt.ifBlank { AiSystemPromptTemplate.STUDIO_COACH.prompt })
            appendLine("Projet actif: '${project.title}' (${project.genre}, ${project.bpm} BPM, ${project.rootKey.displayName} ${project.scale.displayName}, ~${project.durationSeconds}s, Master ${project.mastering.targetLufs} LUFS).")
            if (wikiContext.isNotBlank()) {
                appendLine("Contexte documentation interne:")
                appendLine(wikiContext)
            }
        }.trim()

        if (recordInHistory) {
            appendMessage(isUser = true, content = cleanInput, sourceLabel = "Vous", limit = historyLimit)
        }

        _isBusy.value = true
        _streamingDraft.value = ""
        try {
            val contextWindow = _history.value
                .dropLast(if (recordInHistory) 1 else 0)
                .takeLast(historyLimit.coerceIn(4, 24) - 1)
                .map { ChatMessageDto(role = if (it.isUser) "user" else "assistant", content = it.content) }

            val messages = listOf(ChatMessageDto(role = "system", content = effectiveSystem)) +
                contextWindow +
                ChatMessageDto(role = "user", content = cleanInput)

            val enabledCustom = customProviders.filter { it.enabled }.sortedWith(compareBy({ it.isFallback }, { it.priority }))
            val preferLocalFirst = routingMode == AiRoutingMode.LOCAL_FIRST ||
                routingMode == AiRoutingMode.OFFLINE ||
                preferredProvider == PreferredAiProvider.LOCAL_LLM ||
                preferredProvider == PreferredAiProvider.ALGORITHMIC_ONLY

            val allowCloud = routingMode != AiRoutingMode.OFFLINE && preferredProvider != PreferredAiProvider.ALGORITHMIC_ONLY

            suspend fun tryModeACloud(isFallback: Boolean): UnifiedAiOutcome? {
                if (!allowCloud) return null
                if (enabledCustom.isNotEmpty()) {
                    val res = customApiService.sendWithFailoverMessages(
                        providers = enabledCustom,
                        keyLookup = keyLookup,
                        messages = messages,
                        maxTokens = 700,
                        onStreamDelta = { delta -> _streamingDraft.update { it + delta } },
                    )
                    if (res.ok && res.content.isNotBlank()) {
                        return UnifiedAiOutcome(
                            ok = true,
                            text = res.content.trim(),
                            sourceLabel = "Mode A • ${res.providerName}",
                            latencyMs = res.latencyMs,
                            usedFallback = isFallback,
                        )
                    }
                }
                val gemKey = geminiApiKey?.trim().orEmpty()
                if (gemKey.isNotBlank()) {
                    val gemPrompt = contextWindow.joinToString("\n") {
                        "${if (it.role == "user") "User" else "Assistant"}: ${it.content}"
                    }.let { hist -> if (hist.isBlank()) cleanInput else "$hist\nUser: $cleanInput" }
                    val res = geminiDirectClient.generateContent(
                        apiKey = gemKey,
                        modelId = geminiModelId,
                        systemPrompt = effectiveSystem,
                        userPrompt = gemPrompt,
                        expectJson = false,
                        temperature = 0.65f,
                    )
                    if (res.ok && res.content.isNotBlank()) {
                        return UnifiedAiOutcome(
                            ok = true,
                            text = res.content.trim(),
                            sourceLabel = "Mode A • ${res.providerName}",
                            latencyMs = res.latencyMs,
                            usedFallback = isFallback,
                        )
                    }
                }
                return null
            }

            fun runModeBLocalOrOffline(isFallback: Boolean): UnifiedAiOutcome {
                val reply = if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                    localLlmEngine.generateCreativeSuggestion(cleanInput, activeLocalModelName)
                } else {
                    buildOfflineStudioReply(cleanInput, project, wikiContext)
                }
                val badge = if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                    "Mode B • Local LLM ($activeLocalModelName)"
                } else {
                    "Mode B • Assistant Studio Offline"
                }
                return UnifiedAiOutcome(
                    ok = true,
                    text = reply,
                    sourceLabel = badge,
                    usedFallback = isFallback,
                )
            }

            val outcome = if (preferLocalFirst) {
                if (nativeLocalRuntimeActive && activeLocalModelName != null) {
                    runModeBLocalOrOffline(isFallback = false)
                } else if (routingMode != AiRoutingMode.OFFLINE &&
                    preferredProvider != PreferredAiProvider.ALGORITHMIC_ONLY &&
                    autoFallbackBidirectional
                ) {
                    tryModeACloud(isFallback = true) ?: runModeBLocalOrOffline(isFallback = true)
                } else {
                    runModeBLocalOrOffline(isFallback = false)
                }
            } else {
                val cloud = tryModeACloud(isFallback = false)
                if (cloud != null) {
                    cloud
                } else if (autoFallbackBidirectional || routingMode != AiRoutingMode.ONLINE) {
                    runModeBLocalOrOffline(isFallback = true)
                } else {
                    UnifiedAiOutcome(
                        ok = false,
                        text = "",
                        sourceLabel = "Mode A",
                        errorMessage = "Aucune API cloud joignable et fallback local désactivé.",
                    )
                }
            }

            if (outcome.ok && recordInHistory) {
                appendMessage(isUser = false, content = outcome.text, sourceLabel = outcome.sourceLabel, limit = historyLimit)
            }
            return outcome
        } finally {
            _isBusy.value = false
            _streamingDraft.value = ""
        }
    }

    internal fun buildOfflineStudioReply(query: String, project: MusicProject, wikiContext: String): String {
        val lower = query.lowercase()
        return when {
            wikiContext.isNotBlank() ->
                "Guide hors-ligne (${project.title}) :\n$wikiContext\n\nConseil : utilisez les boutons « Aller à l'écran » ci-dessous pour ouvrir directement le module concerné."
            "résume" in lower || "resume" in lower ->
                "Projet '${project.title}' : ${project.genre} à ${project.bpm} BPM en ${project.rootKey.displayName} ${project.scale.displayName}, ${project.totalBars} mesures (~${project.durationSeconds}s), ${project.tracks.size} pistes, mastering cible ${project.mastering.targetLufs} LUFS."
            "mix" in lower || "clip" in lower || "sat" in lower || "son" in lower ->
                "Pour un son propre sur '${project.title}' : maintenez le Master Gain autour de 0.90, activez le sidechain (35–55%) pour dégager le kick, et baissez légèrement les pistes à >85% dans Mix & Export."
            "accord" in lower || "gamme" in lower || "fausse" in lower ->
                "Votre morceau est en ${project.rootKey.displayName} ${project.scale.displayName}. Dans le Popup Intelligent ou IA Director, appuyez sur « Corriger la gamme » pour harmoniser automatiquement les notes déverrouillées."
            else ->
                localLlmEngine.generateCreativeSuggestion(query, "Studio Offline") +
                    "\n(Projet actuel : ${project.bpm} BPM • ${project.rootKey.displayName} ${project.scale.displayName} • Master ${project.mastering.targetLufs} LUFS)"
        }
    }
}
