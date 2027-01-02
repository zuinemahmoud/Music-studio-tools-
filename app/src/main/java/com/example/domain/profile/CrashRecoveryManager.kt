package com.example.domain.profile

import android.content.Context
import android.util.Log
import com.example.domain.model.MusicProject
import com.example.domain.model.ProjectSchemaMigrator
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File

@JsonClass(generateAdapter = true)
data class RecoveryEnvelope(
    val schemaVersion: Int = MusicProject.CURRENT_SCHEMA_VERSION,
    val savedAtMs: Long,
    val cleanShutdown: Boolean,
    val reason: String,
    val project: MusicProject,
)

data class RecoveryCandidate(
    val project: MusicProject,
    val savedAtMs: Long,
    val reason: String,
)

/**
 * Atomic, versioned crash recovery storage (`filesDir/recovery/active_session.json`).
 * Writes to a temp file before atomic swap so sudden termination never leaves corrupt JSON.
 */
class CrashRecoveryManager(
    private val recoveryDir: File,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    constructor(context: Context) : this(File(context.filesDir, "recovery"))

    private val adapter = moshi.adapter(RecoveryEnvelope::class.java)
    private val sessionFile: File get() = File(recoveryDir, "active_session.json")
    private val lock = Any()

    fun writeCheckpoint(project: MusicProject, reason: String = "Autosave") {
        writeEnvelope(
            RecoveryEnvelope(
                schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
                savedAtMs = System.currentTimeMillis(),
                cleanShutdown = false,
                reason = reason,
                project = ProjectSchemaMigrator.migrateToLatest(project),
            )
        )
    }

    fun markCleanShutdown(project: MusicProject) {
        writeEnvelope(
            RecoveryEnvelope(
                schemaVersion = MusicProject.CURRENT_SCHEMA_VERSION,
                savedAtMs = System.currentTimeMillis(),
                cleanShutdown = true,
                reason = "CleanShutdown",
                project = ProjectSchemaMigrator.migrateToLatest(project),
            )
        )
    }

    fun inspectRecoveryCandidate(): RecoveryCandidate? = synchronized(lock) {
        if (!sessionFile.exists()) return null
        val json = runCatching { sessionFile.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        val env = runCatching { adapter.fromJson(json) }
            .onFailure { Log.w("CrashRecoveryManager", "Unreadable recovery checkpoint", it) }
            .getOrNull() ?: return null
        if (env.cleanShutdown) return null
        if (env.schemaVersion !in 1..MusicProject.CURRENT_SCHEMA_VERSION + 2) return null
        val migrated = ProjectSchemaMigrator.migrateToLatest(env.project)
        return RecoveryCandidate(
            project = migrated,
            savedAtMs = env.savedAtMs,
            reason = env.reason,
        )
    }

    fun clearRecovery() = synchronized(lock) {
        runCatching {
            if (sessionFile.exists()) sessionFile.delete()
        }
    }

    private fun writeEnvelope(envelope: RecoveryEnvelope) = synchronized(lock) {
        runCatching {
            if (!recoveryDir.exists()) recoveryDir.mkdirs()
            val payload = adapter.toJson(envelope)
            val tmp = File(recoveryDir, "active_session.json.tmp")
            tmp.writeText(payload, Charsets.UTF_8)
            if (sessionFile.exists() && !sessionFile.delete()) {
                // On filesystems where renameTo won't overwrite existing file cleanly
                tmp.copyTo(sessionFile, overwrite = true)
                tmp.delete()
            } else if (!tmp.renameTo(sessionFile)) {
                tmp.copyTo(sessionFile, overwrite = true)
                tmp.delete()
            }
        }.onFailure {
            Log.w("CrashRecoveryManager", "Failed writing recovery checkpoint", it)
        }
    }
}
