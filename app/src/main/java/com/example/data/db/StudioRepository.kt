package com.example.data.db

import com.example.domain.model.AiActivityEntry
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRole
import com.example.domain.model.MusicProject
import com.example.domain.model.ProjectSnapshot
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class StudioRepository(
    private val dao: MelodyLabDao,
    moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build(),
) {
    private val projectAdapter = moshi.adapter(MusicProject::class.java)

    val projectsFlow: Flow<List<MusicProject>> = dao.observeProjects().map { rows ->
        rows.mapNotNull { runCatching { projectAdapter.fromJson(it.payloadJson) }.getOrNull() }
    }

    val memoriesFlow: Flow<List<AiMemoryPreference>> = dao.observeMemories().map { rows ->
        rows.map {
            AiMemoryPreference(
                id = it.id,
                category = it.category,
                key = it.key,
                value = it.value,
                confidence = it.confidence,
                updatedAtMs = it.updatedAtMs,
            )
        }
    }

    val activitiesFlow: Flow<List<AiActivityEntry>> = dao.observeActivities().map { rows ->
        rows.map {
            AiActivityEntry(
                id = it.id,
                timestampMs = it.timestampMs,
                role = runCatching { AiRole.valueOf(it.roleName) }.getOrDefault(AiRole.DECISION_ENGINE),
                title = it.title,
                detail = it.detail,
                sourceLabel = it.sourceLabel,
                isWarning = it.isWarning,
            )
        }
    }

    fun observeSnapshots(projectId: String): Flow<List<ProjectSnapshot>> =
        dao.observeSnapshots(projectId).map { rows ->
            rows.mapNotNull { row ->
                val proj = runCatching { projectAdapter.fromJson(row.payloadJson) }.getOrNull() ?: return@mapNotNull null
                ProjectSnapshot(
                    id = row.id,
                    projectId = row.projectId,
                    versionNumber = row.versionNumber,
                    label = row.label,
                    reason = row.reason,
                    sourceMode = row.sourceMode,
                    timestampMs = row.timestampMs,
                    project = proj,
                )
            }
        }

    suspend fun saveProject(project: MusicProject) {
        val json = projectAdapter.toJson(project)
        dao.upsertProject(
            ProjectEntity(
                id = project.id,
                title = project.title,
                genre = project.genre,
                bpm = project.bpm,
                keyLabel = "${project.rootKey.displayName} ${project.scale.displayName}",
                versionNumber = project.versionNumber,
                payloadJson = json,
                updatedAtMs = project.updatedAtMs,
            )
        )
    }

    suspend fun saveSnapshot(
        project: MusicProject,
        label: String,
        reason: String,
        sourceMode: String,
    ): ProjectSnapshot {
        val snap = ProjectSnapshot(
            id = "snap_${UUID.randomUUID().toString().take(8)}",
            projectId = project.id,
            versionNumber = project.versionNumber,
            label = label,
            reason = reason,
            sourceMode = sourceMode,
            timestampMs = System.currentTimeMillis(),
            project = project,
        )
        dao.insertSnapshot(
            SnapshotEntity(
                id = snap.id,
                projectId = snap.projectId,
                versionNumber = snap.versionNumber,
                label = snap.label,
                reason = snap.reason,
                sourceMode = snap.sourceMode,
                payloadJson = projectAdapter.toJson(project),
                timestampMs = snap.timestampMs,
            )
        )
        return snap
    }

    suspend fun upsertMemory(pref: AiMemoryPreference) {
        dao.upsertMemory(
            AiMemoryEntity(
                id = pref.id,
                category = pref.category,
                key = pref.key,
                value = pref.value,
                confidence = pref.confidence,
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteMemory(id: String) = dao.deleteMemory(id)

    suspend fun clearAllMemories() = dao.clearAllMemories()

    suspend fun logActivity(entry: AiActivityEntry) {
        dao.insertActivity(
            ActivityLogEntity(
                id = entry.id,
                roleName = entry.role.name,
                title = entry.title,
                detail = entry.detail,
                sourceLabel = entry.sourceLabel,
                isWarning = entry.isWarning,
                timestampMs = entry.timestampMs,
            )
        )
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteSnapshotsForProject(projectId)
        dao.deleteProject(projectId)
    }
}
