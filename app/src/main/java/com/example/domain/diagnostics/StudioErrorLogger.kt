package com.example.domain.diagnostics

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogSeverity(val label: String) {
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERREUR"),
}

data class StudioErrorEntry(
    val id: Long,
    val timestampMs: Long,
    val severity: LogSeverity,
    val source: String,
    val message: String,
    val stackSummary: String? = null,
)

/**
 * Thread-safe bounded diagnostic ring-buffer recording caught errors, warnings,
 * and audio/AI recovery events across the studio without leaking API secrets.
 */
object StudioErrorLogger {
    private const val MAX_ENTRIES = 200
    private val lock = Any()
    private val buffer = ArrayDeque<StudioErrorEntry>(MAX_ENTRIES)
    private var nextId = 1L

    private val _entries = MutableStateFlow<List<StudioErrorEntry>>(emptyList())
    val entries: StateFlow<List<StudioErrorEntry>> = _entries.asStateFlow()

    private val bearerRegex = Regex("(?i)bearer\\s+[A-Za-z0-9._\\-]{8,}")
    private val keyQueryRegex = Regex("(?i)([?&](?:key|api_key|token)=)[^&\\s]+")
    private val rawTokenRegex = Regex("(AIza[A-Za-z0-9_\\-]{20,}|sk-[A-Za-z0-9_\\-]{16,}|gsk_[A-Za-z0-9_\\-]{16,}|hf_[A-Za-z0-9_\\-]{16,})")

    fun sanitize(text: String): String = text
        .replace(bearerRegex, "Bearer [REDACTED]")
        .replace(keyQueryRegex, "$1[REDACTED]")
        .replace(rawTokenRegex, "[REDACTED_KEY]")

    fun log(
        source: String,
        message: String,
        throwable: Throwable? = null,
        severity: LogSeverity = if (throwable != null) LogSeverity.ERROR else LogSeverity.WARN,
    ) {
        val cleanMsg = sanitize(message.trim().ifBlank { throwable?.localizedMessage ?: "Unknown event" })
        val stack = throwable?.let { t ->
            val trace = t.stackTrace.take(3).joinToString(" <- ") { "${it.className.substringAfterLast('.')}:${it.lineNumber}" }
            sanitize("${t::class.java.simpleName}: ${t.localizedMessage ?: ""} [$trace]")
        }
        synchronized(lock) {
            if (buffer.size >= MAX_ENTRIES) buffer.removeFirst()
            buffer.addLast(
                StudioErrorEntry(
                    id = nextId++,
                    timestampMs = System.currentTimeMillis(),
                    severity = severity,
                    source = source,
                    message = cleanMsg,
                    stackSummary = stack,
                )
            )
            _entries.value = buffer.toList().asReversed()
        }
    }

    fun info(source: String, message: String) = log(source, message, null, LogSeverity.INFO)

    fun warn(source: String, message: String, throwable: Throwable? = null) =
        log(source, message, throwable, LogSeverity.WARN)

    fun error(source: String, message: String, throwable: Throwable? = null) =
        log(source, message, throwable, LogSeverity.ERROR)

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _entries.value = emptyList()
        }
    }

    fun formatExportReport(appVersion: String): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val snapshot = _entries.value
        return buildString {
            appendLine("=== MELODY LAB STUDIO (MFTH Studio) — DIAGNOSTIC LOG ===")
            appendLine("Version App : $appVersion")
            appendLine("Exporté le  : ${fmt.format(Date())}")
            appendLine("Entrées     : ${snapshot.size}")
            appendLine()
            if (snapshot.isEmpty()) {
                appendLine("Aucune erreur ou alerte enregistrée durant cette session.")
            } else {
                snapshot.forEach { e ->
                    appendLine("[${fmt.format(Date(e.timestampMs))}] [${e.severity.label}] (${e.source}) ${e.message}")
                    if (!e.stackSummary.isNullOrBlank()) {
                        appendLine("   -> ${e.stackSummary}")
                    }
                }
            }
        }
    }

    fun writePrivateLogFile(context: Context, appVersion: String): File {
        val dir = File(context.filesDir, "diagnostics").apply { mkdirs() }
        val file = File(dir, "melody_lab_diagnostics.txt")
        file.writeText(formatExportReport(appVersion), Charsets.UTF_8)
        return file
    }
}
