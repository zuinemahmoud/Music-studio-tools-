package com.example.data.db

import android.util.Log
import com.example.domain.model.AiActivityEntry
import com.example.domain.model.AiMemoryPreference
import com.example.domain.model.AiRole
import com.example.domain.model.AudioSampleItem
import com.example.domain.model.CoverDesign
import com.example.domain.model.CustomAiProvider
import com.example.domain.model.DrumPatternBank
import com.example.domain.model.LyricsDocument
import com.example.domain.model.MusicProject
import com.example.domain.model.ProjectSchemaMigrator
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
    private val lyricsAdapter = moshi.adapter(LyricsDocument::class.java)
    private val coverAdapter = moshi.adapter(CoverDesign::class.java)
    private val providerAdapter = moshi.adapter(CustomAiProvider::class.java)
    private val drumBankAdapter = moshi.adapter(DrumPatternBank::class.java)
    private val sampleAdapter = moshi.adapter(AudioSampleItem::class.java)

    val projectsFlow: Flow<List<MusicProject>> = dao.observeProjects().map { rows ->
        rows.mapNotNull { row ->
            runCatching { projectAdapter.fromJson(row.payloadJson)?.let { ProjectSchemaMigrator.migrateToLatest(it) } }
                .onFailure { Log.w("StudioRepository", "Skipping unreadable project ${row.id}", it) }
                .getOrNull()
        }
    }

    val samplesFlow: Flow<List<AudioSampleItem>> = dao.observeSamples().map { rows ->
        rows.mapNotNull { row ->
            runCatching { sampleAdapter.fromJson(row.payloadJson) }
                .onFailure { Log.w("StudioRepository", "Skipping unreadable sample ${row.id}", it) }
                .getOrNull()
        }
    }

    val memoriesFlow: Flow<List<AiMemoryPreference>> = dao.observeMemories().map { rows ->
        rows.map {
            AiMemoryPreference(it.id, it.category, it.key, it.value, it.confidence, it.updatedAtMs)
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

    val lyricsFlow: Flow<List<LyricsDocument>> = dao.observeLyrics().map { rows ->
        rows.mapNotNull { runCatching { lyricsAdapter.fromJson(it.payloadJson) }.getOrNull() }
    }

    val coversFlow: Flow<List<CoverDesign>> = dao.observeCovers().map { rows ->
        rows.mapNotNull { runCatching { coverAdapter.fromJson(it.payloadJson) }.getOrNull() }
    }

    val providersFlow: Flow<List<CustomAiProvider>> = dao.observeProviders().map { rows ->
        rows.mapNotNull { runCatching { providerAdapter.fromJson(it.payloadJson) }.getOrNull() }
    }

    fun observeSnapshots(projectId: String): Flow<List<ProjectSnapshot>> =
        dao.observeSnapshots(projectId).map { rows ->
            rows.mapNotNull { row ->
                val proj = runCatching { projectAdapter.fromJson(row.payloadJson)?.let { ProjectSchemaMigrator.migrateToLatest(it) } }.getOrNull() ?: return@mapNotNull null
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

    suspend fun getProjectById(id: String): MusicProject? {
        val row = dao.getProjectById(id) ?: return null
        return runCatching { projectAdapter.fromJson(row.payloadJson)?.let { ProjectSchemaMigrator.migrateToLatest(it) } }
            .onFailure { Log.w("StudioRepository", "Skipping unreadable project ${row.id}", it) }
            .getOrNull()
    }

    suspend fun saveProject(project: MusicProject) {
        dao.upsertProject(
            ProjectEntity(
                id = project.id,
                title = project.title,
                genre = project.genre,
                bpm = project.bpm,
                keyLabel = "${project.rootKey.displayName} ${project.scale.displayName}",
                versionNumber = project.versionNumber,
                payloadJson = projectAdapter.toJson(project),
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

    suspend fun saveLyrics(doc: LyricsDocument) {
        dao.upsertLyrics(
            LyricsEntity(doc.id, doc.projectId, doc.title, doc.language, lyricsAdapter.toJson(doc), doc.updatedAtMs)
        )
    }

    suspend fun deleteLyrics(id: String) = dao.deleteLyrics(id)

    suspend fun saveCover(cover: CoverDesign) {
        dao.upsertCover(
            CoverEntity(cover.id, cover.projectId, cover.title, cover.style.name, coverAdapter.toJson(cover), cover.updatedAtMs)
        )
    }

    suspend fun deleteCover(id: String) = dao.deleteCover(id)

    suspend fun saveProvider(provider: CustomAiProvider) {
        dao.upsertProvider(
            AiProviderEntity(
                id = provider.id,
                name = provider.name,
                priority = provider.priority,
                enabled = provider.enabled,
                payloadJson = providerAdapter.toJson(provider),
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteProvider(id: String) = dao.deleteProvider(id)

    suspend fun saveDrumPreset(name: String, genre: String, bank: DrumPatternBank) {
        dao.upsertDrumPreset(
            DrumPresetEntity(
                id = "preset_${UUID.randomUUID().toString().take(8)}",
                name = name,
                genre = genre,
                stepCount = bank.stepCount,
                payloadJson = drumBankAdapter.toJson(bank),
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun saveSample(sample: AudioSampleItem) {
        dao.upsertSample(
            SampleEntity(
                id = sample.id,
                name = sample.name,
                uriString = sample.uriString,
                mimeType = sample.mimeType,
                isFavorite = sample.isFavorite,
                payloadJson = sampleAdapter.toJson(sample),
                updatedAtMs = System.currentTimeMillis(),
            )
        )
    }

    suspend fun deleteSample(id: String) = dao.deleteSample(id)

    suspend fun upsertMemory(pref: AiMemoryPreference) {
        dao.upsertMemory(
            AiMemoryEntity(pref.id, pref.category, pref.key, pref.value, pref.confidence, System.currentTimeMillis())
        )
    }

    suspend fun deleteMemory(id: String) = dao.deleteMemory(id)
    suspend fun clearAllMemories() = dao.clearAllMemories()

    suspend fun logActivity(entry: AiActivityEntry) {
        dao.insertActivity(
            ActivityLogEntity(entry.id, entry.role.name, entry.title, entry.detail, entry.sourceLabel, entry.isWarning, entry.timestampMs)
        )
    }

    suspend fun deleteProject(projectId: String) {
        dao.deleteSnapshotsForProject(projectId)
        dao.deleteProject(projectId)
    }
}
